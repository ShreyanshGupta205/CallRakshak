package com.scamshield.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.service.CallMonitorService
import com.scamshield.app.ui.screens.DashboardScreen
import com.scamshield.app.ui.screens.DetectionDetailScreen
import com.scamshield.app.ui.screens.HistoryScreen
import com.scamshield.app.ui.screens.OnboardingScreen
import com.scamshield.app.ui.screens.PrivacyDashboardScreen
import com.scamshield.app.ui.screens.SettingsScreen
import com.scamshield.app.ui.theme.ScamShieldTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Main activity for Scam Shield.
 * Entry point for the app, sets up navigation and theme.
 *
 * Handles:
 * - Initial permission checks
 * - Onboarding flow for new users
 * - Navigation between screens
 * - Service lifecycle management
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ScamShieldTheme {
                ScamShieldApp(
                    permissionManager = permissionManager,
                    userPreferencesRepository = userPreferencesRepository,
                    onStartProtection = { startProtectionService() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh permission state when returning to app
        permissionManager.refreshPermissionState()
    }

    private fun startProtectionService() {
        if (permissionManager.canAppFunction()) {
            CallMonitorService.start(this)
        }
    }
}

/**
 * Main app composable with navigation and onboarding.
 */
@Composable
fun ScamShieldApp(
    permissionManager: PermissionManager,
    userPreferencesRepository: UserPreferencesRepository,
    onStartProtection: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    // Check if onboarding is needed
    var showOnboarding by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        val prefs = userPreferencesRepository.userPreferences.first()
        showOnboarding = !prefs.hasCompletedOnboarding || !permissionManager.hasAllRequiredPermissions()
    }

    // Wait for onboarding check
    if (showOnboarding == null) return

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (showOnboarding == true) Screen.Onboarding.route else Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    permissionManager = permissionManager,
                    onComplete = {
                        scope.launch {
                            userPreferencesRepository.setOnboardingCompleted(true)
                            onStartProtection()
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route)
                    },
                    onNavigateToHistory = {
                        navController.navigate(Screen.History.route)
                    },
                    onNavigateToPrivacy = {
                        navController.navigate(Screen.Privacy.route)
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }

            composable(Screen.History.route) {
                HistoryScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onDetectionClick = { detectionId ->
                        navController.navigate(Screen.DetectionDetail.createRoute(detectionId))
                    }
                )
            }

            composable(
                route = Screen.DetectionDetail.route,
                arguments = listOf(
                    androidx.navigation.navArgument("id") {
                        type = androidx.navigation.NavType.LongType
                    }
                )
            ) { backStackEntry ->
                val detectionId = backStackEntry.arguments?.getLong("id") ?: 0L
                DetectionDetailScreen(
                    detectionId = detectionId,
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }

            composable(Screen.Privacy.route) {
                PrivacyDashboardScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}

/**
 * Navigation destinations.
 */
sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Dashboard : Screen("dashboard")
    data object Settings : Screen("settings")
    data object History : Screen("history")
    data object Privacy : Screen("privacy")
    data object DetectionDetail : Screen("detection/{id}") {
        fun createRoute(id: Long) = "detection/$id"
    }
}
