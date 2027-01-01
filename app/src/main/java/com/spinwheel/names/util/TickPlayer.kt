package com.spinwheel.names.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import com.spinwheel.names.R

/** Plays the bundled wheel spin sound. */
class TickPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun durationMs(): Int {
        return runCatching {
            val mmr = MediaMetadataRetriever()
            val afd = context.resources.openRawResourceFd(R.raw.wheel_spin)
            mmr.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            val duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull()
            mmr.release()
            duration
        }.getOrNull() ?: 4700
    }

    fun start() {
        stop()
        runCatching {
            val p = MediaPlayer.create(context, R.raw.wheel_spin) ?: return
            p.setOnCompletionListener { mp ->
                runCatching {
                    mp.seekTo(0)
                    mp.pause()
                }
            }
            p.start()
            player = p
        }
    }

    fun stop() {
        val p = player ?: return
        runCatching {
            if (p.isPlaying) p.stop()
            p.release()
        }
        player = null
    }

    fun release() {
        stop()
    }
}
