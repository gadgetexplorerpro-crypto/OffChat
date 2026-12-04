package com.example.data.repository

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

class VoiceRecorderPlayer(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingStartedAt: Long = 0L

    private var player: MediaPlayer? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    fun startRecording(): Boolean {
        if (_isRecording.value) return false
        val dir = File(context.filesDir, "offchat_voice").apply { mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
        return try {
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
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(24_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            currentRecordingFile = file
            recordingStartedAt = System.currentTimeMillis()
            _isRecording.value = true
            true
        } catch (_: Exception) {
            runCatching { file.delete() }
            recorder = null
            currentRecordingFile = null
            _isRecording.value = false
            false
        }
    }

    fun stopRecording(discard: Boolean = false): Pair<File, Long>? {
        val rec = recorder ?: return null
        val file = currentRecordingFile
        val durationMs = (System.currentTimeMillis() - recordingStartedAt).coerceAtLeast(500L)
        runCatching {
            rec.stop()
        }
        runCatching {
            rec.release()
        }
        recorder = null
        currentRecordingFile = null
        _isRecording.value = false

        if (discard || file == null || !file.exists()) {
            file?.delete()
            return null
        }
        return file to durationMs
    }

    fun togglePlayback(messageId: String, filePathOrUri: String) {
        if (_playingMessageId.value == messageId) {
            stopPlayback()
            return
        }
        stopPlayback()
        try {
            val mp = MediaPlayer().apply {
                if (filePathOrUri.startsWith("content://")) {
                    setDataSource(context, android.net.Uri.parse(filePathOrUri))
                } else {
                    setDataSource(filePathOrUri.removePrefix("file://"))
                }
                prepare()
                setOnCompletionListener {
                    _playingMessageId.value = null
                    runCatching { release() }
                    player = null
                }
                start()
            }
            player = mp
            _playingMessageId.value = messageId
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _playingMessageId.value = null
    }
}
