package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.example.physics.SoundEvent
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine {
    companion object {
        private const val SAMPLE_RATE = 22050
    }

    var enabled: Boolean = true
    private val buffers = HashMap<SoundEvent, ShortArray>()
    private val lastPlayedMs = HashMap<SoundEvent, Long>()

    init {
        thread(isDaemon = true, name = "sfx_synth") {
            buffers[SoundEvent.GUNSHOT] = synthGunshot(durationMs = 115, pitchStart = 340f)
            buffers[SoundEvent.SHOTGUN_BLAST] = synthGunshot(durationMs = 185, pitchStart = 180f)
            buffers[SoundEvent.EXPLOSION] = synthExplosion()
            buffers[SoundEvent.SLASH] = synthSlash()
            buffers[SoundEvent.IMPACT] = synthImpact()
            buffers[SoundEvent.ELECTRIC_ZAP] = synthZap()
            buffers[SoundEvent.SPLASH] = synthSplash()
            buffers[SoundEvent.SPAWN] = synthPop(freq = 440f, durationMs = 65)
            buffers[SoundEvent.SNAP] = synthImpact(freq = 520f, durationMs = 70)
        }
    }

    fun play(event: SoundEvent) {
        if (!enabled) return
        val pcm = buffers[event] ?: return
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[event] ?: 0L
        val minGap = when (event) {
            SoundEvent.IMPACT, SoundEvent.SPLASH -> 95L
            SoundEvent.ELECTRIC_ZAP -> 110L
            else -> 40L
        }
        if (now - prev < minGap) return
        lastPlayedMs[event] = now

        thread(isDaemon = true) {
            runCatching {
                val track = AudioTrack(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                    pcm.size * 2,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(pcm, 0, pcm.size)
                track.setNotificationMarkerPosition(pcm.size)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack) {
                        runCatching {
                            t.stop()
                            t.release()
                        }
                    }

                    override fun onPeriodicNotification(t: AudioTrack) = Unit
                })
                track.play()
            }
        }
    }

    fun release() {
        buffers.clear()
    }

    private fun synthGunshot(durationMs: Int, pitchStart: Float): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 24f)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.72f
            val tone = sin(2f * PI.toFloat() * (pitchStart * exp(-t * 14f)) * t) * 0.48f
            ((noise + tone) * env * 22000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthExplosion(): ShortArray {
        val count = (SAMPLE_RATE * 420) / 1000
        var lowPass = 0f
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 6.5f)
            val raw = Random.nextFloat() * 2f - 1f
            lowPass = lowPass * 0.86f + raw * 0.14f
            val sub = sin(2f * PI.toFloat() * 58f * t) * 0.55f
            ((lowPass * 1.6f + sub) * env * 25000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthSlash(): ShortArray {
        val count = (SAMPLE_RATE * 90) / 1000
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin(PI.toFloat() * (i.toFloat() / count))
            val sweep = sin(2f * PI.toFloat() * (980f - t * 4200f) * t) * 0.4f
            val air = (Random.nextFloat() * 2f - 1f) * 0.45f
            ((sweep + air) * env * 16000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthImpact(freq: Float = 160f, durationMs: Int = 85): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 36f)
            val thud = sin(2f * PI.toFloat() * freq * t) * 0.65f
            val click = (Random.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 60f)
            ((thud + click) * env * 18000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthZap(): ShortArray {
        val count = (SAMPLE_RATE * 130) / 1000
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 14f)
            val buzz = if ((i / 18) % 2 == 0) 0.55f else -0.55f
            val crackle = (Random.nextFloat() * 2f - 1f) * 0.4f
            ((buzz + crackle) * env * 15000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthSplash(): ShortArray {
        val count = (SAMPLE_RATE * 175) / 1000
        var filt = 0f
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 12f)
            val noise = Random.nextFloat() * 2f - 1f
            filt = filt * 0.65f + noise * 0.35f
            (filt * env * 16500f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun synthPop(freq: Float, durationMs: Int): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 42f)
            val wave = sin(2f * PI.toFloat() * (freq + t * 1400f) * t)
            (wave * env * 14000f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
