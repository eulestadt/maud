package com.maud.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val durationSeconds: Long = 0,
    val status: String = "recording", // recording | processing | ready | error
    val localAudioDir: String,
    val speakerCount: Int = 0,
    val chunkCount: Int = 0,
    val errorMessage: String? = null,
)

@Entity(
    tableName = "chunks",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recordingId"), Index("uploadStatus")],
)
data class ChunkEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val chunkIndex: Int,
    val filePath: String,
    val startedAtMs: Long,
    val durationMs: Long,
    /** pending | uploading | done | error | skipped (near-silent; not sent to AssemblyAI) */
    val uploadStatus: String = "pending",
    val speechRatio: Float = 1f,
    val errorMessage: String? = null,
)

@Entity(
    tableName = "segments",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recordingId")],
)
data class SegmentEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val chunkIndex: Int,
    val speakerLabel: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Entity(
    tableName = "summaries",
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recordingId", unique = true)],
)
data class SummaryEntity(
    @PrimaryKey val recordingId: String,
    val gist: String,
    val bulletsJson: String,
    val actionItemsJson: String,
    val model: String,
    val generatedAt: Long,
)
