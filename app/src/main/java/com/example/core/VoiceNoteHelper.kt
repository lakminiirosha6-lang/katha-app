package com.example.core

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Compact voice note recorder/player that encodes short recordings (< 30s)
 * as compact AAC/M4A base64 data URIs suitable for Firestore storage.
 */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        stopAndDiscard()
        val file = File(context.cacheDir, "katha_voice_${System.currentTimeMillis()}.m4a")
        outputFile = file
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioChannels(1)
            setAudioEncodingBitRate(24_000)
            setMaxDuration(MAX_DURATION_SEC * 1000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        startedAtMs = System.currentTimeMillis()
    }

    suspend fun stopAndEncode(): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        val file = outputFile
        val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
            .toInt()
            .coerceIn(1, MAX_DURATION_SEC)
        try {
            recorder?.run {
                try {
                    stop()
                } catch (_: Exception) {
                }
                release()
            }
            recorder = null
            if (file == null || !file.exists() || file.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Recording is empty"))
            }
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:audio/mp4;base64,$encoded"
            if (dataUri.length > MAX_AUDIO_BASE64_LEN) {
                return@withContext Result.failure(IllegalArgumentException("Voice note too long"))
            }
            Result.success(dataUri to durationSec)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            file?.delete()
            outputFile = null
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.run {
                try {
                    stop()
                } catch (_: Exception) {
                }
                release()
            }
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    companion object {
        const val MAX_DURATION_SEC = 45
        const val MAX_AUDIO_BASE64_LEN = 380_000
    }
}

object VoiceNotePlayer {
    private var activePlayer: MediaPlayer? = null
    private var activeKey: String? = null
    private var tempFile: File? = null

    fun play(
        context: Context,
        key: String,
        audioDataUri: String,
        onComplete: () -> Unit,
        onError: () -> Unit
    ) {
        stop()
        try {
            val base64Part = audioDataUri.substringAfter("base64,", audioDataUri)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            val file = File(context.cacheDir, "katha_play_${key.hashCode()}.m4a")
            file.writeBytes(bytes)
            tempFile = file
            activeKey = key
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError()
                    true
                }
                prepare()
                start()
            }
            activePlayer = player
        } catch (_: Exception) {
            stop()
            onError()
        }
    }

    fun stop() {
        try {
            activePlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            activePlayer?.release()
        } catch (_: Exception) {
        }
        activePlayer = null
        activeKey = null
        tempFile?.delete()
        tempFile = null
    }

    fun formatDuration(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return "%d:%02d".format(m, s)
    }
}
