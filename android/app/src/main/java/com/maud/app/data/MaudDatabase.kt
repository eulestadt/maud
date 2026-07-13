package com.maud.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        RecordingEntity::class,
        ChunkEntity::class,
        SegmentEntity::class,
        SummaryEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MaudDatabase : RoomDatabase() {
    abstract fun dao(): MaudDao
}
