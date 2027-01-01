package com.spinwheel.names.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Plays a short click as each slice passes the pointer. */
class TickPlayer {
    private var track: AudioTrack? = null
    private var lastTickNanos = 0L

    private fun ensureTrack(): AudioTrack? {
        track?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        val sampleRate = 22050
        val samples = 700 // ~32 ms
        val pcm = ShortArray(samples) { i ->
            val t = i / sampleRate.toDouble()
            val envelope = exp(-t * 95.0)
            // A crisp click: a short percussive blend with a quick high-frequency snap.
            val wave =
                sin(2.0 * PI * 1400.0 * t) * 0.55 +
                    sin(2.0 * PI * 2800.0 * t) * 0.30 +
                    sin(2.0 * PI * 700.0 * t) * 0.15
            val noise = ((i * 1103515245 + 12345).toInt() ushr 16) / 32768.0 - 1.0
            val mixed = (wave * 0.85 + noise * 0.15) * envelope
            (mixed * Short.MAX_VALUE * 0.95).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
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
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufferSize = maxOf(pcm.size * 2, minBuffer)
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attr)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .also { t ->
                    t.write(pcm, 0, pcm.size)
                    t.setVolume(AudioTrack.getMaxVolume())
                }
        }.getOrNull()?.also { track = it }
    }

    fun tick() {
        val now = System.nanoTime()
        if (now - lastTickNanos < 24_000_000L) return // throttle to avoid audio pile-up
        lastTickNanos = now
        ensureTrack()?.let { t ->
            runCatching {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.pause()
                    t.flush()
                }
                t.setPlaybackHeadPosition(0)
                t.play()
            }
        }
    }

    fun release() {
        runCatching { track?.release() }
        track = null
    }
}
