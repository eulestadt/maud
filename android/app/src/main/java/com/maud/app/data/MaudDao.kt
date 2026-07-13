package com.maud.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MaudDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecording(recording: RecordingEntity)

    @Update
    suspend fun updateRecording(recording: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY startedAt DESC")
    fun observeRecordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun observeRecording(id: String): Flow<RecordingEntity?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getRecording(id: String): RecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunk(chunk: ChunkEntity)

    @Query("SELECT * FROM chunks WHERE uploadStatus IN ('pending','error') ORDER BY chunkIndex ASC LIMIT :limit")
    suspend fun pendingChunks(limit: Int = 5): List<ChunkEntity>

    @Query("SELECT * FROM chunks WHERE recordingId = :recordingId ORDER BY chunkIndex ASC")
    suspend fun chunksForRecording(recordingId: String): List<ChunkEntity>

    @Query(
        """
        SELECT COUNT(*) FROM chunks
        WHERE recordingId = :recordingId
          AND uploadStatus NOT IN ('done', 'skipped')
        """
    )
    suspend fun unfinishedChunkCount(recordingId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSegments(segments: List<SegmentEntity>)

    @Query("SELECT * FROM segments WHERE recordingId = :recordingId ORDER BY startMs ASC")
    fun observeSegments(recordingId: String): Flow<List<SegmentEntity>>

    @Query("SELECT * FROM segments WHERE recordingId = :recordingId ORDER BY startMs ASC")
    suspend fun segmentsFor(recordingId: String): List<SegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(summary: SummaryEntity)

    @Query("SELECT * FROM summaries WHERE recordingId = :recordingId")
    fun observeSummary(recordingId: String): Flow<SummaryEntity?>

    @Query(
        """
        SELECT DISTINCT r.* FROM recordings r
        LEFT JOIN segments s ON s.recordingId = r.id
        LEFT JOIN summaries sum ON sum.recordingId = r.id
        WHERE r.title LIKE '%' || :q || '%'
           OR s.text LIKE '%' || :q || '%'
           OR sum.gist LIKE '%' || :q || '%'
        ORDER BY r.startedAt DESC
        """
    )
    fun search(q: String): Flow<List<RecordingEntity>>

    @Query("UPDATE segments SET speakerLabel = :newLabel WHERE recordingId = :recordingId AND speakerLabel = :oldLabel")
    suspend fun renameSpeaker(recordingId: String, oldLabel: String, newLabel: String)
}
