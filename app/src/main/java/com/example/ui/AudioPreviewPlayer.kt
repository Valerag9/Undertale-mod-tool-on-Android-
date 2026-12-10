package com.example.ui

import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Lightweight audio preview engine for embedded GameMaker AUDO streams (WAV/OGG/MP3).
 */
class AudioPreviewPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null

    private val _playingAudioId = MutableStateFlow<Int?>(null)
    val playingAudioId: StateFlow<Int?> = _playingAudioId.asStateFlow()

    fun togglePlay(context: Context, audioId: Int, bytes: ByteArray, formatLabel: String): Result<Unit> {
        if (_playingAudioId.value == audioId) {
            stop()
            return Result.success(Unit)
        }
        stop()
        return runCatching {
            val ext = when (formatLabel.uppercase()) {
                "WAV" -> "wav"
                "OGG" -> "ogg"
                "MP3" -> "mp3"
                else -> "bin"
            }
            val file = File(context.cacheDir, "undermod_preview_$audioId.$ext")
            file.writeBytes(bytes)
            tempFile = file

            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                _playingAudioId.value = null
            }
            mp.setOnErrorListener { _, _, _ ->
                _playingAudioId.value = null
                true
            }
            mp.prepare()
            mp.start()
            mediaPlayer = mp
            _playingAudioId.value = audioId
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingAudioId.value = null
        try {
            tempFile?.delete()
        } catch (_: Exception) {
        }
        tempFile = null
    }
}
