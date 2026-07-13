package com.maud.app.data

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepository @Inject constructor(
    private val dao: MaudDao,
) {
    fun observeRecordings(): Flow<List<RecordingEntity>> = dao.observeRecordings()
    fun observeRecording(id: String) = dao.observeRecording(id)
    fun observeSegments(id: String) = dao.observeSegments(id)
    fun observeSummary(id: String) = dao.observeSummary(id)
    fun search(q: String) = dao.search(q)

    suspend fun getRecording(id: String) = dao.getRecording(id)
    suspend fun upsertRecording(entity: RecordingEntity) = dao.upsertRecording(entity)
    suspend fun updateRecording(entity: RecordingEntity) = dao.updateRecording(entity)
    suspend fun upsertChunk(entity: ChunkEntity) = dao.upsertChunk(entity)
    suspend fun pendingChunks(limit: Int = 5) = dao.pendingChunks(limit)
    suspend fun unfinishedChunkCount(recordingId: String) = dao.unfinishedChunkCount(recordingId)
    suspend fun upsertSegments(segments: List<SegmentEntity>) = dao.upsertSegments(segments)
    suspend fun segmentsFor(recordingId: String) = dao.segmentsFor(recordingId)
    suspend fun upsertSummary(summary: SummaryEntity) = dao.upsertSummary(summary)
    suspend fun renameSpeaker(recordingId: String, old: String, new: String) =
        dao.renameSpeaker(recordingId, old, new)
}
