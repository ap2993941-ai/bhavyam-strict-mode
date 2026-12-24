package com.disciplinedminds

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.disciplinedminds.alarm.AlarmRingingService
import com.disciplinedminds.timer.service.TimerService
import com.disciplinedminds.ui.alarm.AlarmScreen
import com.disciplinedminds.ui.alarm.AlarmViewModel
import com.disciplinedminds.ui.applock.AppLockScreen
import com.disciplinedminds.ui.applock.AppLockViewModel
import com.disciplinedminds.ui.home.HomeScreen
import com.disciplinedminds.ui.home.HomeViewModel
import com.disciplinedminds.ui.permission.PermissionScreen
import com.disciplinedminds.ui.permission.PermissionViewModel
import com.disciplinedminds.ui.stats.StatsScreen
import com.disciplinedminds.ui.stats.StatsViewModel
import com.disciplinedminds.ui.theme.DisciplinedMindsTheme
import com.disciplinedminds.ui.theme.SkyBackground
import com.disciplinedminds.ui.theme.SkyBorder
import com.disciplinedminds.ui.theme.SkyChipBg
import com.disciplinedminds.ui.theme.SkyPrimaryDeep
import com.disciplinedminds.ui.theme.SkyTextSecondary

class MainActivity : ComponentActivity() {

    private val permissionViewModel: PermissionViewModel by viewModels {
        PermissionViewModel.provideFactory(application)
    }
    private val homeViewModel: HomeViewModel by viewModels {
        HomeViewModel.provideFactory(application)
    }
    private val appLockViewModel: AppLockViewModel by viewModels {
        AppLockViewModel.provideFactory(application)
    }
    private val alarmViewModel: AlarmViewModel by viewModels {
        AlarmViewModel.provideFactory(application)
    }
    private val statsViewModel: StatsViewModel by viewModels {
        StatsViewModel.provideFactory(application)
    }

    private val timerUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            homeViewModel.handleTimerBroadcast()
            statsViewModel.refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleStartFocusIntent(intent)

        setContent {
            DisciplinedMindsTheme {
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = true
                        isAppearanceLightNavigationBars = true
                    }
                }

                val permissionState by permissionViewModel.permissionState.collectAsStateWithLifecycle()
                val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                val selectedHours by homeViewModel.selectedHours.collectAsStateWithLifecycle()
                val selectedMinutes by homeViewModel.selectedMinutes.collectAsStateWithLifecycle()
                val appLockState by appLockViewModel.uiState.collectAsStateWithLifecycle()
                val alarms by alarmViewModel.alarms.collectAsStateWithLifecycle()
                val breakAlarmSettings by alarmViewModel.breakAlarmSettings.collectAsStateWithLifecycle()
                val stats by statsViewModel.stats.collectAsStateWithLifecycle()
                val reelsStats by statsViewModel.reels.collectAsStateWithLifecycle()
                val guardState by statsViewModel.guard.collectAsStateWithLifecycle()

                val navController = rememberNavController()
                val postNotifLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { permissionViewModel.refreshPermissions() }
                )

                // Navigate to Home automatically once wizard completes
                LaunchedEffect(permissionState.allRequiredGranted) {
                    if (permissionState.allRequiredGranted) {
                        if (navController.currentDestination?.route == Screen.Permission.route ||
                            navController.currentDestination == null
                        ) {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Permission.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    } else if (navController.currentDestination?.route != Screen.Permission.route) {
                        navController.navigate(Screen.Permission.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }

                val navigateTab: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Surface(color = SkyBackground) {
                    Scaffold(
                        containerColor = SkyBackground,
                        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Bottom),
                        bottomBar = {
                            if (permissionState.allRequiredGranted) {
                                val navBackStackEntry by navController.currentBackStackEntryAsState()
                                val currentRoute = navBackStackEntry?.destination?.route
                                Surface(color = Color.White, shadowElevation = 4.dp) {
                                    androidx.compose.foundation.layout.Column {
                                        HorizontalDivider(color = SkyBorder, thickness = 1.dp)
                                        NavigationBar(
                                            containerColor = Color.White,
                                            tonalElevation = 0.dp
                                        ) {
                                            val itemColors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = SkyPrimaryDeep,
                                                selectedTextColor = SkyPrimaryDeep,
                                                indicatorColor = SkyChipBg,
                                                unselectedIconColor = SkyTextSecondary,
                                                unselectedTextColor = SkyTextSecondary
                                            )
                                            // 4 clean bottom tabs: Home, Apps, Alarm, Stats
                                            NavigationBarItem(
                                                selected = currentRoute == Screen.Home.route,
                                                onClick = { navigateTab(Screen.Home.route) },
                                                icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                                label = { Text("Home", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                                colors = itemColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == Screen.Apps.route,
                                                onClick = {
                                                    appLockViewModel.loadApplications()
                                                    navigateTab(Screen.Apps.route)
                                                },
                                                icon = { Icon(Icons.Rounded.Apps, contentDescription = "Apps") },
                                                label = { Text("Apps", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                                colors = itemColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == Screen.Alarm.route,
                                                onClick = {
                                                    alarmViewModel.refresh()
                                                    navigateTab(Screen.Alarm.route)
                                                },
                                                icon = { Icon(Icons.Rounded.Alarm, contentDescription = "Alarm") },
                                                label = { Text("Alarm", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                                colors = itemColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == Screen.Stats.route,
                                                onClick = {
                                                    statsViewModel.refresh()
                                                    navigateTab(Screen.Stats.route)
                                                },
                                                icon = { Icon(Icons.Rounded.BarChart, contentDescription = "Stats") },
                                                label = { Text("Stats", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                                colors = itemColors
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { paddingValues ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Permission.route,
                            modifier = Modifier.padding(paddingValues)
                        ) {
                            composable(Screen.Permission.route) {
                                PermissionScreen(
                                    state = permissionState,
                                    onRequestPostNotifications = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            openAppNotificationSettings()
                                        }
                                    },
                                    onRequestNotificationListener = { openNotificationListenerSettings() },
                                    onRequestDndAccess = { openDndPolicySettings() },
                                    onRequestUsageAccess = { openUsageAccessSettings() },
                                    onRequestAccessibility = { openAccessibilitySettings() },
                                    onRequestOverlayPermission = { openOverlaySettings() },
                                    onRequestBatteryOptimization = { openBatteryOptimizationSettings() },
                                    onSkipOptional = { permissionViewModel.skipCurrentOptionalStep() },
                                    onContinue = {
                                        navController.navigate(Screen.Home.route) {
                                            popUpTo(Screen.Permission.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(Screen.Home.route) {
                                HomeScreen(
                                    uiState = homeUiState,
                                    selectedHours = selectedHours,
                                    selectedMinutes = selectedMinutes,
                                    onDurationChange = { h, m -> homeViewModel.setCustomDuration(h, m) },
                                    onPresetSelected = { homeViewModel.applyPresetMinutes(it) },
                                    onStartTimer = { homeViewModel.startFocusTimer() },
                                    onStopNonStrictTimer = { homeViewModel.stopNonStrictTimer() },
                                    onStrictModeChange = { homeViewModel.setStrictMode(it) },
                                    onManageApps = {
                                        appLockViewModel.loadApplications()
                                        navigateTab(Screen.Apps.route)
                                    }
                                )
                            }
                            composable(Screen.Apps.route) {
                                AppLockScreen(
                                    state = appLockState,
                                    onSearchChange = { appLockViewModel.updateSearchQuery(it) },
                                    onToggleBlocked = { pkg, blocked -> appLockViewModel.toggleAppBlocked(pkg, blocked) },
                                    onToggleStudyPin = { pkg -> appLockViewModel.toggleStudyPin(pkg) },
                                    onSelectSocial = { appLockViewModel.selectSocial() },
                                    onSelectGames = { appLockViewModel.selectGames() },
                                    onSelectAll = { appLockViewModel.selectAll() },
                                    onClearAll = { appLockViewModel.clearAll() }
                                )
                            }
                            composable(Screen.Alarm.route) {
                                AlarmScreen(
                                    alarms = alarms,
                                    breakSettings = breakAlarmSettings,
                                    onSaveAlarm = { alarmViewModel.saveAlarm(it) },
                                    onToggleAlarm = { id, enabled -> alarmViewModel.toggleAlarm(id, enabled) },
                                    onDeleteAlarm = { alarmViewModel.deleteAlarm(it) },
                                    onUpdateBreakSettings = { alarmViewModel.updateBreakAlarmSettings(it) }
                                )
                            }
                            composable(Screen.Stats.route) {
                                StatsScreen(
                                    stats = stats,
                                    reels = reelsStats,
                                    guard = guardState,
                                    onUpdateReelsLimit = { bucket, mins ->
                                        statsViewModel.updateReelsLimit(bucket, mins)
                                    },
                                    onApplyWeeklyPlan = { statsViewModel.applyWeekly5hPlan() },
                                    onToggleSplitBlock = { statsViewModel.setSplitScreenBlocked(it) },
                                    onToggleFloatBlock = { statsViewModel.setFloatingWindowBlocked(it) },
                                    onToggleTarget = { t, en -> statsViewModel.setTargetEnabled(t, en) },
                                    onUpdateTargetLimit = { t, m -> statsViewModel.setTargetLimitMinutes(t, m) },
                                    onAddBlockedSite = { statsViewModel.addBlockedSite(it) },
                                    onRemoveBlockedSite = { statsViewModel.removeBlockedSite(it) },
                                    onAddPrize = { statsViewModel.addPrize(it) },
                                    onClaimPrize = { statsViewModel.claimPrize(it) },
                                    onRedeemBonus = { statsViewModel.redeemBonusFiveMinutes(it) },
                                    selectableApps = { statsViewModel.getSelectableApps() },
                                    getAppLimit = { statsViewModel.getAppLimitMinutes(it) },
                                    getAppUsed = { statsViewModel.getAppUsedMinutes(it) },
                                    onSetAppLimit = { pkg, mins -> statsViewModel.setAppLimitMinutes(pkg, mins) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleStartFocusIntent(intent)
    }

    private fun handleStartFocusIntent(intent: Intent?) {
        val duration = intent?.getIntExtra(AlarmRingingService.EXTRA_LAUNCH_FOCUS_DURATION, -1) ?: -1
        if (duration > 0) {
            val strict = intent?.getBooleanExtra(AlarmRingingService.EXTRA_LAUNCH_FOCUS_STRICT, true) ?: true
            homeViewModel.startFocusTimer(overrideDurationMinutes = duration, overrideStrict = strict)
            intent?.removeExtra(AlarmRingingService.EXTRA_LAUNCH_FOCUS_DURATION)
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(TimerService.ACTION_TIMER_UPDATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timerUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(timerUpdateReceiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(timerUpdateReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        com.disciplinedminds.reels.ReelsLimitStore(this).apply {
            rollDay()
            autoSetLimits()
        }
        val guardRules = com.disciplinedminds.guard.GuardRulesStore(this)
        if (!guardRules.isPlanned() && com.disciplinedminds.utils.StringUtils.isAccessGranted(this)) {
            com.disciplinedminds.guard.WeeklyLimitPlanner.applyWeeklyPlan(this)
        }
        permissionViewModel.refreshPermissions()
        homeViewModel.refreshState()
        appLockViewModel.loadApplications()
        alarmViewModel.refresh()
        statsViewModel.refresh()
    }

    private fun openAppNotificationSettings() {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            )
        }
    }

    private fun openNotificationListenerSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }

    private fun openDndPolicySettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
    }

    private fun openUsageAccessSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    }

    private fun openAccessibilitySettings() {
        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    private fun openOverlaySettings() {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            )
        }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    private enum class Screen(val route: String) {
        Permission("permission"),
        Home("home"),
        Apps("apps"),
        Alarm("alarm"),
        Stats("stats")
    }
}
