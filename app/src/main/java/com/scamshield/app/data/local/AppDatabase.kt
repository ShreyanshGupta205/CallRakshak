package com.scamshield.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Room database for Scam Shield.
 * Stores all detection history locally on-device.
 * NO cloud sync - complete privacy.
 */
@Database(
    entities = [DetectionEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun detectionDao(): DetectionDao

    companion object {
        const val DATABASE_NAME = "scamshield_db"
    }
}
