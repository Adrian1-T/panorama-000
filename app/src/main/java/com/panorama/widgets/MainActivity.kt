package com.panorama.widgets

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.AppIconManager
import com.panorama.widgets.data.AppSettings
import com.panorama.widgets.data.DeviceMetricsHelper
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.history.WidgetHistoryLogs
import com.panorama.widgets.data.reminder.DailyReminderWorker
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.SharedWidgetsSyncWorker
import com.panorama.widgets.data.social.SocialUiState
import com.panorama.widgets.data.update.AppUpdateManager
import com.panorama.widgets.data.update.AvailableAppUpdate
import com.panorama.widgets.data.update.UpdateCheckResult
import com.panorama.widgets.data.weather.WeatherLocationService
import com.panorama.widgets.data.weather.WeatherSyncWorker
import com.panorama.widgets.ui.components.AppUpdateDialog
import com.panorama.widgets.ui.screens.AppSettingsScreen
import com.panorama.widgets.ui.screens.MainTabsScreen
import com.panorama.widgets.ui.screens.WelcomeSplashScreen
import com.panorama.widgets.ui.screens.WidgetConfigScreen
import com.panorama.widgets.ui.screens.WidgetHistoryScreen
import com.panorama.widgets.ui.theme.PanoramaTheme
import com.panorama.widgets.widget.SleepWidgetReceiver
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var unlockReceiver: BroadcastReceiver? = null
    private val deepLinkRoute = mutableStateOf<String?>(null)

    private fun extractWidgetRoute(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme != "panorama") return null
        val host = data.host ?: return null
        if (host != "config" && host != "history") return null
        val segments = data.pathSegments
        val typeId = segments.getOrNull(0) ?: return null
        val widgetId = segments.getOrNull(1)?.toIntOrNull() ?: 0
        return "$host/$typeId/$widgetId"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetRoute(intent)?.let { deepLinkRoute.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialWidgetRoute = extractWidgetRoute(intent)
        val repository = WidgetsRepository(applicationContext)
        val firstInstallEpochDay = repository.getFirstInstallEpochDay()
        val initialSettings = repository.getAppSettingsSync()
        val isSystemNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        window.decorView.setBackgroundColor(initialSettings.themeMode.effectiveMode(isSystemNight).background.toArgb())
        AppIconManager.syncIcon(applicationContext, initialSettings)

        if (initialSettings.dailyReminderEnabled && DailyReminderWorker.hasNotificationPermission(applicationContext)) {
            DailyReminderWorker.schedule(applicationContext, initialSettings.reminderHour, forceReplace = false)
        }

        lifecycleScope.launch {
            repository.recordDeviceStatusSnapshot(DeviceMetricsHelper.read(applicationContext))
            repository.syncAutoSleepIfEnabled(0)
            val sleepIds = runCatching {
                AppWidgetManager.getInstance(applicationContext)
                    .getAppWidgetIds(ComponentName(applicationContext, SleepWidgetReceiver::class.java))
            }.getOrNull() ?: IntArray(0)
            sleepIds.forEach { sleepId ->
                repository.syncAutoSleepIfEnabled(sleepId)
            }
            val ds = repository.getSnapshot().daySummary
            if (ds.useLiveWeather && WeatherLocationService.hasLocationPermission(applicationContext)) {
                WeatherSyncWorker.schedulePeriodic(applicationContext)
                if (System.currentTimeMillis() - ds.lastWeatherSyncMs > 30 * 60 * 1000L) {
                    repository.syncWeatherFromLocation(refreshWidgetAfter = true)
                }
            }
        }

        unlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    lifecycleScope.launch { repository.rotateMoodQuote() }
                }
            }
        }
        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))

        setContent {
            val allState by repository.allWidgetsFlow.collectAsStateWithLifecycle(
                initialValue = AllWidgetsState()
            )
            val historyEntries by repository.historyFlow.collectAsStateWithLifecycle(
                initialValue = emptyList()
            )
            val widgetLogs by repository.widgetHistoryLogsFlow.collectAsStateWithLifecycle(
                initialValue = WidgetHistoryLogs()
            )
            val appSettings by repository.appSettingsFlow.collectAsStateWithLifecycle(
                initialValue = initialSettings
            )
            val socialState by remember {
                FirebaseSocialManager.observeSocialState()
            }.collectAsStateWithLifecycle(initialValue = SocialUiState())

            LaunchedEffect(socialState.isSignedIn, socialState.sharedWidgets) {
                if (socialState.isSignedIn) {
                    SharedWidgetsSyncWorker.schedulePeriodic(applicationContext)
                    if (socialState.sharedWidgets.isNotEmpty()) {
                        repository.applySharedDocsFromCloud(socialState.sharedWidgets)
                    }
                }
            }

            PanoramaTheme(appSettings = appSettings) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val pendingRoute by deepLinkRoute
                var startupUpdate by remember { mutableStateOf<AvailableAppUpdate?>(null) }
                var startupUpdateHandled by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    val result = AppUpdateManager.checkForUpdate()
                    if (result is UpdateCheckResult.UpdateAvailable && !startupUpdateHandled) {
                        startupUpdate = result.update
                    }
                }

                LaunchedEffect(pendingRoute) {
                    val target = pendingRoute ?: return@LaunchedEffect
                    navController.navigate(target) {
                        popUpTo("home") { inclusive = false }
                    }
                    deepLinkRoute.value = null
                }

                LaunchedEffect(Unit) {
                    if (initialWidgetRoute != null) {
                        navController.navigate(initialWidgetRoute)
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = if (initialWidgetRoute != null) "home" else "splash"
                ) {
                    composable("splash") {
                        WelcomeSplashScreen(
                            appSettings = appSettings,
                            onEnterApp = {
                                navController.navigate("home") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("home") {
                        MainTabsScreen(
                            repository = repository,
                            allState = allState,
                            socialState = socialState,
                            onOpenConfig = { type, widgetId ->
                                navController.navigate("config/${type.id}/$widgetId")
                            },
                            onOpenHistory = { type, widgetId ->
                                navController.navigate("history/${type.id}/$widgetId")
                            },
                            onOpenSettings = {
                                navController.navigate("settings")
                            }
                        )
                    }
                    composable("settings") {
                        AppSettingsScreen(
                            settings = appSettings,
                            onSaveSettings = { updated -> repository.saveAppSettings(updated) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "config/{typeId}/{widgetId}",
                        arguments = listOf(
                            navArgument("typeId") { type = NavType.StringType },
                            navArgument("widgetId") { type = NavType.IntType }
                        )
                    ) { backStackEntry ->
                        val typeId = backStackEntry.arguments?.getString("typeId")
                        val widgetId = backStackEntry.arguments?.getInt("widgetId") ?: 0
                        val type = WidgetType.entries.find { it.id == typeId } ?: WidgetType.COUNTDOWN
                        val resolvedState = if (widgetId == 0) {
                            remember(type) { AllWidgetsState() }
                        } else {
                            val instanceState by remember(widgetId) {
                                repository.stateFlowForWidget(widgetId)
                            }.collectAsStateWithLifecycle(initialValue = allState)
                            instanceState
                        }

                        WidgetConfigScreen(
                            type = type,
                            widgetId = widgetId,
                            allState = resolvedState,
                            socialState = socialState,
                            repository = repository,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "history/{typeId}/{widgetId}",
                        arguments = listOf(
                            navArgument("typeId") { type = NavType.StringType },
                            navArgument("widgetId") { type = NavType.IntType }
                        )
                    ) { backStackEntry ->
                        val typeId = backStackEntry.arguments?.getString("typeId")
                        val widgetId = backStackEntry.arguments?.getInt("widgetId") ?: 0
                        val type = WidgetType.entries.find { it.id == typeId } ?: WidgetType.COUNTDOWN
                        val resolvedState = if (widgetId <= 0) {
                            allState
                        } else {
                            val instanceState by remember(widgetId) {
                                repository.stateFlowForWidget(widgetId)
                            }.collectAsStateWithLifecycle(initialValue = allState)
                            instanceState
                        }

                        WidgetHistoryScreen(
                            type = type,
                            widgetId = widgetId,
                            allState = resolvedState,
                            historyEntries = historyEntries,
                            firstInstallEpochDay = firstInstallEpochDay,
                            widgetLogs = widgetLogs,
                            socialState = socialState,
                            repository = repository,
                            onBack = { navController.popBackStack() },
                            onOpenConfig = { navController.navigate("config/${type.id}/$widgetId") }
                        )
                    }
                }

                val updatePrompt = startupUpdate
                if (updatePrompt != null && !startupUpdateHandled && currentRoute != null && currentRoute != "splash") {
                    AppUpdateDialog(
                        update = updatePrompt,
                        onDismiss = {
                            startupUpdateHandled = true
                            startupUpdate = null
                        }
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        lifecycleScope.launch {
            WidgetsRepository(applicationContext).rotateMoodQuote()
        }
    }

    override fun onDestroy() {
        unlockReceiver?.let { unregisterReceiver(it) }
        super.onDestroy()
    }
}
