package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.PlayTogetherViewModel
import com.example.ui.screens.BluetoothSetupScreen
import com.example.ui.screens.CompatibilityScreen
import com.example.ui.screens.CustomizerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosticsHelpScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VirtualControllerScreen
import com.example.ui.screens.WifiHubScreen
import com.example.ui.theme.PlayTogetherTheme

object PlayTogetherRoutes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val BLUETOOTH = "bluetooth"
    const val WIFI_HUB = "wifi_hub"
    const val CONTROLLER = "controller"
    const val CUSTOMIZER = "customizer"
    const val COMPATIBILITY = "compatibility"
    const val DIAGNOSTICS = "diagnostics"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlayTogetherApp()
        }
    }
}

@Composable
fun PlayTogetherApp(viewModel: PlayTogetherViewModel = viewModel()) {
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    PlayTogetherTheme(themeMode = prefs.themeMode) {
        if (!prefsLoaded) {
            return@PlayTogetherTheme
        }
        val startDestination = androidx.compose.runtime.remember {
            if (prefs.onboardingCompleted) {
                PlayTogetherRoutes.DASHBOARD
            } else {
                PlayTogetherRoutes.ONBOARDING
            }
        }

        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable(PlayTogetherRoutes.ONBOARDING) {
                OnboardingScreen(
                    viewModel = viewModel,
                    onFinishToDashboard = {
                        navController.navigate(PlayTogetherRoutes.DASHBOARD) {
                            popUpTo(PlayTogetherRoutes.ONBOARDING) { inclusive = true }
                        }
                    },
                    onFinishToBluetoothSetup = {
                        navController.navigate(PlayTogetherRoutes.DASHBOARD) {
                            popUpTo(PlayTogetherRoutes.ONBOARDING) { inclusive = true }
                        }
                        navController.navigate(PlayTogetherRoutes.BLUETOOTH)
                    }
                )
            }

            composable(PlayTogetherRoutes.DASHBOARD) {
                DashboardScreen(
                    viewModel = viewModel,
                    onOpenBluetooth = { navController.navigate(PlayTogetherRoutes.BLUETOOTH) },
                    onOpenWifiHub = { navController.navigate(PlayTogetherRoutes.WIFI_HUB) },
                    onOpenController = { navController.navigate(PlayTogetherRoutes.CONTROLLER) },
                    onOpenCustomizer = { navController.navigate(PlayTogetherRoutes.CUSTOMIZER) },
                    onOpenCompatibility = { navController.navigate(PlayTogetherRoutes.COMPATIBILITY) },
                    onOpenDiagnosticsHelp = { navController.navigate(PlayTogetherRoutes.DIAGNOSTICS) },
                    onOpenSettings = { navController.navigate(PlayTogetherRoutes.SETTINGS) }
                )
            }

            composable(PlayTogetherRoutes.BLUETOOTH) {
                BluetoothSetupScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenController = { navController.navigate(PlayTogetherRoutes.CONTROLLER) },
                    onOpenWifiHub = { navController.navigate(PlayTogetherRoutes.WIFI_HUB) }
                )
            }

            composable(PlayTogetherRoutes.WIFI_HUB) {
                WifiHubScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenController = { navController.navigate(PlayTogetherRoutes.CONTROLLER) },
                    onOpenBluetooth = { navController.navigate(PlayTogetherRoutes.BLUETOOTH) }
                )
            }

            composable(PlayTogetherRoutes.CONTROLLER) {
                VirtualControllerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenCustomizer = { navController.navigate(PlayTogetherRoutes.CUSTOMIZER) }
                )
            }

            composable(PlayTogetherRoutes.CUSTOMIZER) {
                CustomizerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(PlayTogetherRoutes.COMPATIBILITY) {
                CompatibilityScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onRunHidProbe = { navController.navigate(PlayTogetherRoutes.BLUETOOTH) }
                )
            }

            composable(PlayTogetherRoutes.DIAGNOSTICS) {
                DiagnosticsHelpScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenBluetooth = { navController.navigate(PlayTogetherRoutes.BLUETOOTH) },
                    onOpenWifiHub = { navController.navigate(PlayTogetherRoutes.WIFI_HUB) }
                )
            }

            composable(PlayTogetherRoutes.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenCustomizer = { navController.navigate(PlayTogetherRoutes.CUSTOMIZER) },
                    onOpenDiagnostics = { navController.navigate(PlayTogetherRoutes.DIAGNOSTICS) },
                    onRelaunchOnboarding = {
                        navController.navigate(PlayTogetherRoutes.ONBOARDING)
                    }
                )
            }
        }
    }
}
