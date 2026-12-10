package com.lowkey.music.jam

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Lightweight embedded RFC 6455 WebSocket + HTTP info server for local Wi-Fi / Hotspot Jam sync.
 */
class JamHostServer(
    private val scope: CoroutineScope,
    private val infoProvider: () -> String,
    private val initialStateProvider: () -> String,
    private val onClientMessage: (ClientConnection, String) -> Unit,
    private val onClientDisconnected: (ClientConnection) -> Unit
) {
    class ClientConnection(
        val id: String,
        private val socket: Socket,
        private val output: OutputStream
    ) {
        var participantId: String? = null
        private val writeLock = Any()

        fun sendText(text: String): Boolean {
            return runCatching {
                val payload = text.toByteArray(Charsets.UTF_8)
                synchronized(writeLock) {
                    writeWebSocketFrame(output, 0x1, payload)
                }
                true
            }.getOrDefault(false)
        }

        fun close() {
            runCatching {
                synchronized(writeLock) {
                    writeWebSocketFrame(output, 0x8, ByteArray(0))
                }
            }
            runCatching { socket.close() }
        }
    }

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val clients = CopyOnWriteArrayList<ClientConnection>()

    val boundPort: Int
        get() = serverSocket?.localPort ?: 0

    fun start(preferredPort: Int = 8765): Int {
        stop()
        val ss = runCatching { ServerSocket(preferredPort) }
            .getOrElse { ServerSocket(0) }
        serverSocket = ss

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !ss.isClosed) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                launch(Dispatchers.IO) {
                    handleSocket(socket)
                }
            }
        }
        return ss.localPort
    }

    fun broadcast(text: String) {
        val dead = mutableListOf<ClientConnection>()
        for (client in clients) {
            if (!client.sendText(text)) {
                dead += client
            }
        }
        if (dead.isNotEmpty()) {
            clients.removeAll(dead.toSet())
            dead.forEach {
                runCatching { it.close() }
                onClientDisconnected(it)
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        clients.forEach { it.close() }
        clients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleSocket(socket: Socket) {
        runCatching {
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val headers = readHttpHeaders(input) ?: run {
                socket.close()
                return
            }
            val requestLine = headers.firstOrNull().orEmpty()
            val headerMap = headers.drop(1)
                .mapNotNull { line ->
                    val idx = line.indexOf(':')
                    if (idx <= 0) null
                    else line.substring(0, idx).trim().lowercase() to line.substring(idx + 1).trim()
                }
                .toMap()

            val wsKey = headerMap["sec-websocket-key"]
            val upgrade = headerMap["upgrade"]
            if (wsKey != null && upgrade.equals("websocket", ignoreCase = true)) {
                val acceptKey = computeAcceptKey(wsKey)
                val response = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: $acceptKey\r\n\r\n")
                }
                output.write(response.toByteArray(Charsets.US_ASCII))
                output.flush()

                val conn = ClientConnection(
                    id = "${socket.inetAddress.hostAddress}:${socket.port}",
                    socket = socket,
                    output = output
                )
                clients += conn
                conn.sendText(initialStateProvider())

                readWebSocketLoop(input, output, conn)
                clients.remove(conn)
                conn.close()
                onClientDisconnected(conn)
            } else {
                val body = if (requestLine.contains("/info")) infoProvider() else """{"status":"ok"}"""
                val bytes = body.toByteArray(Charsets.UTF_8)
                val resp = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: application/json; charset=utf-8\r\n")
                    append("Content-Length: ${bytes.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                output.write(resp.toByteArray(Charsets.US_ASCII))
                output.write(bytes)
                output.flush()
                socket.close()
            }
        }.onFailure {
            runCatching { socket.close() }
        }
    }

    private fun readHttpHeaders(input: InputStream): List<String>? {
        val lines = mutableListOf<String>()
        val current = ByteArrayOutputStream()
        while (lines.size < 64) {
            val b = input.read()
            if (b == -1) return null
            if (b == '\n'.code) {
                val line = current.toString("UTF-8").trimEnd('\r')
                current.reset()
                if (line.isEmpty()) break
                lines += line
            } else {
                current.write(b)
            }
        }
        return lines.takeIf { it.isNotEmpty() }
    }

    private fun readWebSocketLoop(
        input: InputStream,
        output: OutputStream,
        conn: ClientConnection
    ) {
        while (!Thread.currentThread().isInterrupted) {
            val b0 = input.read()
            if (b0 == -1) break
            val b1 = input.read()
            if (b1 == -1) break

            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var payloadLen = (b1 and 0x7F).toLong()
            if (payloadLen == 126L) {
                val hi = input.read()
                val lo = input.read()
                if (hi == -1 || lo == -1) break
                payloadLen = ((hi shl 8) or lo).toLong()
            } else if (payloadLen == 127L) {
                var len = 0L
                for (i in 0 until 8) {
                    val next = input.read()
                    if (next == -1) throw EOFException()
                    len = (len shl 8) or next.toLong()
                }
                payloadLen = len
            }

            if (payloadLen < 0 || payloadLen > 1_048_576L) break

            val maskKey = if (masked) {
                ByteArray(4).also { readFully(input, it) }
            } else null

            val payload = ByteArray(payloadLen.toInt())
            if (payload.isNotEmpty()) {
                readFully(input, payload)
                if (maskKey != null) {
                    for (i in payload.indices) {
                        payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                    }
                }
            }

            when (opcode) {
                0x8 -> break // Close
                0x9 -> { // Ping -> Pong
                    runCatching { writeWebSocketFrame(output, 0xA, payload) }
                }
                0x1, 0x2 -> {
                    val text = String(payload, Charsets.UTF_8)
                    onClientMessage(conn, text)
                }
            }
        }
    }

    private fun readFully(input: InputStream, dest: ByteArray) {
        var offset = 0
        while (offset < dest.size) {
            val read = input.read(dest, offset, dest.size - offset)
            if (read == -1) throw EOFException()
            offset += read
        }
    }

    private fun computeAcceptKey(clientKey: String): String {
        val magic = "${clientKey.trim()}258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val hash = MessageDigest.getInstance("SHA-1").digest(magic.toByteArray(Charsets.US_ASCII))
        return Base64.getEncoder().encodeToString(hash)
    }

    companion object {
        private fun writeWebSocketFrame(output: OutputStream, opcode: Int, payload: ByteArray) {
            output.write(0x80 or (opcode and 0x0F))
            val len = payload.size
            when {
                len < 126 -> output.write(len)
                len <= 65535 -> {
                    output.write(126)
                    output.write((len ushr 8) and 0xFF)
                    output.write(len and 0xFF)
                }
                else -> {
                    output.write(127)
                    val l = len.toLong()
                    for (shift in 56 downTo 0 step 8) {
                        output.write(((l ushr shift) and 0xFF).toInt())
                    }
                }
            }
            if (payload.isNotEmpty()) {
                output.write(payload)
            }
            output.flush()
        }
    }
}
