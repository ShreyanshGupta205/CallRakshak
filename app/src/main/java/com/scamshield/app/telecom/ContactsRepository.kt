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
 * Local contact entry read strictly from Android ContactsContract. Never uploaded.
 */
data class DeviceContact(
    val id: String,
    val displayName: String,
    val primaryNumber: String,
    val allNumbers: List<String> = listOf(primaryNumber),
    val photoUri: String? = null
)

/**
 * Reads contacts locally via ContactsContract or via a single-contact ACTION_PICK URI
 * without storing or uploading the user's address book.
 */
@Singleton
class ContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadContacts(): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )

        val grouped = linkedMapOf<String, DeviceContact>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (rawNumber.isBlank()) continue
                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else rawNumber
                    val displayName = if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: rawNumber
                    } else {
                        rawNumber
                    }
                    val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null

                    val existing = grouped[contactId]
                    if (existing == null) {
                        grouped[contactId] = DeviceContact(
                            id = contactId,
                            displayName = displayName,
                            primaryNumber = rawNumber,
                            allNumbers = listOf(rawNumber),
                            photoUri = photo
                        )
                    } else if (existing.allNumbers.none { normalizeKey(it) == normalizeKey(rawNumber) }) {
                        grouped[contactId] = existing.copy(
                            allNumbers = existing.allNumbers + rawNumber
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to load contacts: ${e.message}")
        }
        grouped.values.toList()
    }

    /**
     * Resolves a single user-selected contact URI returned from ACTION_PICK
     * (ContactsContract.CommonDataKinds.Phone.CONTENT_URI). Works even when
     * full READ_CONTACTS access was declined because Android grants one-time URI access.
     */
    suspend fun resolvePickedPhoneUri(uri: Uri): DeviceContact? = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@withContext null
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                if (number.isBlank()) return@withContext null
                val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else number
                val name = if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: number
                } else {
                    number
                }
                val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                DeviceContact(
                    id = id,
                    displayName = name,
                    primaryNumber = number,
                    allNumbers = listOf(number),
                    photoUri = photo
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve picked contact URI: ${e.message}")
            null
        }
    }

    private fun normalizeKey(number: String): String {
        return DialIntentParser.sanitizeDialString(number)
    }

    companion object {
        private const val TAG = "ContactsRepository"
    }
}
