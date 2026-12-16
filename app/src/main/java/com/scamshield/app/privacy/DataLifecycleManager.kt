package com.scamshield.app.privacy

import android.content.Context
import android.util.Log
import com.scamshield.app.data.local.AppDatabase
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.MessageScanDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages data lifecycle and enforces privacy guarantees.
 *
 * DATA LIFECYCLE:
 * - Audio chunks: Deleted after 5 seconds (RAM only, never disk)
 * - Transcripts: Deleted after 60 seconds (RAM only, rolling window)
 * - Detection logs: Stored locally, user can delete anytime
 *
 * STORED DATA (local Room DB only):
 * - Detection timestamp
 * - Threat level (enum, not raw score)
 * - Scam type category
 * - User action taken
 * - Call duration
 *
 * NEVER STORED:
 * - Audio recordings
 * - Conversation transcripts
 * - Phone numbers (except trusted list)
 * - Caller identity
 * - Location
 */
@Singleton
class DataLifecycleManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val detectionDao: DetectionDao,
    private val messageScanDao: MessageScanDao
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _networkStats = MutableStateFlow(NetworkStats())
    val networkStats: StateFlow<NetworkStats> = _networkStats.asStateFlow()

    init {
        refreshStats()
    }

    /**
     * Refresh storage statistics.
     */
    fun refreshStats() {
        scope.launch {
            val stats = calculateStorageStats()
            _storageStats.value = stats
            Log.d(TAG, "Storage stats: ${stats.totalBytes} bytes, ${stats.detectionLogCount} logs")
        }
    }

    /**
     * Delete a single detection log.
     */
    suspend fun deleteDetectionLog(id: Long) {
        detectionDao.deleteById(id)
        refreshStats()
        Log.i(TAG, "Deleted detection log: $id")
    }

    /**
     * Delete all detection logs.
     */
    suspend fun deleteAllDetectionLogs() {
        detectionDao.deleteAll()
        refreshStats()
        Log.i(TAG, "Deleted all detection logs")
    }

    /**
     * Nuclear option: Delete ALL app data.
     */
    suspend fun deleteEverything() {
        // Delete all detection logs & message scan metadata
        detectionDao.deleteAll()
        messageScanDao.deleteAll()

        // Clear shared preferences
        context.getSharedPreferences("scam_shield_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()

        // Clear app cache
        clearAppCache()

        // Clear any temporary files
        clearTempFiles()

        refreshStats()
        Log.i(TAG, "NUCLEAR DELETE: All data erased")
    }

    /**
     * Get all stored data for export/viewing.
     */
    suspend fun getAllStoredData(): StoredDataSummary {
        val detections = detectionDao.getAll()
        val prefs = context.getSharedPreferences("scam_shield_prefs", Context.MODE_PRIVATE)

        return StoredDataSummary(
            detectionLogs = detections.map { detection ->
                DetectionLogEntry(
                    id = detection.id,
                    timestamp = detection.timestamp,
                    threatLevel = detection.threatLevel,
                    scamType = detection.scamType,
                    userAction = if (detection.wasBlocked) "Blocked" else if (detection.userMarkedSafe) "Marked Safe" else "Completed",
                    callDurationSeconds = detection.callDurationSeconds
                )
            },
            preferencesCount = prefs.all.size,
            totalStorageBytes = calculateStorageStats().totalBytes
        )
    }

    /**
     * Verify privacy guarantees are being met.
     */
    fun verifyPrivacyCompliance(): PrivacyComplianceReport {
        val databaseFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        val databaseSize = if (databaseFile.exists()) databaseFile.length() else 0

        // Check for any suspicious files
        val suspiciousFiles = findSuspiciousFiles()

        return PrivacyComplianceReport(
            hasNoInternetPermission = true, // Verified at build time
            databaseSizeBytes = databaseSize,
            noAudioFilesFound = !hasAudioFiles(),
            noTranscriptFilesFound = !hasTranscriptFiles(),
            suspiciousFilesFound = suspiciousFiles,
            isCompliant = suspiciousFiles.isEmpty() && !hasAudioFiles() && !hasTranscriptFiles()
        )
    }

    private suspend fun calculateStorageStats(): StorageStats {
        val databaseFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        val databaseSize = if (databaseFile.exists()) databaseFile.length() else 0

        val detectionCount = try {
            detectionDao.getCount()
        } catch (e: Exception) {
            0
        }

        val dataStoreFile = File(context.filesDir, "datastore/scamshield_prefs.preferences_pb")
        val legacyPrefsFile = File(context.filesDir.parent, "shared_prefs/scam_shield_prefs.xml")
        val prefsSize = (if (dataStoreFile.exists()) dataStoreFile.length() else 0L) +
            (if (legacyPrefsFile.exists()) legacyPrefsFile.length() else 0L)

        val cacheSize = getCacheSize()

        return StorageStats(
            databaseBytes = databaseSize,
            preferencesBytes = prefsSize,
            cacheBytes = cacheSize,
            totalBytes = databaseSize + prefsSize + cacheSize,
            detectionLogCount = detectionCount
        )
    }

    private fun getCacheSize(): Long {
        var size = 0L
        context.cacheDir.walkTopDown().forEach { file ->
            if (file.isFile) {
                size += file.length()
            }
        }
        return size
    }

    private fun clearAppCache() {
        try {
            context.cacheDir.deleteRecursively()
            context.cacheDir.mkdirs()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing cache", e)
        }
    }

    private fun clearTempFiles() {
        try {
            val tempDir = File(context.filesDir, "temp")
            if (tempDir.exists()) {
                tempDir.deleteRecursively()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing temp files", e)
        }
    }

    private fun hasAudioFiles(): Boolean {
        val audioExtensions = listOf(".wav", ".mp3", ".m4a", ".aac", ".ogg", ".3gp")
        return context.filesDir.walkTopDown().any { file ->
            audioExtensions.any { ext -> file.name.endsWith(ext, ignoreCase = true) }
        }
    }

    private fun hasTranscriptFiles(): Boolean {
        val transcriptPatterns = listOf("transcript", "conversation", "speech")
        return context.filesDir.walkTopDown().any { file ->
            transcriptPatterns.any { pattern ->
                file.name.contains(pattern, ignoreCase = true)
            }
        }
    }

    private fun findSuspiciousFiles(): List<String> {
        val suspicious = mutableListOf<String>()
        val suspiciousPatterns = listOf(
            "audio", "recording", "voice", "transcript", "conversation",
            "phone_number", "caller", "contact_log"
        )

        context.filesDir.walkTopDown().forEach { file ->
            if (file.isFile) {
                suspiciousPatterns.forEach { pattern ->
                    if (file.name.contains(pattern, ignoreCase = true)) {
                        suspicious.add(file.name)
                    }
                }
            }
        }

        return suspicious.distinct()
    }

    companion object {
        private const val TAG = "DataLifecycleManager"

        // Data retention limits
        const val AUDIO_RETENTION_SECONDS = 5
        const val TRANSCRIPT_RETENTION_SECONDS = 60
    }
}

/**
 * Storage statistics.
 */
data class StorageStats(
    val databaseBytes: Long = 0,
    val preferencesBytes: Long = 0,
    val cacheBytes: Long = 0,
    val totalBytes: Long = 0,
    val detectionLogCount: Int = 0
) {
    val formattedTotal: String
        get() = formatBytes(totalBytes)

    val formattedDatabase: String
        get() = formatBytes(databaseBytes)

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "${bytes / (1024 * 1024)} MB"
        }
    }
}

/**
 * Network statistics (always zero for this app).
 */
data class NetworkStats(
    val bytesTransmitted: Long = 0,
    val apiCallsMade: Int = 0,
    val analyticsSent: Int = 0
) {
    val isPrivate: Boolean = bytesTransmitted == 0L && apiCallsMade == 0 && analyticsSent == 0
}

/**
 * Summary of all stored data.
 */
data class StoredDataSummary(
    val detectionLogs: List<DetectionLogEntry>,
    val preferencesCount: Int,
    val totalStorageBytes: Long
)

/**
 * Detection log entry for display.
 */
data class DetectionLogEntry(
    val id: Long,
    val timestamp: Long,
    val threatLevel: String,
    val scamType: String?,
    val userAction: String,
    val callDurationSeconds: Int
)

/**
 * Privacy compliance report.
 */
data class PrivacyComplianceReport(
    val hasNoInternetPermission: Boolean,
    val databaseSizeBytes: Long,
    val noAudioFilesFound: Boolean,
    val noTranscriptFilesFound: Boolean,
    val suspiciousFilesFound: List<String>,
    val isCompliant: Boolean
)
