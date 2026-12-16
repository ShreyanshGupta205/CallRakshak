package com.scamshield.app.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class CallHistoryType(val label: String) {
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed"),
    REJECTED("Rejected"),
    BLOCKED("Blocked"),
    VOICEMAIL("Voicemail"),
    OTHER("Call")
}

data class CallHistoryEntry(
    val id: Long,
    val phoneNumber: String,
    val cachedName: String?,
    val presentationLabel: String,
    val type: CallHistoryType,
    val timestampMs: Long,
    val durationSeconds: Long,
    val photoUri: String?
) {
    fun displayTitle(): String {
        return when {
            !cachedName.isNullOrBlank() -> cachedName
            phoneNumber.isNotBlank() -> phoneNumber
            else -> presentationLabel
        }
    }
}

object CallLogMapper {
    fun mapCallType(platformType: Int): CallHistoryType {
        return when (platformType) {
            CallLog.Calls.INCOMING_TYPE -> CallHistoryType.INCOMING
            CallLog.Calls.OUTGOING_TYPE -> CallHistoryType.OUTGOING
            CallLog.Calls.MISSED_TYPE -> CallHistoryType.MISSED
            CallLog.Calls.REJECTED_TYPE -> CallHistoryType.REJECTED
            CallLog.Calls.BLOCKED_TYPE -> CallHistoryType.BLOCKED
            CallLog.Calls.VOICEMAIL_TYPE -> CallHistoryType.VOICEMAIL
            else -> CallHistoryType.OTHER
        }
    }

    fun formatDurationLabel(durationSeconds: Long, type: CallHistoryType): String {
        if (type == CallHistoryType.MISSED) return "Missed"
        if (type == CallHistoryType.REJECTED) return "Rejected"
        if (durationSeconds <= 0L) return "0s"
        val mins = durationSeconds / 60
        val secs = durationSeconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}

/**
 * Local reader for Android's CallLog.Calls content provider.
 * Strictly local; reads only after explicit READ_CALL_LOG permission grant.
 */
@Singleton
class CallHistoryRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasCallLogPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun loadRecentCalls(limit: Int = 100): List<CallHistoryEntry> = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission()) return@withContext emptyList()

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.NUMBER_PRESENTATION,
            CallLog.Calls.CACHED_PHOTO_URI
        )

        val entries = mutableListOf<CallHistoryEntry>()
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val presIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER_PRESENTATION)
                val photoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)

                while (cursor.moveToNext() && entries.size < limit) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val presentation = if (presIdx >= 0) {
                        cursor.getInt(presIdx)
                    } else {
                        TelecomManager.PRESENTATION_ALLOWED
                    }
                    entries += CallHistoryEntry(
                        id = if (idIdx >= 0) cursor.getLong(idIdx) else entries.size.toLong(),
                        phoneNumber = number,
                        cachedName = if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } else null,
                        presentationLabel = TelecomCallMapper.presentationLabel(presentation, number),
                        type = CallLogMapper.mapCallType(if (typeIdx >= 0) cursor.getInt(typeIdx) else 0),
                        timestampMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                        durationSeconds = if (durIdx >= 0) cursor.getLong(durIdx) else 0L,
                        photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read CallLog: ${e.message}")
        }
        entries
    }

    companion object {
        private const val TAG = "CallHistoryRepository"
    }
}
