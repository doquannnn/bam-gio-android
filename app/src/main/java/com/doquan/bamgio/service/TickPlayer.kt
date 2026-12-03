package com.doquan.bamgio.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Tiếng tích 3-2-1, cùng công thức với CountdownAudio.swift (0,11 s; 1050 Hz + hoạ âm).
 * Không xin audio focus nên nhạc YouTube/Spotify đang phát vẫn chạy (tương đương
 * `mixWithOthers` của iOS). Âm lượng tích nhân với âm lượng media của máy.
 */
class TickPlayer {
    private val sampleRate = 44_100
    private val pcm: ShortArray = buildTick()
    private var track: AudioTrack? = null

    private fun buildTick(): ShortArray {
        val duration = 0.11
        val frames = (sampleRate * duration).toInt()
        return ShortArray(frames) { i ->
            val t = i.toDouble() / sampleRate
            val attack = min(1.0, t / 0.004)
            val release = min(1.0, maxOf(0.0, duration - t) / 0.035)
            val tone = sin(2 * PI * 1_050 * t) + 0.55 * sin(2 * PI * 2_100 * t) + 0.25 * sin(2 * PI * 3_150 * t)
            (tone / 1.8 * attack * release * 0.9 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun ensureTrack(): AudioTrack? {
        track?.let { return it }
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
                .also { it.write(pcm, 0, pcm.size) }
        }.getOrNull().also { track = it }
    }

    /** Phát một tiếng tích. Trả về false khi không mở được đầu ra âm thanh. */
    fun play(volume: Float): Boolean {
        if (volume <= 0f) return true
        val t = ensureTrack() ?: return false
        return runCatching {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            t.reloadStaticData()
            t.setVolume(volume.coerceIn(0f, 1f))
            t.play()
        }.isSuccess
    }

    fun release() {
        track?.release()
        track = null
    }
}
