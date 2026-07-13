package com.maud.app.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.maud.app.MainActivity
import com.maud.app.R
import com.maud.app.data.ChunkEntity
import com.maud.app.data.RecordingEntity
import com.maud.app.data.RecordingRepository
import com.maud.app.transcription.TranscriptionScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class RecordingService : Service() {

    @Inject lateinit var repository: RecordingRepository
    @Inject lateinit var transcriptionScheduler: TranscriptionScheduler

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var recordingId: String? = null
    private var chunkIndex = 0
    private var chunkJob: Job? = null
    private var audioDir: File? = null
    private var currentChunkFile: File? = null
    private var chunkStartedAt = 0L
    private var sessionStartedAt = 0L
    private val silenceGate = SilenceGate()
    private var amplitudeJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingSession()
                return START_NOT_STICKY
            }
            else -> startRecordingSession()
        }
        return START_STICKY
    }

    private fun startRecordingSession() {
        if (recordingId != null) return

        val id = UUID.randomUUID().toString()
        recordingId = id
        sessionStartedAt = System.currentTimeMillis()
        chunkIndex = 0

        val dir = File(filesDir, "recordings/$id").apply { mkdirs() }
        audioDir = dir

        scope.launch {
            repository.upsertRecording(
                RecordingEntity(
                    id = id,
                    title = "Recording in progress",
                    startedAt = sessionStartedAt,
                    status = "recording",
                    localAudioDir = dir.absolutePath,
                )
            )
        }

        startForegroundNotification()
        rotateChunk(first = true)

        chunkJob = scope.launch {
            while (isActive) {
                delay(CHUNK_MS)
                rotateChunk(first = false)
            }
        }

        RecordingState.setActive(true, id, sessionStartedAt)
    }

    private fun rotateChunk(first: Boolean) {
        val id = recordingId ?: return
        val dir = audioDir ?: return

        val finishedFile = currentChunkFile
        val finishedIndex = chunkIndex - 1
        val finishedStarted = chunkStartedAt
        val finishedDuration = if (finishedFile != null) {
            SystemClock.elapsedRealtime() - finishedStarted
        } else 0L

        stopRecorderQuietly()

        if (!first && finishedFile != null && finishedFile.exists() && finishedFile.length() > 0) {
            val gate = silenceGate.snapshot()
            val chunkId = "$id-$finishedIndex"
            val status = if (gate.shouldUpload) "pending" else "skipped"
            scope.launch {
                repository.upsertChunk(
                    ChunkEntity(
                        id = chunkId,
                        recordingId = id,
                        chunkIndex = finishedIndex,
                        filePath = finishedFile.absolutePath,
                        startedAtMs = finishedStarted,
                        durationMs = finishedDuration,
                        uploadStatus = status,
                        speechRatio = gate.speechRatio,
                        errorMessage = if (status == "skipped") {
                            "Near-silent chunk skipped (speechRatio=${"%.3f".format(gate.speechRatio)})"
                        } else {
                            null
                        },
                    )
                )
                if (status == "pending") {
                    transcriptionScheduler.enqueueUpload()
                }
            }
        }

        val nextFile = File(dir, "chunk_${chunkIndex.toString().padStart(4, '0')}.m4a")
        currentChunkFile = nextFile
        chunkStartedAt = SystemClock.elapsedRealtime()
        silenceGate.reset()
        startRecorder(nextFile)
        startAmplitudeSampling()
        chunkIndex += 1
    }

    private fun startRecorder(file: File) {
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(64_000)
        mr.setAudioSamplingRate(16_000)
        mr.setAudioChannels(1)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
    }

    private fun startAmplitudeSampling() {
        amplitudeJob?.cancel()
        amplitudeJob = scope.launch {
            // First getMaxAmplitude() after start is often 0; give the encoder a beat.
            delay(SilenceGate.SAMPLE_INTERVAL_MS)
            while (isActive) {
                silenceGate.sample(recorder)
                delay(SilenceGate.SAMPLE_INTERVAL_MS)
            }
        }
    }

    private fun stopRecorderQuietly() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        try {
            recorder?.apply {
                stop()
                reset()
                release()
            }
        } catch (_: Exception) {
        } finally {
            recorder = null
        }
    }

    private fun stopRecordingSession() {
        chunkJob?.cancel()
        chunkJob = null
        rotateChunk(first = false)
        stopRecorderQuietly()

        val id = recordingId
        val started = sessionStartedAt
        if (id != null) {
            scope.launch {
                val existing = repository.getRecording(id)
                if (existing != null) {
                    val ended = System.currentTimeMillis()
                    repository.updateRecording(
                        existing.copy(
                            endedAt = ended,
                            durationSeconds = ((ended - started) / 1000).coerceAtLeast(0),
                            status = "processing",
                            chunkCount = chunkIndex,
                            title = "Processing…",
                        )
                    )
                }
                transcriptionScheduler.enqueueUpload()
                transcriptionScheduler.enqueueSummarizeWhenReady(id)
            }
        }

        RecordingState.setActive(false, null, 0L)
        recordingId = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundNotification() {
        ensureChannel()
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.recording_notification_title))
            .setContentText(getString(R.string.recording_notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.stop_recording), stop)
            .build()

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            },
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Recording",
                NotificationManager.IMPORTANCE_LOW,
            )
        )
    }

    override fun onDestroy() {
        chunkJob?.cancel()
        amplitudeJob?.cancel()
        stopRecorderQuietly()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.maud.app.STOP_RECORDING"
        private const val CHANNEL_ID = "maud_recording"
        private const val NOTIFICATION_ID = 42
        const val CHUNK_MS = 50_000L

        fun start(context: Context) {
            val intent = Intent(context, RecordingService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RecordingService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
