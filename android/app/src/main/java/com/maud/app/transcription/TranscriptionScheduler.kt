package com.maud.app.transcription

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TranscriptionScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val wm get() = WorkManager.getInstance(context)

    fun enqueueUpload() {
        val req = OneTimeWorkRequestBuilder<ChunkUploadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork("maud-upload", ExistingWorkPolicy.KEEP, req)
    }

    fun enqueueSummarizeWhenReady(recordingId: String) {
        val req = OneTimeWorkRequestBuilder<SummarizeWorker>()
            .setInputData(workDataOf(SummarizeWorker.KEY_RECORDING_ID to recordingId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork(
            "maud-summarize-$recordingId",
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }
}
