package com.scamshield.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for detection history.
 * Provides all database operations for detection records.
 */
@Dao
interface DetectionDao {

    /**
     * Get all detections ordered by most recent first.
     */
    @Query("SELECT * FROM detections ORDER BY timestamp DESC")
    fun getAllDetections(): Flow<List<DetectionEntity>>

    /**
     * Get detections with threat level at or above specified level.
     */
    @Query("SELECT * FROM detections WHERE threatLevel IN (:levels) ORDER BY timestamp DESC")
    fun getDetectionsByThreatLevel(levels: List<String>): Flow<List<DetectionEntity>>

    /**
     * Get detections from the last N days.
     */
    @Query("SELECT * FROM detections WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun getDetectionsSince(since: Long): Flow<List<DetectionEntity>>

    /**
     * Get a single detection by ID.
     */
    @Query("SELECT * FROM detections WHERE id = :id")
    suspend fun getDetectionById(id: Long): DetectionEntity?

    /**
     * Get count of detections by threat level.
     */
    @Query("SELECT COUNT(*) FROM detections WHERE threatLevel = :level")
    suspend fun countByThreatLevel(level: String): Int

    /**
     * Get total detection count.
     */
    @Query("SELECT COUNT(*) FROM detections")
    suspend fun getTotalCount(): Int

    /**
     * Get count (alias for DataLifecycleManager).
     */
    @Query("SELECT COUNT(*) FROM detections")
    suspend fun getCount(): Int

    /**
     * Get all detections (non-flow, for export).
     */
    @Query("SELECT * FROM detections ORDER BY timestamp DESC")
    suspend fun getAll(): List<DetectionEntity>

    /**
     * Delete detection by ID.
     */
    @Query("DELETE FROM detections WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * Get count of blocked scam calls.
     */
    @Query("SELECT COUNT(*) FROM detections WHERE wasBlocked = 1")
    suspend fun getBlockedCount(): Int

    /**
     * Insert a new detection record.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(detection: DetectionEntity): Long

    /**
     * Update an existing detection.
     */
    @Update
    suspend fun update(detection: DetectionEntity)

    /**
     * Mark a detection as safe (user override).
     */
    @Query("UPDATE detections SET userMarkedSafe = 1 WHERE id = :id")
    suspend fun markAsSafe(id: Long)

    /**
     * Delete a detection record.
     */
    @Delete
    suspend fun delete(detection: DetectionEntity)

    /**
     * Delete all detection history.
     */
    @Query("DELETE FROM detections")
    suspend fun deleteAll()

    /**
     * Delete detections older than specified timestamp.
     */
    @Query("DELETE FROM detections WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)

    /**
     * Search detections by phone number.
     */
    @Query("SELECT * FROM detections WHERE phoneNumber LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchByPhoneNumber(query: String): Flow<List<DetectionEntity>>
}
