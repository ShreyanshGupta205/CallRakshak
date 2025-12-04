package com.scamshield.app.service

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.scamshield.app.detection.ThreatAssessment
import com.scamshield.app.model.ThreatLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the scam alert overlay window using SYSTEM_ALERT_WINDOW.
 *
 * Features:
 * - Full-screen overlay for CRITICAL alerts (0.8+)
 * - Banner overlay for HIGH alerts (0.6-0.8)
 * - Proper lifecycle management for Compose
 * - Shows over lock screen and during calls
 *
 * Accessibility:
 * - 60dp minimum touch targets
 * - High contrast colors
 * - No time pressure on interactions
 */
@Singleton
class OverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertSoundManager: AlertSoundManager
) {
    private val windowManager: WindowManager by lazy {
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    private var criticalOverlayView: ComposeView? = null
    private var bannerOverlayView: ComposeView? = null

    private val _isShowingCritical = mutableStateOf(false)
    private val _isShowingBanner = mutableStateOf(false)
    private val _currentAssessment = mutableStateOf<ThreatAssessment?>(null)

    val isShowingCritical: Boolean get() = _isShowingCritical.value
    val isShowingBanner: Boolean get() = _isShowingBanner.value
    val currentAssessment: ThreatAssessment? get() = _currentAssessment.value

    // Callbacks
    var onEndCallRequested: (() -> Unit)? = null
    var onDismissed: (() -> Unit)? = null
    var onReportRequested: ((ThreatAssessment) -> Unit)? = null

    /**
     * Check if overlay permission is granted.
     */
    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Open settings to request overlay permission.
     */
    fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Show alert based on threat level.
     */
    fun showAlert(assessment: ThreatAssessment) {
        if (!hasOverlayPermission()) {
            Log.w(TAG, "Overlay permission not granted, falling back to notification")
            // Fallback handled by caller
            return
        }

        _currentAssessment.value = assessment

        when (assessment.level) {
            ThreatLevel.CRITICAL -> showCriticalAlert(assessment)
            ThreatLevel.HIGH -> showBannerAlert(assessment)
            else -> {
                // MEDIUM and below don't use overlay
                Log.d(TAG, "Threat level ${assessment.level} uses notification, not overlay")
            }
        }
    }

    /**
     * Show full-screen critical alert.
     */
    private fun showCriticalAlert(assessment: ThreatAssessment) {
        if (_isShowingCritical.value) {
            // Update existing overlay
            updateCriticalOverlay(assessment)
            return
        }

        try {
            // Hide any banner first
            hideBannerAlert()

            val layoutParams = createLayoutParams(fullScreen = true)
            val view = createCriticalOverlayView(assessment)

            windowManager.addView(view, layoutParams)
            criticalOverlayView = view
            _isShowingCritical.value = true

            // Trigger alerts
            alertSoundManager.playCriticalAlert()

            Log.i(TAG, "Critical alert shown for ${assessment.scamType}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show critical alert", e)
        }
    }

    /**
     * Show banner alert for HIGH threats.
     */
    private fun showBannerAlert(assessment: ThreatAssessment) {
        if (_isShowingCritical.value) {
            // Critical takes precedence
            return
        }

        if (_isShowingBanner.value) {
            // Update existing banner
            updateBannerOverlay(assessment)
            return
        }

        try {
            val layoutParams = createLayoutParams(fullScreen = false)
            val view = createBannerOverlayView(assessment)

            windowManager.addView(view, layoutParams)
            bannerOverlayView = view
            _isShowingBanner.value = true

            // Trigger alerts
            alertSoundManager.playHighAlert()

            Log.i(TAG, "Banner alert shown for ${assessment.scamType}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show banner alert", e)
        }
    }

    /**
     * Hide all alerts.
     */
    fun hideAlert() {
        hideCriticalAlert()
        hideBannerAlert()
        _currentAssessment.value = null
        alertSoundManager.stopAlerts()
    }

    private fun hideCriticalAlert() {
        criticalOverlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                Log.e(TAG, "Error removing critical overlay", e)
            }
        }
        criticalOverlayView = null
        _isShowingCritical.value = false
    }

    private fun hideBannerAlert() {
        bannerOverlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                Log.e(TAG, "Error removing banner overlay", e)
            }
        }
        bannerOverlayView = null
        _isShowingBanner.value = false
    }

    /**
     * Check if any overlay is showing.
     */
    fun isShowing(): Boolean = _isShowingCritical.value || _isShowingBanner.value

    /**
     * Handle end call request from overlay.
     */
    fun handleEndCall() {
        onEndCallRequested?.invoke()
        hideAlert()
    }

    /**
     * Handle dismiss request from overlay.
     */
    fun handleDismiss() {
        onDismissed?.invoke()
        hideAlert()
    }

    /**
     * Handle report request from overlay.
     */
    fun handleReport() {
        _currentAssessment.value?.let { assessment ->
            onReportRequested?.invoke(assessment)
        }
    }

    private fun updateCriticalOverlay(assessment: ThreatAssessment) {
        // Compose will recompose automatically with state updates
        _currentAssessment.value = assessment
    }

    private fun updateBannerOverlay(assessment: ThreatAssessment) {
        _currentAssessment.value = assessment
    }

    private fun createLayoutParams(fullScreen: Boolean): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val height = if (fullScreen) {
            WindowManager.LayoutParams.MATCH_PARENT
        } else {
            // Banner takes top 40% of screen
            (context.resources.displayMetrics.heightPixels * 0.4).toInt()
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
    }

    private fun createCriticalOverlayView(assessment: ThreatAssessment): ComposeView {
        return ComposeView(context).apply {
            setViewTreeLifecycleOwner(overlayLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(overlayLifecycleOwner)

            setContent {
                CriticalAlertOverlay(
                    assessment = assessment,
                    onEndCall = { handleEndCall() },
                    onDismiss = { handleDismiss() },
                    onReport = { handleReport() }
                )
            }
        }
    }

    private fun createBannerOverlayView(assessment: ThreatAssessment): ComposeView {
        return ComposeView(context).apply {
            setViewTreeLifecycleOwner(overlayLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(overlayLifecycleOwner)

            setContent {
                HighAlertBanner(
                    assessment = assessment,
                    onDismiss = { handleDismiss() },
                    onShowDetails = { /* Expand to full screen */ showCriticalAlert(assessment) }
                )
            }
        }
    }

    /**
     * Lifecycle owner for overlay ComposeViews.
     * Uses lazy initialization to avoid lifecycle issues during construction.
     */
    private val overlayLifecycleOwner: OverlayLifecycleOwner by lazy {
        OverlayLifecycleOwner()
    }

    /**
     * Custom LifecycleOwner for overlay views.
     * Properly initializes lifecycle before SavedStateRegistryController.
     */
    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry: LifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController: SavedStateRegistryController

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateRegistryController.savedStateRegistry

        init {
            // Set lifecycle state FIRST before creating SavedStateRegistryController
            lifecycleRegistry.currentState = Lifecycle.State.INITIALIZED

            // Now create the controller - lifecycle is available
            savedStateRegistryController = SavedStateRegistryController.create(this)

            // Perform attach and restore
            savedStateRegistryController.performAttach()
            savedStateRegistryController.performRestore(null)

            // Move to RESUMED state
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }

        fun handleDestroy() {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }
    }

    companion object {
        private const val TAG = "OverlayManager"
    }
}
