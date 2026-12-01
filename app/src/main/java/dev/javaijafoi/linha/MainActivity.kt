package dev.javaijafoi.linha

import android.Manifest
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.javaijafoi.linha.data.AlarmInfo
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
import dev.javaijafoi.linha.data.LeftPanel
import dev.javaijafoi.linha.data.News
import dev.javaijafoi.linha.data.NotifStore
import dev.javaijafoi.linha.data.Weather
import dev.javaijafoi.linha.data.hasCalendarPermission
import dev.javaijafoi.linha.data.hasLocationPermission
import dev.javaijafoi.linha.data.loadCalendarPreviewEvents
import dev.javaijafoi.linha.data.loadCalendars
import dev.javaijafoi.linha.data.loadEvents
import dev.javaijafoi.linha.data.loadNews
import dev.javaijafoi.linha.data.loadNextAlarm
import dev.javaijafoi.linha.data.loadWeather
import dev.javaijafoi.linha.ui.DrawerScreen
import dev.javaijafoi.linha.ui.HomeActions
import dev.javaijafoi.linha.ui.HomeData
import dev.javaijafoi.linha.ui.HomeScreen
import dev.javaijafoi.linha.ui.NewsScreen
import dev.javaijafoi.linha.ui.SettingsActions
import dev.javaijafoi.linha.ui.SettingsScreen
import dev.javaijafoi.linha.ui.WizardScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen {
    WIZARD,
    HOME,
    DRAWER,
    NEWS,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    private var permTick by mutableLongStateOf(0L)

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permTick = System.currentTimeMillis()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val app = application as LinhaApp
        val settingsStore = app.settingsStore
        val appsRepo = app.appsRepo

        setContent {
            val settings by settingsStore.state.collectAsState()
            val apps by appsRepo.apps.collectAsState()
            val notifs by NotifStore.notifs.collectAsState()
            val scope = rememberCoroutineScope()

            var screen by remember {
                mutableStateOf(if (settings.wizardDone) Screen.HOME else Screen.WIZARD)
            }
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
            var calendars by remember { mutableStateOf<List<CalendarAccount>>(emptyList()) }
            var events by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
            var previewEvents by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
            var weather by remember { mutableStateOf<Weather?>(null) }
            var alarm by remember { mutableStateOf<AlarmInfo?>(null) }
            var news by remember { mutableStateOf<List<News>>(emptyList()) }
            var newsLoading by remember { mutableStateOf(false) }
            var newsUpdatedMs by remember { mutableStateOf<Long?>(null) }
            var resumeTick by remember { mutableLongStateOf(0L) }

            val hasNotifAccess = remember(resumeTick, permTick) { NotifStore.isListenerEnabled(this) }
            val hasCalPerm = remember(resumeTick, permTick) { hasCalendarPermission(this) }
            val hasLocPerm = remember(resumeTick, permTick) { hasLocationPermission(this) }
            val hasLockAccess = remember(resumeTick, permTick) { NotifStore.isLockServiceEnabled(this) }

            fun refreshEventsAndCalendars() {
                scope.launch {
                    if (hasCalendarPermission(this@MainActivity)) {
                        calendars = loadCalendars(this@MainActivity)
                        events = loadEvents(
                            this@MainActivity,
                            settings.selectedCalendarIds,
                            settings.calendarFilterConfigured
                        )
                        previewEvents = loadCalendarPreviewEvents(this@MainActivity, 14)
                    } else {
                        calendars = emptyList()
                        events = emptyList()
                        previewEvents = emptyList()
                    }
                }
            }

            fun refreshWeather() {
                scope.launch {
                    loadWeather(this@MainActivity)?.let { weather = it }
                }
            }

            fun refreshNews() {
                scope.launch {
                    newsLoading = true
                    val loaded = loadNews(settings.enabledNewsSources)
                    if (loaded.isNotEmpty()) {
                        news = loaded
                        newsUpdatedMs = System.currentTimeMillis()
                    }
                    newsLoading = false
                }
            }

            // Lifecycle resume + alarm changes
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, ev ->
                    if (ev == Lifecycle.Event.ON_RESUME) {
                        nowMs = System.currentTimeMillis()
                        resumeTick = nowMs
                        NotifStore.refreshFromListener()
                        alarm = loadNextAlarm(this@MainActivity)
                        refreshEventsAndCalendars()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)

                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        alarm = loadNextAlarm(this@MainActivity)
                    }
                }
                ContextCompat.registerReceiver(
                    this@MainActivity,
                    receiver,
                    IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    try {
                        unregisterReceiver(receiver)
                    } catch (_: Throwable) {
                    }
                }
            }

            // Periodic clock + weather refresh
            LaunchedEffect(Unit) {
                alarm = loadNextAlarm(this@MainActivity)
                refreshWeather()
                while (true) {
                    delay(30_000L)
                    nowMs = System.currentTimeMillis()
                }
            }

            LaunchedEffect(settings.selectedCalendarIds, settings.calendarFilterConfigured, permTick) {
                refreshEventsAndCalendars()
            }

            LaunchedEffect(permTick) {
                refreshWeather()
            }

            LaunchedEffect(screen, settings.enabledNewsSources) {
                if (screen == Screen.NEWS && news.isEmpty()) {
                    refreshNews()
                }
            }

            BackHandler(enabled = screen != Screen.HOME) {
                screen = when (screen) {
                    Screen.WIZARD -> Screen.HOME
                    Screen.DRAWER, Screen.NEWS, Screen.SETTINGS -> Screen.HOME
                    Screen.HOME -> Screen.HOME
                }
            }

            val favoriteApps = remember(apps, settings.favoritePackages) {
                val map = apps.associateBy { it.packageName }
                settings.favoritePackages.mapNotNull { map[it] }
            }

            when (screen) {
                Screen.WIZARD -> {
                    WizardScreen(
                        settings = settings,
                        apps = apps,
                        calendars = calendars,
                        previewEvents = previewEvents,
                        nowMs = nowMs,
                        hasCalendarPerm = hasCalPerm,
                        hasLocationPerm = hasLocPerm,
                        hasNotifAccess = hasNotifAccess,
                        onUpdateSettings = { fn -> settingsStore.update(fn) },
                        onRequestCalendarPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                        },
                        onRequestLocationPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        onOpenNotifSettings = { openNotificationListenerSettings() },
                        onOpenAppDetails = { appsRepo.openAppInfo(packageName) },
                        onOpenHomeSettings = { openDefaultHomeSettings() },
                        onFinish = {
                            settingsStore.update { it.copy(wizardDone = true) }
                            screen = Screen.HOME
                        }
                    )
                }

                Screen.HOME -> {
                    HomeScreen(
                        settings = settings,
                        data = HomeData(
                            nowMs = nowMs,
                            notifs = notifs,
                            events = events,
                            weather = weather,
                            alarm = alarm,
                            favoriteApps = favoriteApps,
                            hasNotifAccess = hasNotifAccess,
                            hasCalendarPerm = hasCalPerm
                        ),
                        actions = HomeActions(
                            onOpenDrawer = { screen = Screen.DRAWER },
                            onSwipeLeftPanel = {
                                when (settings.leftPanel) {
                                    LeftPanel.DISCOVER -> appsRepo.openGoogleDiscover()
                                    LeftPanel.NOTICIAS -> screen = Screen.NEWS
                                    LeftPanel.NADA -> {}
                                }
                            },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenClock = { openClockApp() },
                            onOpenCalendar = { openCalendarApp() },
                            onDoubleTapLock = {
                                if (!NotifStore.lockScreenNow()) {
                                    openAccessibilitySettings()
                                }
                            },
                            onDismissNotif = { item -> NotifStore.dismiss(item.key) },
                            onReplyNotif = { item, act, txt ->
                                if (NotifStore.reply(this@MainActivity, act, txt)) {
                                    NotifStore.dismiss(item.key)
                                }
                            },
                            onMuteApp = { pkg ->
                                settingsStore.update { it.copy(mutedNotifPackages = it.mutedNotifPackages + pkg) }
                            },
                            onLaunchApp = { entry -> appsRepo.launch(entry) },
                            onOpenNotifPermission = { openNotificationListenerSettings() },
                            onOpenCalendarPermission = {
                                permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                            }
                        )
                    )
                }

                Screen.DRAWER -> {
                    DrawerScreen(
                        settings = settings,
                        apps = apps,
                        onLaunchApp = { entry ->
                            appsRepo.launch(entry)
                            screen = Screen.HOME
                        },
                        onToggleFavorite = { pkg ->
                            settingsStore.update { cur ->
                                val next = if (pkg in cur.favoritePackages) {
                                    cur.favoritePackages - pkg
                                } else {
                                    cur.favoritePackages + pkg
                                }
                                cur.copy(favoritePackages = next)
                            }
                        },
                        onOpenAppInfo = { pkg -> appsRepo.openAppInfo(pkg) },
                        onOpenWizardFavorites = { screen = Screen.WIZARD },
                        onClose = { screen = Screen.HOME }
                    )
                }

                Screen.NEWS -> {
                    NewsScreen(
                        settings = settings,
                        news = news,
                        loading = newsLoading,
                        lastUpdatedMs = newsUpdatedMs,
                        onOpenUrl = { url -> openUrl(url) },
                        onRefresh = { refreshNews() },
                        onBackHome = { screen = Screen.HOME }
                    )
                }

                Screen.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        apps = apps,
                        calendars = calendars,
                        previewEvents = previewEvents,
                        nowMs = nowMs,
                        hasNotifAccess = hasNotifAccess,
                        hasCalendarPerm = hasCalPerm,
                        hasLocationPerm = hasLocPerm,
                        hasLockAccess = hasLockAccess,
                        actions = SettingsActions(
                            onUpdate = { fn -> settingsStore.update(fn) },
                            onResetVisual = { settingsStore.resetVisualDefaults() },
                            onOpenWizard = { screen = Screen.WIZARD },
                            onOpenNotifSettings = { openNotificationListenerSettings() },
                            onOpenAppDetails = { appsRepo.openAppInfo(packageName) },
                            onRequestCalendarPerm = {
                                permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                            },
                            onRequestLocationPerm = {
                                permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                            },
                            onOpenAccessibilitySettings = { openAccessibilitySettings() },
                            onOpenHomeSettings = { openDefaultHomeSettings() },
                            onBack = { screen = Screen.HOME }
                        )
                    )
                }
            }
        }
    }

    private fun openNotificationListenerSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Throwable) {
        }
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Throwable) {
        }
    }

    private fun openDefaultHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Throwable) {
        }
    }

    private fun openClockApp() {
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        } catch (_: Throwable) {
        }
    }

    private fun openCalendarApp() {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
            }
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
        }
    }
}
