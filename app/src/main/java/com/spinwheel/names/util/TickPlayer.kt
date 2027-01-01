package com.spinwheel.names.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.sin
import kotlin.math.exp

/** Plays a short wooden "tick" as each slice passes the pointer. */
class TickPlayer {
    private var track: AudioTrack? = null
    private var lastTickNanos = 0L

    private fun ensureTrack(): AudioTrack? {
        if (track != null) return track
        val sampleRate = 22050
        val samples = 420 // ~19 ms
        val pcm = ShortArray(samples) { i ->
            val t = i / sampleRate.toDouble()
            val envelope = exp(-t * 190.0)
            ((sin(2 * Math.PI * 1150 * t) * 0.55 + sin(2 * Math.PI * 2100 * t) * 0.25)
                * envelope * Short.MAX_VALUE).toInt().toShort()
        }
        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attr)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .also { it.write(pcm, 0, pcm.size) }
        }.getOrNull().also { track = it }
    }

    fun tick() {
        val now = System.nanoTime()
        if (now - lastTickNanos < 28_000_000L) return // throttle to avoid audio pile-up
        lastTickNanos = now
        ensureTrack()?.let { t ->
            runCatching {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
                t.reloadStaticData()
                t.play()
            }
        }
    }

    fun release() {
        runCatching { track?.release() }
        track = null
    }
}
