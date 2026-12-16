package com.scamshield.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageScanDao {

    @Query("SELECT * FROM message_scans ORDER BY timestamp DESC")
    fun getAllScans(): Flow<List<MessageScanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(scan: MessageScanEntity): Long

    @Query("DELETE FROM message_scans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM message_scans")
    suspend fun deleteAll()
}
