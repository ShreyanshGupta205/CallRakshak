package com.scamshield.app.telecom

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only caller lookup via Android ContactsContract.
 * Reads display name and photo URI only when READ_CONTACTS is granted.
 */
@Singleton
class CallerLookupHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun lookupByNumber(phoneNumber: String): CallerContactInfo = withContext(Dispatchers.IO) {
        if (phoneNumber.isBlank()) return@withContext CallerContactInfo()
        val hasContactsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPermission) {
            return@withContext CallerContactInfo()
        }

        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        val projection = arrayOf(
            ContactsContract.PhoneLookup.DISPLAY_NAME,
            ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI,
            ContactsContract.PhoneLookup.PHOTO_URI
        )

        return@withContext try {
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    val thumbIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                    val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val thumb = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                    val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    CallerContactInfo(
                        displayName = name?.takeIf { it.isNotBlank() },
                        photoUri = thumb?.takeIf { it.isNotBlank() } ?: photo?.takeIf { it.isNotBlank() },
                        isSavedContact = !name.isNullOrBlank()
                    )
                } else {
                    CallerContactInfo()
                }
            } ?: CallerContactInfo()
        } catch (e: Exception) {
            Log.w(TAG, "Contacts lookup skipped: ${e.message}")
            CallerContactInfo()
        }
    }

    companion object {
        private const val TAG = "CallerLookupHelper"
    }
}
