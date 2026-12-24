package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

/**
 * Handles high-quality local AAC-LC voice message recording (48 kHz / 128 kbps)
 * and MediaPlayer playback persisted under app-private files storage.
 */
class VoiceMessageRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<File> = runCatching {
        stopAndReleaseQuietly()
        val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "vn_${UUID.randomUUID().toString().take(8)}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(128_000)
        mr.setAudioSamplingRate(48_000)
        mr.setAudioChannels(1)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        outputFile = file
        startedAtMs = System.currentTimeMillis()
        file
    }

    fun stop(): Pair<File, Int>? {
        val file = outputFile ?: return null
        val durationSec = (((System.currentTimeMillis() - startedAtMs) / 1000L).toInt()).coerceAtLeast(1)
        return try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            outputFile = null
            if (file.exists() && file.length() > 0L) Pair(file, durationSec) else null
        } catch (_: Exception) {
            stopAndReleaseQuietly()
            file.delete()
            null
        }
    }

    fun cancel() {
        val file = outputFile
        stopAndReleaseQuietly()
        file?.delete()
    }

    private fun stopAndReleaseQuietly() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile = null
    }
}

class VoiceMessagePlayer {
    private var player: MediaPlayer? = null
    var activePath: String? = null
        private set

    fun play(
        path: String,
        onComplete: () -> Unit,
        onError: () -> Unit
    ): Boolean {
        stop()
        val file = File(path)
        if (!file.exists() || file.length() == 0L) {
            onError()
            return false
        }
        return try {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    activePath = null
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    activePath = null
                    onError()
                    true
                }
                prepare()
                start()
            }
            player = mp
            activePath = path
            true
        } catch (_: Exception) {
            stop()
            onError()
            false
        }
    }

    fun progress(): Float {
        val mp = player ?: return 0f
        return try {
            val dur = mp.duration.coerceAtLeast(1)
            (mp.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun isPlaying(path: String): Boolean {
        return try {
            activePath == path && player?.isPlaying == true
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        activePath = null
    }
}
