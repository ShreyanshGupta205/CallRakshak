package com.scamshield.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.service.CallMonitorService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Broadcast receiver to restart protection after device reboot.
 *
 * When the device boots, this receiver checks if protection was enabled
 * and restarts the CallMonitorService if needed.
 *
 * This ensures users remain protected even after restarting their phone.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        Log.i(TAG, "Device boot completed, checking protection state")

        // Use goAsync() for long-running operation
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = userPreferencesRepository.userPreferences.first()

                if (prefs.isProtectionEnabled && prefs.hasCompletedOnboarding) {
                    Log.i(TAG, "Protection was enabled, restarting service")
                    CallMonitorService.start(context)
                } else {
                    Log.i(TAG, "Protection was disabled or onboarding not completed, not starting service")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking protection state", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
