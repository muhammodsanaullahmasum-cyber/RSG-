package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class VoiceUiState(
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val playingMessageId: String? = null,
    val isPlaying: Boolean = false,
    val playbackPositionMs: Int = 0,
    val playbackDurationMs: Int = 0
)

class RsgAudioVoiceManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private val lock = Any()
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartedAt: Long = 0L
    private var recordingTickerJob: Job? = null

    private var player: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    fun startRecording(): Result<Unit> {
        stopPlayback()
        cancelRecording()
        return synchronized(lock) {
            try {
                val dir = File(context.cacheDir, "voice_notes")
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, "rsg_voice_${System.currentTimeMillis()}.m4a")
                val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                mediaRecorder.apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(64_000)
                    setAudioSamplingRate(44_100)
                    setAudioChannels(1)
                    setMaxDuration(60_000)
                    setOutputFile(outFile.absolutePath)
                    prepare()
                    start()
                }
                recorder = mediaRecorder
                recordingFile = outFile
                recordingStartedAt = System.currentTimeMillis()
                _voiceState.value = _voiceState.value.copy(isRecording = true, recordingElapsedMs = 0L)

                recordingTickerJob?.cancel()
                recordingTickerJob = scope.launch(Dispatchers.Main) {
                    while (isActive && _voiceState.value.isRecording) {
                        val elapsed = System.currentTimeMillis() - recordingStartedAt
                        _voiceState.value = _voiceState.value.copy(recordingElapsedMs = elapsed)
                        delay(200L)
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e("RsgVoice", "Failed to start recording: ${e.message}", e)
                releaseRecorderLocked(deleteFile = true)
                _voiceState.value = _voiceState.value.copy(isRecording = false, recordingElapsedMs = 0L)
                Result.failure(e)
            }
        }
    }

    fun stopAndEncodeRecording(): EncodedAttachmentResult {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        val file: File?
        val elapsed: Long
        var stopFailed = false
        synchronized(lock) {
            file = recordingFile
            elapsed = System.currentTimeMillis() - recordingStartedAt
            val rec = recorder
            recorder = null
            recordingFile = null
            if (rec != null) {
                try {
                    rec.stop()
                } catch (e: RuntimeException) {
                    stopFailed = true
                    Log.w("RsgVoice", "MediaRecorder stop error: ${e.message}")
                }
                runCatching { rec.reset() }
                runCatching { rec.release() }
            }
            _voiceState.value = _voiceState.value.copy(isRecording = false, recordingElapsedMs = 0L)
        }

        if (file == null || !file.exists() || file.length() <= 0L || elapsed < 500L || stopFailed && file.length() <= 0L) {
            runCatching { file?.delete() }
            return EncodedAttachmentResult(false, errorMessage = "Hold/record at least 1 second for a voice note.")
        }
        return RsgAttachmentCodec.encodeVoiceFile(file)
    }

    fun cancelRecording() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        synchronized(lock) {
            releaseRecorderLocked(deleteFile = true)
            _voiceState.value = _voiceState.value.copy(isRecording = false, recordingElapsedMs = 0L)
        }
    }

    private fun releaseRecorderLocked(deleteFile: Boolean) {
        val rec = recorder
        recorder = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        if (deleteFile) {
            runCatching { recordingFile?.delete() }
        }
        recordingFile = null
    }

    fun togglePlayVoiceMessage(message: MessageEntity): Boolean {
        val current = _voiceState.value
        if (current.playingMessageId == message.messageId && current.isPlaying) {
            stopPlayback()
            return true
        }
        stopPlayback()
        val file = RsgAttachmentCodec.ensureLocalFileForAttachment(
            context = context,
            messageId = message.messageId,
            attachmentType = message.attachmentType,
            attachmentName = message.attachmentName,
            attachmentUri = message.attachmentUri,
            existingLocalPath = message.localFilePath
        ) ?: return false

        return try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                start()
            }
            player = mp
            _voiceState.value = _voiceState.value.copy(
                playingMessageId = message.messageId,
                isPlaying = true,
                playbackPositionMs = 0,
                playbackDurationMs = mp.duration.coerceAtLeast(1)
            )
            playbackTickerJob?.cancel()
            playbackTickerJob = scope.launch(Dispatchers.Main) {
                while (isActive && player != null) {
                    val pos = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
                    val dur = runCatching { player?.duration ?: 1 }.getOrDefault(1)
                    _voiceState.value = _voiceState.value.copy(
                        playbackPositionMs = pos,
                        playbackDurationMs = dur.coerceAtLeast(1)
                    )
                    delay(150L)
                }
            }
            true
        } catch (e: Exception) {
            Log.e("RsgVoice", "Playback failed: ${e.message}", e)
            stopPlayback()
            false
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        _voiceState.value = _voiceState.value.copy(
            playingMessageId = null,
            isPlaying = false,
            playbackPositionMs = 0,
            playbackDurationMs = 0
        )
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }
}
