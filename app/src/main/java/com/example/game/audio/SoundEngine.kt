package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.save.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundCue {
    RIFLE_SHOT, SMG_SHOT, LMG_SHOT, SNIPER_SHOT, SHOTGUN_BLAST, PISTOL_SHOT,
    TANK_CANNON, EXPLOSION, RELOAD_CLACK, HITMARKER, HEADSHOT_PING,
    FOOTSTEP, BUILD_HAMMER, REVIVE_SYRINGE, UI_CLICK, WHIZ_BY, RADIO_CHIRP
}

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private val clips = mutableMapOf<SoundCue, ShortArray>()
    @Volatile
    private var settings = GameSettings()
    private val activeStreams = java.util.concurrent.atomic.AtomicInteger(0)
    private val maxConcurrentStreams = 6

    init {
        generateAllClips()
    }

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun shutdown() {
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun generateAllClips() {
        clips[SoundCue.RIFLE_SHOT] = synthNoiseBurst(0.18f, decay = 22f, lowFreq = 150f, punch = 0.85f)
        clips[SoundCue.SMG_SHOT] = synthNoiseBurst(0.10f, decay = 32f, lowFreq = 240f, punch = 0.65f)
        clips[SoundCue.LMG_SHOT] = synthNoiseBurst(0.15f, decay = 24f, lowFreq = 175f, punch = 0.80f)
        clips[SoundCue.SNIPER_SHOT] = synthNoiseBurst(0.32f, decay = 13f, lowFreq = 115f, punch = 1.0f)
        clips[SoundCue.SHOTGUN_BLAST] = synthNoiseBurst(0.28f, decay = 15f, lowFreq = 95f, punch = 1.0f)
        clips[SoundCue.PISTOL_SHOT] = synthNoiseBurst(0.11f, decay = 34f, lowFreq = 260f, punch = 0.6f)
        clips[SoundCue.TANK_CANNON] = synthNoiseBurst(0.60f, decay = 6.5f, lowFreq = 58f, punch = 1.0f)
        clips[SoundCue.EXPLOSION] = synthNoiseBurst(0.75f, decay = 5.0f, lowFreq = 48f, punch = 1.0f)
        clips[SoundCue.RELOAD_CLACK] = synthMetallicClick(0.14f, 620f, 940f)
        clips[SoundCue.HITMARKER] = synthMetallicClick(0.06f, 1250f, 1800f)
        clips[SoundCue.HEADSHOT_PING] = synthMetallicClick(0.11f, 1950f, 2400f)
        clips[SoundCue.FOOTSTEP] = synthNoiseBurst(0.06f, decay = 48f, lowFreq = 110f, punch = 0.3f)
        clips[SoundCue.BUILD_HAMMER] = synthMetallicClick(0.12f, 440f, 320f)
        clips[SoundCue.REVIVE_SYRINGE] = synthTone(0.22f, 880f, 1320f)
        clips[SoundCue.UI_CLICK] = synthMetallicClick(0.04f, 950f, 1200f)
        clips[SoundCue.WHIZ_BY] = synthTone(0.14f, 1400f, 520f)
        clips[SoundCue.RADIO_CHIRP] = synthTone(0.16f, 1100f, 1480f)
    }

    fun play(cue: SoundCue, distanceMeters: Float = 0f, isIndoor: Boolean = false, isVoice: Boolean = false) {
        val clip = clips[cue] ?: return
        val s = settings
        val categoryVol = if (isVoice) s.voiceVolume else s.sfxVolume
        val atten = (1f / (1f + distanceMeters * 0.045f)).coerceIn(0f, 1f)
        val indoorBoost = if (isIndoor) 1.12f else 1.0f
        val gain = (s.masterVolume * categoryVol * atten * indoorBoost).coerceIn(0f, 1f)
        if (gain < 0.03f) return
        if (activeStreams.get() >= maxConcurrentStreams) return

        scope.launch {
            activeStreams.incrementAndGet()
            var track: AudioTrack? = null
            try {
                val scaled = ShortArray(clip.size) { i ->
                    (clip[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val bufBytes = scaled.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(scaled, 0, scaled.size)
                track.play()
                val durationMs = (scaled.size * 1000L) / sampleRate + 35L
                kotlinx.coroutines.delay(durationMs)
                runCatching { track.stop() }
            } catch (_: Throwable) {
                // Ignore audio hardware contention on low-end or headless devices
            } finally {
                runCatching { track?.release() }
                activeStreams.updateAndGet { cur -> (cur - 1).coerceAtLeast(0) }
            }
        }
    }

    private fun synthNoiseBurst(durationSec: Float, decay: Float, lowFreq: Float, punch: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(128)
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-decay * t)
            val noise = (Random.nextFloat() * 2f - 1f)
            lp = lp * 0.65f + noise * 0.35f
            val thump = sin(2.0 * PI * lowFreq * t * exp(-6f * t)).toFloat() * punch
            val sample = ((lp * 0.7f + thump * 0.55f) * env).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.75f).toInt().toShort()
        }
        return out
    }

    private fun synthMetallicClick(durationSec: Float, f1: Float, f2: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(128)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-35f * t)
            val s = (sin(2.0 * PI * f1 * t) * 0.6 + sin(2.0 * PI * f2 * t) * 0.4).toFloat() * env
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.55f).toInt().toShort()
        }
        return out
    }

    private fun synthTone(durationSec: Float, startHz: Float, endHz: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(128)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(progress * PI).toFloat()
            out[i] = (sin(phase).toFloat() * env * Short.MAX_VALUE * 0.45f).toInt().toShort()
        }
        return out
    }
}
