package com.bioengine.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bioengine.app.ui.BioEngineViewModel
import com.bioengine.app.ui.theme.BioEngineTheme
import com.bioengine.app.ui.theme.BioPalette

object Routes {
    const val DASHBOARD = "dashboard"
    const val LOGGING = "logging"
    const val DEEP_WORK = "deep_work"
    const val TRENDS = "trends"
    const val SETTINGS = "settings"
    const val SCREENING = "screening"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as BioEngineApplication
        setContent {
            val vm: BioEngineViewModel = viewModel(
                factory = BioEngineViewModel.factory(app.container)
            )
            BioEngineRootApp(viewModel = vm)
        }
    }
}

@Composable
fun BioEngineRootApp(
    viewModel: BioEngineViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            viewModel.clearStatusMessage()
        }
    }

    val navItems = listOf(
        Triple(Routes.DASHBOARD, "Tổng quan", Icons.Outlined.Home),
        Triple(Routes.LOGGING, "Nhật ký", Icons.AutoMirrored.Outlined.MenuBook),
        Triple(Routes.DEEP_WORK, "Tập trung", Icons.Outlined.Timer),
        Triple(Routes.TRENDS, "Xu hướng", Icons.AutoMirrored.Outlined.ShowChart),
        Triple(Routes.SETTINGS, "Cài đặt", Icons.Outlined.Settings)
    )

    BioEngineTheme(themeMode = state.settings.themeMode) {
        Scaffold(
            containerColor = BioPalette.Canvas,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (currentRoute != Routes.SCREENING) {
                    Column {
                        HorizontalDivider(color = BioPalette.Hairline, thickness = 1.dp)
                        NavigationBar(
                            containerColor = BioPalette.Card,
                            tonalElevation = 0.dp
                        ) {
                            navItems.forEach { (route, label, icon) ->
                                NavigationBarItem(
                                    selected = currentRoute == route,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = BioPalette.InkPrimary,
                                        selectedTextColor = BioPalette.InkPrimary,
                                        indicatorColor = BioPalette.TealNavPill,
                                        unselectedIconColor = BioPalette.InkSecondary,
                                        unselectedTextColor = BioPalette.InkSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_$route")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
                    composable(Routes.DASHBOARD) {
                        com.bioengine.app.ui.screens.DashboardScreen(
                            state = state,
                            onNavigateCheckIn = { navController.navigate(Routes.LOGGING) },
                            onNavigateDeepWork = { navController.navigate(Routes.DEEP_WORK) },
                            onNavigateScreening = { navController.navigate(Routes.SCREENING) },
                            onDashboardViewed = { viewModel.recordDashboardScoreView() }
                        )
                    }
                    composable(Routes.LOGGING) {
                        com.bioengine.app.ui.screens.LoggingHostScreen(
                            state = state,
                            onSelectCheckInDate = viewModel::selectCheckInDate,
                            onSubmitCheckIn = { bed, wake, sol, kss, free, contWake, dateIso ->
                                viewModel.submitMorningCheckIn(bed, wake, sol, kss, free, contWake, dateIso)
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.DASHBOARD) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onLogExercise = viewModel::logExercise,
                            onDeleteExercise = viewModel::deleteExercise,
                            onLogCaffeine = viewModel::logCaffeine,
                            onDeleteCaffeine = viewModel::deleteCaffeine,
                            onReadLightSensorAsync = viewModel::readAmbientLightSnapshotAsync,
                            onRecordEveningHygiene = viewModel::recordEveningHygiene
                        )
                    }
                    composable(Routes.DEEP_WORK) {
                        com.bioengine.app.ui.screens.DeepWorkScreen(
                            state = state,
                            onStartTimer = viewModel::startDeepWorkTimer,
                            onTickTimer = viewModel::tickDeepWorkTimer,
                            onRecordDistraction = viewModel::recordTimerDistraction,
                            onFinishTimer = viewModel::finishActiveDeepWorkTimer,
                            onCancelTimer = viewModel::cancelActiveDeepWorkTimer,
                            onSaveManualSession = viewModel::saveManualDeepWorkSession
                        )
                    }
                    composable(Routes.TRENDS) {
                        com.bioengine.app.ui.screens.TrendsScreen(state = state)
                    }
                    composable(Routes.SETTINGS) {
                        com.bioengine.app.ui.screens.SettingsScreen(
                            state = state,
                            onUpdateSettings = viewModel::updateSettings,
                            onUpdateThemeMode = viewModel::updateThemeMode,
                            onRunWeeklyRecalibration = viewModel::runWeeklyRecalibration,
                            onEvaluateJitai = viewModel::evaluateJitaiCheck,
                            onExportBackup = viewModel::exportBackupJson,
                            onImportBackup = viewModel::importBackupJson,
                            onResetAllData = viewModel::resetAllData,
                            onOpenScreening = { navController.navigate(Routes.SCREENING) },
                            onRefreshPermissions = { viewModel.refreshAll() }
                        )
                    }
                    composable(Routes.SCREENING) {
                        com.bioengine.app.ui.screens.ScreeningScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
