package com.maud.app.transcription

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.maud.app.data.RecordingRepository
import com.maud.app.data.SegmentEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File

@HiltWorker
class ChunkUploadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: RecordingRepository,
    private val api: MaudApi,
    private val scheduler: TranscriptionScheduler,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val pending = repository.pendingChunks(limit = 3)
        if (pending.isEmpty()) return Result.success()

        var hadFailure = false
        for (chunk in pending) {
            val updated = chunk.copy(uploadStatus = "uploading")
            repository.upsertChunk(updated)
            try {
                val file = File(chunk.filePath)
                if (!file.exists()) {
                    repository.upsertChunk(chunk.copy(uploadStatus = "error", errorMessage = "Missing file"))
                    hadFailure = true
                    continue
                }
                val response = api.transcribe(file)
                val offsetMs = chunk.chunkIndex * 50_000L
                val segments = response.utterances.map { u ->
                    SegmentEntity(
                        id = "${chunk.id}-${u.id}",
                        recordingId = chunk.recordingId,
                        chunkIndex = chunk.chunkIndex,
                        speakerLabel = u.speaker,
                        text = u.text,
                        startMs = offsetMs + u.startMs,
                        endMs = offsetMs + u.endMs,
                    )
                }
                if (segments.isNotEmpty()) {
                    repository.upsertSegments(segments)
                } else if (response.text.isNotBlank()) {
                    repository.upsertSegments(
                        listOf(
                            SegmentEntity(
                                id = "${chunk.id}-full",
                                recordingId = chunk.recordingId,
                                chunkIndex = chunk.chunkIndex,
                                speakerLabel = "Speaker 1",
                                text = response.text,
                                startMs = offsetMs,
                                endMs = offsetMs + chunk.durationMs,
                            )
                        )
                    )
                }
                repository.upsertChunk(chunk.copy(uploadStatus = "done", errorMessage = null))

                val recording = repository.getRecording(chunk.recordingId)
                if (recording != null) {
                    repository.updateRecording(
                        recording.copy(speakerCount = maxOf(recording.speakerCount, response.speakerCount))
                    )
                }
            } catch (t: Throwable) {
                repository.upsertChunk(
                    chunk.copy(uploadStatus = "error", errorMessage = t.message)
                )
                hadFailure = true
            }
        }

        // Keep draining the queue.
        if (repository.pendingChunks(limit = 1).isNotEmpty()) {
            scheduler.enqueueUpload()
        }

        return if (hadFailure) Result.retry() else Result.success()
    }
}
