package com.lowkey.music.jam

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.lowkey.music.data.local.prefs.UserPreferencesRepository
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.PlayerController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class JamManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerController: PlayerController,
    private val preferencesRepository: UserPreferencesRepository,
    okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Dedicated local-LAN WebSocket client bypassing device VPN/proxies and maintaining keep-alive pings
    private val jamOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(12, TimeUnit.SECONDS)
        .build()

    private val _uiState = MutableStateFlow(JamUiState())
    val uiState: StateFlow<JamUiState> = _uiState.asStateFlow()

    private var hostServer: JamHostServer? = null
    private var hostBroadcastJob: Job? = null
    private var hostSeekBroadcastJob: Job? = null
    private var hostHeartbeatJob: Job? = null
    private var hostUdpResponderJob: Job? = null
    private var hostUdpSocket: DatagramSocket? = null
    private var guestDiscoveryJob: Job? = null
    private var guestWebSocket: WebSocket? = null

    private val hostParticipants = CopyOnWriteArrayList<JamParticipant>()
    private val hostReactions = CopyOnWriteArrayList<JamReaction>()

    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private val nsdPendingQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val nsdResolving = AtomicBoolean(false)

    @Volatile
    private var isApplyingRemoteSync = false

    private val myId: String = UUID.randomUUID().toString().take(8)

    init {
        scope.launch {
            preferencesRepository.jamDisplayName.collectLatest { name ->
                _uiState.update { it.copy(myParticipantId = myId, myDisplayName = name) }
            }
        }
    }

    fun updateDisplayName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        scope.launch {
            preferencesRepository.setJamDisplayName(clean)
        }
    }

    fun startHostJam(roomNameInput: String, hostNameInput: String) {
        leaveJam()
        val hostName = hostNameInput.trim().ifBlank { _uiState.value.myDisplayName.ifBlank { "Host" } }
        val roomName = roomNameInput.trim().ifBlank { "$hostName's Jam" }
        val roomId = UUID.randomUUID().toString().take(8)
        updateDisplayName(hostName)

        scope.launch(Dispatchers.IO) {
            val localIp = findLocalIpv4Address() ?: "127.0.0.1"
            val server = JamHostServer(
                scope = scope,
                infoProvider = {
                    val info = JamInfoResponse(
                        roomId = roomId,
                        roomName = roomName,
                        jamCode = encodeJamCode(localIp, hostServer?.boundPort ?: DEFAULT_WS_PORT),
                        hostName = hostName,
                        hostAddress = localIp,
                        port = hostServer?.boundPort ?: DEFAULT_WS_PORT,
                        participantCount = hostParticipants.size
                    )
                    json.encodeToString(info)
                },
                initialStateProvider = {
                    json.encodeToString(buildCurrentSyncState())
                },
                onClientMessage = { conn, msg ->
                    handleGuestMessageOnHost(conn, msg)
                },
                onClientDisconnected = { conn ->
                    val pid = conn.participantId
                    if (pid != null) {
                        hostParticipants.removeAll { it.id == pid }
                        syncHostParticipantsAndBroadcast()
                    }
                }
            )

            val port = runCatching { server.start(DEFAULT_WS_PORT) }.getOrElse { err ->
                _uiState.update { it.copy(errorMessage = "Could not start Jam server: ${err.localizedMessage}") }
                return@launch
            }
            hostServer = server
            val jamCode = encodeJamCode(localIp, port)

            hostParticipants.clear()
            hostReactions.clear()
            hostParticipants += JamParticipant(id = myId, name = hostName, isHost = true)

            _uiState.update {
                it.copy(
                    role = JamRole.HOST,
                    isConnecting = false,
                    roomId = roomId,
                    roomName = roomName,
                    jamCode = jamCode,
                    hostAddress = localIp,
                    port = port,
                    hostName = hostName,
                    myParticipantId = myId,
                    myDisplayName = hostName,
                    participants = hostParticipants.toList(),
                    currentTrack = playerController.state.value.currentTrack,
                    queue = playerController.state.value.queue,
                    isPlaying = playerController.state.value.isPlaying,
                    positionMs = playerController.positionMs.value,
                    allowGuestControls = true,
                    recentReactions = emptyList(),
                    errorMessage = null,
                    statusBanner = "Jam live • Share code $jamCode"
                )
            }

            acquireMulticastLock()
            registerNsdService(roomName, hostName, jamCode, port)
            startHostUdpResponder(roomId, roomName, hostName, jamCode, localIp, port)
            startHostSyncLoops()
        }
    }

    fun setAllowGuestControls(allow: Boolean) {
        if (_uiState.value.role != JamRole.HOST) return
        _uiState.update { it.copy(allowGuestControls = allow) }
        broadcastHostState()
    }

    fun startDiscovery() {
        if (_uiState.value.role != JamRole.NONE) return
        stopDiscovery()
        acquireMulticastLock()
        _uiState.update { it.copy(isScanning = true, discoveredJams = emptyList()) }

        // 1. Fast UDP LAN Broadcast Discovery (works on routers & hotspots even when mDNS is blocked)
        startGuestUdpDiscovery()

        // 2. Android NsdManager mDNS Discovery
        val mgr = (context.getSystemService(Context.NSD_SERVICE) as? NsdManager) ?: return
        nsdManager = mgr
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_lowkeyjam")) return
                nsdPendingQueue.add(serviceInfo)
                drainNextNsdResolve()
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _uiState.update { prev ->
                    prev.copy(discoveredJams = prev.discoveredJams.filterNot { it.serviceName == serviceInfo.serviceName })
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListener = listener
        runCatching {
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun drainNextNsdResolve() {
        val mgr = nsdManager ?: return
        if (!nsdResolving.compareAndSet(false, true)) return
        val next = nsdPendingQueue.poll()
        if (next == null) {
            nsdResolving.set(false)
            return
        }
        runCatching {
            @Suppress("DEPRECATION")
            mgr.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {
                    nsdResolving.set(false)
                    drainNextNsdResolve()
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val hostIp = resolved.host?.hostAddress
                    val port = resolved.port
                    if (!hostIp.isNullOrBlank() && port > 0) {
                        val attrs = resolved.attributes
                        val roomName = attrs["roomName"]?.toString(Charsets.UTF_8)
                            ?: resolved.serviceName.removePrefix("LowKey_").substringBeforeLast("_")
                        val hostName = attrs["hostName"]?.toString(Charsets.UTF_8) ?: "Host"
                        val code = attrs["jamCode"]?.toString(Charsets.UTF_8) ?: encodeJamCode(hostIp, port)
                        addOrUpdateDiscoveredJam(
                            DiscoveredJam(
                                serviceName = resolved.serviceName,
                                roomName = roomName,
                                hostName = hostName,
                                jamCode = code,
                                hostAddress = hostIp,
                                port = port
                            )
                        )
                    }
                    nsdResolving.set(false)
                    drainNextNsdResolve()
                }
            })
        }.onFailure {
            nsdResolving.set(false)
        }
    }

    private fun addOrUpdateDiscoveredJam(discovered: DiscoveredJam) {
        _uiState.update { prev ->
            val filtered = prev.discoveredJams.filterNot {
                it.hostAddress == discovered.hostAddress && it.port == discovered.port
            }
            prev.copy(discoveredJams = filtered + discovered)
        }
    }

    private fun startHostUdpResponder(
        roomId: String,
        roomName: String,
        hostName: String,
        jamCode: String,
        localIp: String,
        port: Int
    ) {
        hostUdpResponderJob?.cancel()
        runCatching { hostUdpSocket?.close() }
        hostUdpResponderJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(UDP_DISCOVERY_PORT))
                }
            }.getOrNull() ?: return@launch
            hostUdpSocket = socket

            val buf = ByteArray(512)
            while (isActive && !socket.isClosed) {
                val packet = DatagramPacket(buf, buf.size)
                val received = runCatching {
                    socket.receive(packet)
                    true
                }.getOrDefault(false)
                if (!received) break

                val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                if (msg == UDP_DISCOVER_PROBE) {
                    val currentIp = findLocalIpv4Address() ?: localIp
                    val info = JamInfoResponse(
                        roomId = roomId,
                        roomName = roomName,
                        jamCode = encodeJamCode(currentIp, port),
                        hostName = hostName,
                        hostAddress = currentIp,
                        port = port,
                        participantCount = hostParticipants.size
                    )
                    val replyBytes = "$UDP_DISCOVER_REPLY${json.encodeToString(info)}".toByteArray(Charsets.UTF_8)
                    val replyPacket = DatagramPacket(replyBytes, replyBytes.size, packet.address, packet.port)
                    runCatching { socket.send(replyPacket) }
                }
            }
        }
    }

    private fun startGuestUdpDiscovery() {
        guestDiscoveryJob?.cancel()
        guestDiscoveryJob = scope.launch(Dispatchers.IO) {
            val socket = runCatching {
                DatagramSocket().apply {
                    broadcast = true
                    soTimeout = 1_400
                }
            }.getOrNull() ?: return@launch

            try {
                val probeBytes = UDP_DISCOVER_PROBE.toByteArray(Charsets.UTF_8)
                val replyBuf = ByteArray(2048)

                while (isActive && _uiState.value.role == JamRole.NONE) {
                    // Send probe to global broadcast + all local IPv4 interface broadcast addresses
                    val targets = linkedSetOf<InetAddress>()
                    runCatching { targets += InetAddress.getByName("255.255.255.255") }
                    collectBroadcastAddresses().forEach { targets += it }

                    targets.forEach { addr ->
                        runCatching {
                            socket.send(DatagramPacket(probeBytes, probeBytes.size, addr, UDP_DISCOVERY_PORT))
                        }
                    }

                    val windowEnd = System.currentTimeMillis() + 1_400L
                    while (isActive && System.currentTimeMillis() < windowEnd) {
                        val packet = DatagramPacket(replyBuf, replyBuf.size)
                        val got = runCatching {
                            socket.receive(packet)
                            true
                        }.getOrDefault(false)
                        if (!got) break

                        val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        if (raw.startsWith(UDP_DISCOVER_REPLY)) {
                            val jsonStr = raw.removePrefix(UDP_DISCOVER_REPLY)
                            val info = runCatching { json.decodeFromString<JamInfoResponse>(jsonStr) }.getOrNull()
                            if (info != null) {
                                val resolvedIp = info.hostAddress.ifBlank { packet.address.hostAddress.orEmpty() }
                                if (resolvedIp.isNotBlank()) {
                                    addOrUpdateDiscoveredJam(
                                        DiscoveredJam(
                                            serviceName = "udp_${info.roomId}",
                                            roomName = info.roomName,
                                            hostName = info.hostName,
                                            jamCode = info.jamCode.ifBlank { encodeJamCode(resolvedIp, info.port) },
                                            hostAddress = resolvedIp,
                                            port = info.port
                                        )
                                    )
                                }
                            }
                        }
                    }
                    delay(900L)
                }
            } finally {
                runCatching { socket.close() }
            }
        }
    }

    fun stopDiscovery() {
        guestDiscoveryJob?.cancel()
        guestDiscoveryJob = null
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        nsdPendingQueue.clear()
        nsdResolving.set(false)
        releaseMulticastLock()
        _uiState.update { it.copy(isScanning = false) }
    }

    fun joinJamByCodeOrAddress(input: String, displayNameInput: String) {
        val parsed = decodeJamTarget(input)
        if (parsed == null) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid Jam Code (LK-...) or IP:Port (e.g. 192.168.1.5:8765)")
            }
            return
        }
        joinJam(parsed.first, parsed.second, displayNameInput)
    }

    fun joinJam(hostAddress: String, port: Int, displayNameInput: String) {
        leaveJam()
        val displayName = displayNameInput.trim().ifBlank { _uiState.value.myDisplayName.ifBlank { "Listener" } }
        updateDisplayName(displayName)
        playerController.isJamGuestMode = true
        _uiState.update {
            it.copy(
                isConnecting = true,
                hostAddress = hostAddress,
                port = port,
                myDisplayName = displayName,
                errorMessage = null,
                statusBanner = "Connecting to $hostAddress:$port…"
            )
        }

        val request = Request.Builder()
            .url("ws://$hostAddress:$port/jam")
            .build()

        guestWebSocket = jamOkHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _uiState.update {
                    it.copy(
                        role = JamRole.GUEST,
                        isConnecting = false,
                        errorMessage = null,
                        statusBanner = "Joined Jam session"
                    )
                }
                sendClientAction(
                    JamClientAction(
                        type = JamClientAction.JOIN,
                        participantId = myId,
                        participantName = displayName
                    )
                )
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val sync = runCatching { json.decodeFromString<JamSyncState>(text) }.getOrNull() ?: return
                scope.launch {
                    applyRemoteSyncOnGuest(sync)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    playerController.isJamGuestMode = false
                    val reason = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Connection failed"
                    _uiState.update {
                        it.copy(
                            role = JamRole.NONE,
                            isConnecting = false,
                            errorMessage = "Could not connect to $hostAddress:$port ($reason). Ensure both devices are on the same Wi-Fi or Hotspot.",
                            statusBanner = null
                        )
                    }
                    guestWebSocket = null
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    playerController.isJamGuestMode = false
                    if (_uiState.value.role == JamRole.GUEST) {
                        _uiState.update {
                            it.copy(
                                role = JamRole.NONE,
                                isConnecting = false,
                                statusBanner = "Jam session ended"
                            )
                        }
                    }
                    guestWebSocket = null
                }
            }
        })
    }

    fun addTrackToJam(track: Track) {
        when (_uiState.value.role) {
            JamRole.HOST -> {
                val hasCurrent = playerController.state.value.currentTrack != null
                if (!hasCurrent) {
                    playerController.playTrack(track, listOf(track))
                } else {
                    playerController.appendToQueueEnd(track)
                }
                broadcastHostState()
            }
            JamRole.GUEST -> {
                sendClientAction(
                    JamClientAction(
                        type = JamClientAction.ADD_TO_QUEUE,
                        participantId = myId,
                        participantName = _uiState.value.myDisplayName,
                        track = track
                    )
                )
            }
            JamRole.NONE -> Unit
        }
    }

    fun playTrackInJam(track: Track) {
        when (_uiState.value.role) {
            JamRole.HOST -> {
                val q = playerController.state.value.queue
                playerController.playTrack(track, if (q.any { it.id == track.id }) q else q + track)
            }
            JamRole.GUEST -> {
                if (_uiState.value.allowGuestControls) {
                    sendClientAction(
                        JamClientAction(
                            type = JamClientAction.PLAY_TRACK,
                            participantId = myId,
                            participantName = _uiState.value.myDisplayName,
                            track = track
                        )
                    )
                }
            }
            JamRole.NONE -> Unit
        }
    }

    fun togglePlayPauseInJam() {
        when (_uiState.value.role) {
            JamRole.HOST -> playerController.togglePlayPause()
            JamRole.GUEST -> {
                if (_uiState.value.allowGuestControls) {
                    sendClientAction(
                        JamClientAction(
                            type = JamClientAction.TOGGLE_PLAY_PAUSE,
                            participantId = myId,
                            participantName = _uiState.value.myDisplayName
                        )
                    )
                }
            }
            JamRole.NONE -> Unit
        }
    }

    fun skipNextInJam() {
        when (_uiState.value.role) {
            JamRole.HOST -> playerController.skipNext()
            JamRole.GUEST -> {
                if (_uiState.value.allowGuestControls) {
                    sendClientAction(
                        JamClientAction(
                            type = JamClientAction.SKIP_NEXT,
                            participantId = myId,
                            participantName = _uiState.value.myDisplayName
                        )
                    )
                }
            }
            JamRole.NONE -> Unit
        }
    }

    fun sendReaction(emoji: String) {
        val myName = _uiState.value.myDisplayName.ifBlank { "Listener" }
        when (_uiState.value.role) {
            JamRole.HOST -> {
                appendReaction(myName, emoji)
                broadcastHostState()
            }
            JamRole.GUEST -> {
                sendClientAction(
                    JamClientAction(
                        type = JamClientAction.REACTION,
                        participantId = myId,
                        participantName = myName,
                        emoji = emoji
                    )
                )
            }
            JamRole.NONE -> Unit
        }
    }

    fun leaveJam() {
        playerController.isJamGuestMode = false
        hostBroadcastJob?.cancel()
        hostBroadcastJob = null
        hostSeekBroadcastJob?.cancel()
        hostSeekBroadcastJob = null
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = null
        hostUdpResponderJob?.cancel()
        hostUdpResponderJob = null
        runCatching { hostUdpSocket?.close() }
        hostUdpSocket = null

        unregisterNsdService()
        stopDiscovery()

        hostServer?.stop()
        hostServer = null

        if (guestWebSocket != null) {
            sendClientAction(JamClientAction(type = JamClientAction.LEAVE, participantId = myId))
            runCatching { guestWebSocket?.close(1000, "Left Jam") }
            guestWebSocket = null
        }

        hostParticipants.clear()
        hostReactions.clear()
        _uiState.update {
            JamUiState(myParticipantId = myId, myDisplayName = it.myDisplayName)
        }
    }

    private fun startHostSyncLoops() {
        hostBroadcastJob?.cancel()
        hostBroadcastJob = scope.launch {
            playerController.state.collectLatest { playback ->
                _uiState.update {
                    it.copy(
                        currentTrack = playback.currentTrack,
                        queue = playback.queue,
                        isPlaying = playback.isPlaying
                    )
                }
                broadcastHostState()
            }
        }
        hostSeekBroadcastJob?.cancel()
        hostSeekBroadcastJob = scope.launch {
            playerController.seekRevision.collectLatest { rev ->
                if (rev > 0L && _uiState.value.role == JamRole.HOST) {
                    broadcastHostState()
                }
            }
        }
        hostHeartbeatJob?.cancel()
        hostHeartbeatJob = scope.launch {
            while (isActive && _uiState.value.role == JamRole.HOST) {
                delay(1_200L)
                _uiState.update { it.copy(positionMs = playerController.positionMs.value) }
                broadcastHostState()
            }
        }
    }

    private fun buildCurrentSyncState(): JamSyncState {
        val pb = playerController.state.value
        val ui = _uiState.value
        return JamSyncState(
            roomId = ui.roomId,
            roomName = ui.roomName,
            jamCode = ui.jamCode,
            hostName = ui.hostName,
            currentTrack = pb.currentTrack,
            queue = pb.queue,
            currentIndex = pb.currentIndex,
            isPlaying = pb.isPlaying,
            positionMs = playerController.positionMs.value,
            serverTimestampMs = System.currentTimeMillis(),
            allowGuestControls = ui.allowGuestControls,
            participants = hostParticipants.toList(),
            recentReactions = hostReactions.toList()
        )
    }

    private fun broadcastHostState() {
        val server = hostServer ?: return
        val payload = json.encodeToString(buildCurrentSyncState())
        scope.launch(Dispatchers.IO) {
            server.broadcast(payload)
        }
    }

    private fun syncHostParticipantsAndBroadcast() {
        _uiState.update { it.copy(participants = hostParticipants.toList()) }
        broadcastHostState()
    }

    private fun appendReaction(sender: String, emoji: String) {
        hostReactions += JamReaction(
            id = UUID.randomUUID().toString().take(8),
            senderName = sender,
            emoji = emoji
        )
        while (hostReactions.size > 12) {
            hostReactions.removeAt(0)
        }
        _uiState.update { it.copy(recentReactions = hostReactions.toList()) }
    }

    private fun handleGuestMessageOnHost(conn: JamHostServer.ClientConnection, raw: String) {
        val action = runCatching { json.decodeFromString<JamClientAction>(raw) }.getOrNull() ?: return
        scope.launch {
            val allowControls = _uiState.value.allowGuestControls
            when (action.type) {
                JamClientAction.JOIN -> {
                    val pid = action.participantId.ifBlank { conn.id }
                    conn.participantId = pid
                    hostParticipants.removeAll { it.id == pid }
                    hostParticipants += JamParticipant(
                        id = pid,
                        name = action.participantName.ifBlank { "Listener" },
                        isHost = false
                    )
                    syncHostParticipantsAndBroadcast()
                }
                JamClientAction.LEAVE -> {
                    val pid = action.participantId.ifBlank { conn.participantId.orEmpty() }
                    if (pid.isNotBlank()) {
                        hostParticipants.removeAll { it.id == pid }
                        syncHostParticipantsAndBroadcast()
                    }
                }
                JamClientAction.ADD_TO_QUEUE -> {
                    action.track?.let { t ->
                        if (playerController.state.value.currentTrack == null) {
                            playerController.playTrack(t, listOf(t))
                        } else {
                            playerController.appendToQueueEnd(t)
                        }
                        appendReaction(action.participantName.ifBlank { "Guest" }, "➕ ${t.title}")
                        broadcastHostState()
                    }
                }
                JamClientAction.PLAY_TRACK -> {
                    if (allowControls && action.track != null) {
                        val q = playerController.state.value.queue
                        playerController.playTrack(action.track, if (q.any { it.id == action.track.id }) q else q + action.track)
                    }
                }
                JamClientAction.TOGGLE_PLAY_PAUSE -> {
                    if (allowControls) playerController.togglePlayPause()
                }
                JamClientAction.SEEK -> {
                    if (allowControls) {
                        playerController.seekTo(action.positionMs)
                        broadcastHostState()
                    }
                }
                JamClientAction.SKIP_NEXT -> {
                    if (allowControls) playerController.skipNext()
                }
                JamClientAction.SKIP_PREVIOUS -> {
                    if (allowControls) playerController.skipPrevious(forcePrevious = true)
                }
                JamClientAction.REACTION -> {
                    if (action.emoji.isNotBlank()) {
                        appendReaction(action.participantName.ifBlank { "Guest" }, action.emoji)
                        broadcastHostState()
                    }
                }
            }
        }
    }

    private fun applyRemoteSyncOnGuest(sync: JamSyncState) {
        val elapsedMs = if (sync.isPlaying) {
            (System.currentTimeMillis() - sync.serverTimestampMs).coerceIn(0L, 4_000L)
        } else 0L
        val targetPosMs = (sync.positionMs + elapsedMs).coerceAtLeast(0L)

        _uiState.update {
            it.copy(
                role = JamRole.GUEST,
                isConnecting = false,
                roomId = sync.roomId,
                roomName = sync.roomName,
                jamCode = sync.jamCode,
                hostName = sync.hostName,
                participants = sync.participants,
                currentTrack = sync.currentTrack,
                queue = sync.queue,
                isPlaying = sync.isPlaying,
                positionMs = targetPosMs,
                allowGuestControls = sync.allowGuestControls,
                recentReactions = sync.recentReactions,
                errorMessage = null,
                statusBanner = "Listening with ${sync.hostName} • ${sync.participants.size} in Jam"
            )
        }

        if (isApplyingRemoteSync) return
        isApplyingRemoteSync = true
        try {
            val local = playerController.state.value
            val localPos = playerController.positionMs.value
            val remoteQueue = if (sync.queue.isNotEmpty()) sync.queue else listOfNotNull(sync.currentTrack)
            val remoteTrackId = sync.currentTrack?.id

            if (remoteTrackId != null && remoteQueue.isNotEmpty()) {
                val localIds = local.queue.map { it.id }
                val remoteIds = remoteQueue.map { it.id }
                if (local.currentTrack?.id != remoteTrackId || localIds != remoteIds) {
                    val idx = sync.currentIndex.takeIf { it in remoteQueue.indices }
                        ?: remoteQueue.indexOfFirst { it.id == remoteTrackId }.coerceAtLeast(0)
                    playerController.syncFromJam(remoteQueue, idx, targetPosMs, sync.isPlaying)
                } else {
                    if (local.isPlaying != sync.isPlaying) {
                        playerController.setPlayWhenReady(sync.isPlaying)
                    }
                    if (abs(localPos - targetPosMs) > 1_800L) {
                        playerController.seekTo(targetPosMs)
                    }
                }
            }
        } finally {
            isApplyingRemoteSync = false
        }
    }

    private fun sendClientAction(action: JamClientAction) {
        val ws = guestWebSocket ?: return
        runCatching { ws.send(json.encodeToString(action)) }
    }

    private fun registerNsdService(roomName: String, hostName: String, jamCode: String, port: Int) {
        val mgr = (context.getSystemService(Context.NSD_SERVICE) as? NsdManager) ?: return
        nsdManager = mgr
        val info = NsdServiceInfo().apply {
            serviceName = "LowKey_${roomName.replace(Regex("[^A-Za-z0-9]"), "").take(16)}_$port"
            serviceType = SERVICE_TYPE
            setPort(port)
            runCatching {
                setAttribute("roomName", roomName.take(40))
                setAttribute("hostName", hostName.take(30))
                setAttribute("jamCode", jamCode)
            }
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun unregisterNsdService() {
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            if (multicastLock == null) {
                multicastLock = wifi.createMulticastLock("lowkey_jam_nsd").apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) multicastLock?.acquire()
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
    }

    private fun findLocalIpv4Address(): String? {
        // 1. Prefer active Wi-Fi link properties IPv4 address
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val linkProps = cm.getLinkProperties(network)
                val wifiIp = linkProps?.linkAddresses
                    ?.map { it.address }
                    ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                    ?.hostAddress
                if (!wifiIp.isNullOrBlank()) return wifiIp
            }
        }

        // 2. Fallback to NetworkInterface scan, excluding VPN (tun/ppp) and cellular (rmnet/ccmni)
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val n = iface.name.lowercase()
                if (n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("rmnet") ||
                    n.startsWith("ccmni") || n.startsWith("v4-rmnet") || n.startsWith("dummy")
                ) continue
                val priority = when {
                    n.startsWith("wlan") -> 4
                    n.startsWith("ap") || n.startsWith("swlan") -> 3
                    n.startsWith("eth") -> 2
                    else -> 1
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        val bonus = if (addr.isSiteLocalAddress) 10 else 0
                        candidates += (priority + bonus) to host
                    }
                }
            }
            candidates.maxByOrNull { it.first }?.second
        }.getOrNull()
    }

    private fun collectBroadcastAddresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val n = iface.name.lowercase()
                if (n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("rmnet") || n.startsWith("ccmni")) continue
                for (ifAddr in iface.interfaceAddresses) {
                    val bcast = ifAddr.broadcast
                    if (bcast is Inet4Address) result += bcast
                }
            }
        }
        return result
    }

    companion object {
        private const val SERVICE_TYPE = "_lowkeyjam._tcp."
        private const val DEFAULT_WS_PORT = 8765
        private const val UDP_DISCOVERY_PORT = 8766
        private const val UDP_DISCOVER_PROBE = "LOWKEY_JAM_DISCOVER_V1"
        private const val UDP_DISCOVER_REPLY = "LOWKEY_JAM_HERE_V1:"

        fun encodeJamCode(ipv4: String, port: Int): String {
            val parts = ipv4.split(".")
            if (parts.size != 4) return "$ipv4:$port"
            val bytes = parts.mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..255 } }
            if (bytes.size != 4) return "$ipv4:$port"
            val hex = bytes.joinToString("") { "%02X".format(it) }
            return "LK-$hex-$port"
        }

        fun decodeJamTarget(raw: String): Pair<String, Int>? {
            val trimmed = raw.trim().uppercase()
            if (trimmed.startsWith("LK-")) {
                val segs = trimmed.split("-")
                if (segs.size == 3 && segs[1].length == 8) {
                    val hex = segs[1]
                    val port = segs[2].toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
                    val octets = (0 until 4).mapNotNull { idx ->
                        hex.substring(idx * 2, idx * 2 + 2).toIntOrNull(16)
                    }
                    if (octets.size == 4) {
                        return octets.joinToString(".") to port
                    }
                }
            }

            val clean = raw.trim().removePrefix("http://").removePrefix("ws://").substringBefore("/")
            val colonIdx = clean.lastIndexOf(':')
            return if (colonIdx > 0) {
                val ip = clean.substring(0, colonIdx).trim()
                val port = clean.substring(colonIdx + 1).trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
                if (isValidIpv4(ip)) ip to port else null
            } else {
                if (isValidIpv4(clean)) clean to DEFAULT_WS_PORT else null
            }
        }

        private fun isValidIpv4(ip: String): Boolean {
            val parts = ip.split(".")
            if (parts.size != 4) return false
            return parts.all { it.toIntOrNull()?.let { n -> n in 0..255 } == true }
        }
    }
}
