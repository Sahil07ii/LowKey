package com.lowkey.music.player.dsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.lowkey.music.domain.model.DolbyAtmosMode
import com.lowkey.music.domain.model.EqState
import com.lowkey.music.domain.model.EqualizerPreset
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Audiophile DSP engine with INDEPENDENT toggles and real hardware DSP pipelines:
 * 1. 10-Band Equalizer (equalizerEnabled)
 * 2. Bass Boost (bassBoostEnabled + bassBoostStrength -> Hardware BassBoost + Sub-Bass EQ boost)
 * 3. Dolby Atmos Spatial (dolbyAtmosEnabled + atmosMode -> Binaural Virtualizer + 3-band MBC + Spatial curve)
 * 4. Audio Enhancement / Normalization (LoudnessEnhancer + Limiter headroom)
 */
@Suppress("DEPRECATION")
@Singleton
class AudioEffectsController @Inject constructor() {

    private var currentSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var lastEqState: EqState = EqState()
    private var normalizationEnabled: Boolean = true
    private var enhancementEnabled: Boolean = true

    private val enhancementShelfDb = listOf(0.6f, 1.2f, 0.5f, 0f, -0.2f, 0.3f, 0.7f, 1.0f, 1.3f, 1.6f)
    private val atmosMusicCurveDb = listOf(2.0f, 3.0f, 1.0f, -1.5f, -1.0f, 0.8f, 2.2f, 2.8f, 3.6f, 4.0f)
    private val atmosStageCurveDb = listOf(3.0f, 4.0f, 1.2f, -2.0f, -2.5f, 0.5f, 2.5f, 3.5f, 4.5f, 4.8f)
    private val atmosNightCurveDb = listOf(1.5f, 2.5f, 1.5f, 0.5f, 1.0f, 2.8f, 3.2f, 2.0f, 1.5f, 1.2f)

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, 10,
                    true, 3,
                    false, 0,
                    true
                ).build()
                dynamicsProcessing = DynamicsProcessing(0, audioSessionId, config).apply {
                    val limiter = DynamicsProcessing.Limiter(
                        true,
                        true,
                        0,
                        1.0f,
                        50.0f,
                        4.0f,
                        -0.25f,
                        0.0f
                    )
                    setLimiterAllChannelsTo(limiter)
                }
            }
        } else {
            runCatching {
                legacyEqualizer = Equalizer(0, audioSessionId)
            }
        }

        runCatching { bassBoost = BassBoost(0, audioSessionId) }
        runCatching { virtualizer = Virtualizer(0, audioSessionId) }
        runCatching { loudnessEnhancer = LoudnessEnhancer(audioSessionId) }

        applyEqState(lastEqState)
        applyNormalization(normalizationEnabled)
        applyEnhancement(enhancementEnabled)
    }

    @Synchronized
    fun applyEnhancement(enabled: Boolean) {
        enhancementEnabled = enabled
        applyEqState(lastEqState)
        applyNormalization(normalizationEnabled)
    }

    @Synchronized
    fun applyEqState(state: EqState) {
        lastEqState = state
        val eqActive = state.equalizerEnabled
        val bassActive = state.bassBoostEnabled && state.bassBoostStrength > 0.01f
        val atmosActive = state.dolbyAtmosEnabled
        val anyDynamicsActive = eqActive || bassActive || atmosActive || enhancementEnabled

        val atmosCurve = when {
            !atmosActive -> List(10) { 0f }
            state.atmosMode == DolbyAtmosMode.STAGE_3D -> atmosStageCurveDb
            state.atmosMode == DolbyAtmosMode.NIGHT -> atmosNightCurveDb
            else -> atmosMusicCurveDb
        }

        // Extra punchy sub-bass reinforcement on 31Hz, 62Hz, 125Hz when Bass Boost toggle is ON
        val bassStrengthNorm = if (bassActive) state.bassBoostStrength.coerceIn(0f, 1f) else 0f
        val subBassCurve = listOf(
            bassStrengthNorm * 6.5f,
            bassStrengthNorm * 5.2f,
            bassStrengthNorm * 2.5f,
            0f, 0f, 0f, 0f, 0f, 0f, 0f
        )

        val combinedBands = List(10) { idx ->
            val userGain = if (eqActive) state.bandsDb.getOrElse(idx) { 0f } else 0f
            val enhGain = if (enhancementEnabled) enhancementShelfDb[idx] else 0f
            val atmGain = atmosCurve[idx]
            val bassGain = subBassCurve[idx]
            (userGain + enhGain + atmGain + bassGain).coerceIn(-12f, 12f)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    dp.enabled = anyDynamicsActive
                    val freqs = EqualizerPreset.BAND_FREQUENCIES_HZ
                    combinedBands.forEachIndexed { idx, clamped ->
                        if (idx < freqs.size) {
                            val band = DynamicsProcessing.EqBand(anyDynamicsActive, freqs[idx], clamped)
                            dp.setPreEqBandAllChannelsTo(idx, band)
                        }
                    }

                    val mbcCutoffs = listOf(180f, 3200f, 20000f)
                    val mbcPreGains = if (atmosActive) {
                        when (state.atmosMode) {
                            DolbyAtmosMode.STAGE_3D -> listOf(2.5f, 1.0f, 3.2f)
                            DolbyAtmosMode.NIGHT -> listOf(1.8f, 3.0f, 1.5f)
                            DolbyAtmosMode.MUSIC -> listOf(2.2f, 1.2f, 2.6f)
                        }
                    } else {
                        listOf(0f, 0f, 0f)
                    }
                    val mbcRatio = if (atmosActive && state.atmosMode == DolbyAtmosMode.NIGHT) 2.5f else 1.8f
                    for (b in 0 until 3) {
                        val mbcBand = DynamicsProcessing.MbcBand(
                            atmosActive,
                            mbcCutoffs[b],
                            8.0f,
                            80.0f,
                            mbcRatio,
                            -18.0f,
                            4.0f,
                            -55.0f,
                            1.0f,
                            mbcPreGains[b],
                            if (atmosActive) 1.0f else 0f
                        )
                        dp.setMbcBandAllChannelsTo(b, mbcBand)
                    }
                }
            }
        } else {
            legacyEqualizer?.let { eq ->
                runCatching {
                    eq.enabled = anyDynamicsActive
                    val range = eq.bandLevelRange
                    val minMb = range[0].toFloat()
                    val maxMb = range[1].toFloat()
                    val bandCount = eq.numberOfBands.toInt()
                    for (b in 0 until bandCount) {
                        val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                        val mappedDb = interpolateGainForFreq(centerHz, combinedBands)
                        val targetMb = (mappedDb * 100f).coerceIn(minMb, maxMb).roundToInt().toShort()
                        eq.setBandLevel(b.toShort(), targetMb)
                    }
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                val strength = (bassStrengthNorm * 1000f).roundToInt().toShort()
                bb.enabled = bassActive && strength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(if (bassActive) strength else 0.toShort())
                }
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                virt.enabled = atmosActive
                if (atmosActive) {
                    runCatching {
                        if (virt.canVirtualize(2, Virtualizer.VIRTUALIZATION_MODE_BINAURAL)) {
                            virt.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL)
                        } else {
                            virt.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_AUTO)
                        }
                    }
                    if (virt.strengthSupported) {
                        val virtStrength = when (state.atmosMode) {
                            DolbyAtmosMode.STAGE_3D -> 1000.toShort()
                            DolbyAtmosMode.MUSIC -> 880.toShort()
                            DolbyAtmosMode.NIGHT -> 680.toShort()
                        }
                        virt.setStrength(virtStrength)
                    }
                } else if (virt.strengthSupported) {
                    virt.setStrength(0.toShort())
                }
            }
        }

        applyNormalization(normalizationEnabled)
    }

    @Synchronized
    fun applyNormalization(enabled: Boolean) {
        normalizationEnabled = enabled
        val atmosActive = lastEqState.dolbyAtmosEnabled
        loudnessEnhancer?.let { enhancer ->
            runCatching {
                val active = enabled || enhancementEnabled || atmosActive
                enhancer.enabled = active
                val targetMb = when {
                    atmosActive && enhancementEnabled -> 280
                    atmosActive -> 220
                    enabled && enhancementEnabled -> 240
                    enhancementEnabled -> 180
                    enabled -> 140
                    else -> 0
                }
                enhancer.setTargetGain(targetMb)
            }
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
    }

    private fun interpolateGainForFreq(freqHz: Float, bandsDb: List<Float>): Float {
        val freqs = EqualizerPreset.BAND_FREQUENCIES_HZ
        if (freqHz <= freqs.first()) return bandsDb.first()
        if (freqHz >= freqs.last()) return bandsDb.last()
        for (i in 0 until freqs.lastIndex) {
            val f0 = freqs[i]
            val f1 = freqs[i + 1]
            if (freqHz in f0..f1) {
                val t = (freqHz - f0) / (f1 - f0)
                return bandsDb[i] + (bandsDb[i + 1] - bandsDb[i]) * t
            }
        }
        return 0f
    }
}
