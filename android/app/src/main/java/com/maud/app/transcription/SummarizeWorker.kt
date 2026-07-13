package com.maud.app.transcription

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.maud.app.data.RecordingRepository
import com.maud.app.data.SummaryEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

@HiltWorker
class SummarizeWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: RecordingRepository,
    private val api: MaudApi,
    private val moshi: Moshi,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID) ?: return Result.failure()

        // Wait until uploads finish (or give up after retries).
        repeat(40) {
            val unfinished = repository.unfinishedChunkCount(recordingId)
            if (unfinished == 0) return@repeat
            delay(3_000)
        }
        if (repository.unfinishedChunkCount(recordingId) > 0) {
            return Result.retry()
        }

        val segments = repository.segmentsFor(recordingId)
        val transcript = segments.joinToString("\n") { "${it.speakerLabel}: ${it.text}" }
        if (transcript.isBlank()) {
            val recording = repository.getRecording(recordingId)
            if (recording != null) {
                repository.updateRecording(
                    recording.copy(status = "ready", title = "Empty recording")
                )
            }
            return Result.success()
        }

        return try {
            val summary = api.summarize(transcript)
            val bulletsType = Types.newParameterizedType(List::class.java, String::class.java)
            val actionsType = Types.newParameterizedType(List::class.java, ActionItemDto::class.java)
            repository.upsertSummary(
                SummaryEntity(
                    recordingId = recordingId,
                    gist = summary.gist,
                    bulletsJson = moshi.adapter<List<String>>(bulletsType).toJson(summary.bullets),
                    actionItemsJson = moshi.adapter<List<ActionItemDto>>(actionsType).toJson(summary.actionItems),
                    model = summary.model,
                    generatedAt = System.currentTimeMillis(),
                )
            )
            val recording = repository.getRecording(recordingId)
            if (recording != null) {
                repository.updateRecording(
                    recording.copy(
                        status = "ready",
                        title = summary.title.ifBlank { recording.title },
                    )
                )
            }
            Result.success()
        } catch (t: Throwable) {
            val recording = repository.getRecording(recordingId)
            if (recording != null) {
                repository.updateRecording(
                    recording.copy(status = "error", errorMessage = t.message)
                )
            }
            Result.retry()
        }
    }

    companion object {
        const val KEY_RECORDING_ID = "recordingId"
    }
}
