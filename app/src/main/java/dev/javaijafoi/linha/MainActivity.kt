package dev.javaijafoi.linha

import android.Manifest
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import dev.javaijafoi.linha.data.ContactEntry
import dev.javaijafoi.linha.data.DrawerGestureAction
import dev.javaijafoi.linha.data.HomeGestureAction
import dev.javaijafoi.linha.data.IcsFeed
import dev.javaijafoi.linha.data.News
import dev.javaijafoi.linha.data.NotifStore
import dev.javaijafoi.linha.data.Weather
import dev.javaijafoi.linha.data.hasCalendarPermission
import dev.javaijafoi.linha.data.hasContactsPermission
import dev.javaijafoi.linha.data.hasLocationPermission
import dev.javaijafoi.linha.data.loadCalendarPreviewEvents
import dev.javaijafoi.linha.data.loadCalendars
import dev.javaijafoi.linha.data.loadContacts
import dev.javaijafoi.linha.data.loadEventsInRange
import dev.javaijafoi.linha.data.loadIcsEvents
import dev.javaijafoi.linha.data.loadNews
import dev.javaijafoi.linha.data.loadNextAlarm
import dev.javaijafoi.linha.data.loadCachedWeather
import dev.javaijafoi.linha.data.loadWeather
import dev.javaijafoi.linha.ui.DrawerScreen
import dev.javaijafoi.linha.ui.HomeActions
import dev.javaijafoi.linha.ui.HomeData
import dev.javaijafoi.linha.ui.HomeScreen
import dev.javaijafoi.linha.ui.NewsScreen
import dev.javaijafoi.linha.ui.SettingsActions
import dev.javaijafoi.linha.ui.SettingsScreen
import dev.javaijafoi.linha.ui.WIZARD_FAVORITES_STEP
import dev.javaijafoi.linha.ui.WizardScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

enum class Screen {
    WIZARD,
    HOME,
    DRAWER,
    NEWS,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    private var permTick by mutableLongStateOf(0L)
    // Sobe a cada toque no botão Início com o Linha já aberto (gaveta, ajustes, notícias...).
    private var homeTick by mutableLongStateOf(0L)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homeTick = System.currentTimeMillis()
    }

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permTick = System.currentTimeMillis()
    }

    /** Pedido do papel "tela inicial" (janela padrão do Android). Se o sistema recusar, abre a tela de app de início. */
    private val homeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        permTick = System.currentTimeMillis()
        if (!dev.javaijafoi.linha.data.isDefaultLauncher(this)) {
            dev.javaijafoi.linha.data.openHomeChooserSettings(this)
        }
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
            var wizardStartStep by remember { mutableIntStateOf(0) }
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
            var loadedDays by remember { mutableIntStateOf(14) }
            val initCal = remember { Calendar.getInstance() }
            var monthViewYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
            var monthViewMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
            var calendars by remember { mutableStateOf<List<CalendarAccount>>(emptyList()) }
            var events by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
            var previewEvents by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
            var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
            var weather by remember { mutableStateOf<Weather?>(null) }
            var alarm by remember { mutableStateOf<AlarmInfo?>(null) }
            var news by remember { mutableStateOf<List<News>>(emptyList()) }
            var newsLoading by remember { mutableStateOf(false) }
            var newsUpdatedMs by remember { mutableStateOf<Long?>(null) }
            var resumeTick by remember { mutableLongStateOf(0L) }
            var lastMuted by remember { mutableStateOf<Pair<String, String>?>(null) }
            var weekendGameOpen by remember { mutableStateOf(false) }
            // Segurar o relógio só pausa o modo até a tela apagar; o atalho da home abre o modo
            // sem ligar o agendamento. Os dois somem quando a tela apaga.
            var weekendPaused by remember { mutableStateOf(false) }
            var weekendPeek by remember { mutableStateOf(false) }
            // Temas claros (Papel, Grade): ícones escuros na barra de status na home/gaveta.
            val lightBars = dev.javaijafoi.linha.ui.paletteFor(settings).isLight &&
                (screen == Screen.DRAWER || (screen == Screen.HOME &&
                    !((dev.javaijafoi.linha.data.Weekend.isActive(nowMs, settings) && !weekendPaused) || weekendPeek)))
            androidx.compose.runtime.LaunchedEffect(lightBars) {
                val t = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (lightBars) SystemBarStyle.light(t, t) else SystemBarStyle.dark(t),
                    navigationBarStyle = if (lightBars) SystemBarStyle.light(t, t) else SystemBarStyle.dark(t)
                )
            }
            val updateState by dev.javaijafoi.linha.data.UpdateManager.state.collectAsState()
            LaunchedEffect(resumeTick) { dev.javaijafoi.linha.data.UpdateManager.check() }
            // Botão Início volta sempre para a home (menos durante o assistente).
            LaunchedEffect(homeTick) {
                if (homeTick != 0L && screen != Screen.WIZARD) screen = Screen.HOME
            }

            val hasNotifAccess = remember(resumeTick, permTick) { NotifStore.isListenerEnabled(this) }
            val hasCalPerm = remember(resumeTick, permTick) { hasCalendarPermission(this) }
            val hasLocPerm = remember(resumeTick, permTick) { hasLocationPermission(this) }
            val hasContactsPerm = remember(resumeTick, permTick) { hasContactsPermission(this) }
            val isDefaultHome = remember(resumeTick, permTick) { dev.javaijafoi.linha.data.isDefaultLauncher(this) }

            fun refreshEventsAndCalendars() {
                scope.launch {
                    val curSettings = settingsStore.state.value
                    val deviceCals = if (hasCalendarPermission(this@MainActivity)) {
                        loadCalendars(this@MainActivity)
                    } else {
                        emptyList()
                    }
                    val icsCals = curSettings.icsFeeds.map { f ->
                        CalendarAccount(
                            id = f.id,
                            displayName = f.name,
                            accountName = "Microsoft / ICS",
                            accountType = "ICS",
                            color = f.color,
                            visible = f.enabled,
                            isPrimary = false
                        )
                    }
                    calendars = deviceCals + icsCals

                    val startCal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val todayStartMs = startCal.timeInMillis
                    val horizonEndMs = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, loadedDays) }.timeInMillis
                    val previewEndMs = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 14) }.timeInMillis

                    val monthStartCal = Calendar.getInstance().apply {
                        set(monthViewYear, monthViewMonth, 1, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val monthStartMs = monthStartCal.timeInMillis
                    val monthEndMs = (monthStartCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis

                    val rangeStartMs = minOf(todayStartMs, monthStartMs)
                    val rangeEndMs = maxOf(horizonEndMs, monthEndMs)

                    val deviceEvents = if (hasCalendarPermission(this@MainActivity)) {
                        loadEventsInRange(
                            this@MainActivity,
                            curSettings.selectedCalendarIds,
                            curSettings.calendarFilterConfigured,
                            rangeStartMs,
                            rangeEndMs
                        )
                    } else {
                        emptyList()
                    }
                    val devicePreview = if (hasCalendarPermission(this@MainActivity)) {
                        loadCalendarPreviewEvents(this@MainActivity, 14)
                    } else {
                        emptyList()
                    }

                    val icsLoaded = loadIcsEvents(
                        this@MainActivity,
                        curSettings.icsFeeds,
                        rangeStartMs,
                        rangeEndMs
                    )
                    val icsPreview = icsLoaded.filter { it.startMs in todayStartMs until previewEndMs }
                    val icsVisible = icsLoaded.filter { ev ->
                        !curSettings.calendarFilterConfigured || ev.calendarId in curSettings.selectedCalendarIds
                    }

                    events = (deviceEvents + icsVisible).sortedBy { it.startMs }
                    previewEvents = (devicePreview + icsPreview).sortedBy { it.startMs }
                }
            }

            fun addIcsFeed(name: String, url: String) {
                settingsStore.update { cur ->
                    val nextId = (cur.icsFeeds.minOfOrNull { it.id }?.coerceAtMost(-1000L) ?: -1000L) - 1L
                    val feed = IcsFeed(id = nextId, name = name, url = url)
                    val nextSelected = if (cur.calendarFilterConfigured) {
                        cur.selectedCalendarIds + nextId
                    } else {
                        cur.selectedCalendarIds
                    }
                    cur.copy(
                        icsFeeds = cur.icsFeeds + feed,
                        selectedCalendarIds = nextSelected
                    )
                }
            }

            fun removeIcsFeed(id: Long) {
                settingsStore.update { cur ->
                    cur.copy(
                        icsFeeds = cur.icsFeeds.filterNot { it.id == id },
                        selectedCalendarIds = cur.selectedCalendarIds - id
                    )
                }
            }

            // O mesmo deslize pode chegar duas vezes (rodapé/topo e a tela inteira leem o gesto):
            // ignora a repetição para não abrir a câmera ou a cortina duas vezes.
            var lastGesture by remember { mutableStateOf<Pair<HomeGestureAction, Long>?>(null) }
            fun executeHomeGesture(action: HomeGestureAction) {
                val t = System.currentTimeMillis()
                val prev = lastGesture
                if (prev != null && prev.first == action && t - prev.second < 600L) return
                lastGesture = action to t
                when (action) {
                    HomeGestureAction.NADA -> {}
                    HomeGestureAction.GAVETA -> screen = Screen.DRAWER
                    HomeGestureAction.DISCOVER -> if (!appsRepo.openGoogleDiscover()) screen = Screen.NEWS
                    HomeGestureAction.NOTICIAS -> screen = Screen.NEWS
                    HomeGestureAction.NOTIFICACOES -> NotifStore.expandNotificationShade(this@MainActivity)
                    HomeGestureAction.AJUSTES -> screen = Screen.SETTINGS
                    HomeGestureAction.TRAVAR -> {}
                    HomeGestureAction.CAMERA -> openCameraApp()
                }
            }

            fun executeDrawerGesture(action: DrawerGestureAction) {
                when (action) {
                    DrawerGestureAction.NADA -> {}
                    DrawerGestureAction.FECHAR -> screen = Screen.HOME
                    DrawerGestureAction.BUSCA -> {}
                    DrawerGestureAction.DISCOVER -> appsRepo.openGoogleDiscover()
                    DrawerGestureAction.NOTICIAS -> screen = Screen.NEWS
                    DrawerGestureAction.AJUSTES -> screen = Screen.SETTINGS
                }
            }

            var weatherLoading by remember { mutableStateOf(false) }
            var lastWeatherTryMs by remember { mutableLongStateOf(0L) }
            fun refreshWeather() {
                if (weatherLoading) return
                weatherLoading = true
                lastWeatherTryMs = System.currentTimeMillis()
                scope.launch {
                    try {
                        loadWeather(this@MainActivity)?.let { weather = it }
                    } finally {
                        weatherLoading = false
                    }
                }
            }

            /** Clima velho (mais de 15 min) ou sem clima: tenta de novo, no máximo a cada 2 min. */
            fun refreshWeatherIfStale() {
                val now = System.currentTimeMillis()
                val stale = now - (weather?.fetchedMs ?: 0L) > 15 * 60_000L
                if (stale && now - lastWeatherTryMs > 2 * 60_000L) refreshWeather()
            }

            /** Puxa tudo de novo: alarme, agenda, notificações e (se velho) clima. */
            fun refreshAllData() {
                nowMs = System.currentTimeMillis()
                NotifStore.refreshFromListener()
                alarm = loadNextAlarm(this@MainActivity)
                refreshEventsAndCalendars()
                refreshWeatherIfStale()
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
                        resumeTick = System.currentTimeMillis()
                        lastWeatherTryMs = 0L // ao voltar para o launcher, pode tentar o clima na hora
                        refreshAllData()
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
                val screenOffReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        weekendPaused = false
                        weekendPeek = false
                        weekendGameOpen = false
                    }
                }
                ContextCompat.registerReceiver(
                    this@MainActivity,
                    screenOffReceiver,
                    IntentFilter(Intent.ACTION_SCREEN_OFF),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    try {
                        unregisterReceiver(receiver)
                    } catch (_: Throwable) {
                    }
                    try {
                        unregisterReceiver(screenOffReceiver)
                    } catch (_: Throwable) {
                    }
                }
            }

            // Periodic clock + weather refresh
            LaunchedEffect(Unit) {
                alarm = loadNextAlarm(this@MainActivity)
                // Abre já com a última previsão salva e busca a nova em seguida.
                if (weather == null) loadCachedWeather(this@MainActivity)?.let { if (weather == null) weather = it }
                refreshWeather()
                var lastDay = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                while (true) {
                    delay(30_000L)
                    nowMs = System.currentTimeMillis()
                    val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                    if (day != lastDay) {
                        // Virou o dia: agenda, alarme e previsão mudam de dia.
                        lastDay = day
                        lastWeatherTryMs = 0L
                        weather = weather?.copy(fetchedMs = 0L)
                        refreshAllData()
                    } else {
                        refreshWeatherIfStale()
                    }
                }
            }

            // Voltar para a home (da gaveta, Ajustes, notícias) também atualiza os dados.
            var lastScreen by remember { mutableStateOf(screen) }
            LaunchedEffect(screen) {
                if (screen == Screen.HOME && lastScreen != Screen.HOME) refreshAllData()
                lastScreen = screen
            }

            LaunchedEffect(
                settings.selectedCalendarIds,
                settings.calendarFilterConfigured,
                settings.icsFeeds,
                permTick,
                loadedDays,
                monthViewYear,
                monthViewMonth
            ) {
                refreshEventsAndCalendars()
            }

            LaunchedEffect(permTick) {
                refreshWeather()
            }

            LaunchedEffect(settings.hideOngoingNotifs) {
                NotifStore.hideOngoing = settings.hideOngoingNotifs
            }

            // Contatos: lê uma vez e de novo só quando a agenda do celular muda.
            var contactsTick by remember { mutableLongStateOf(0L) }
            DisposableEffect(hasContactsPerm) {
                val observer = object : android.database.ContentObserver(
                    android.os.Handler(android.os.Looper.getMainLooper())
                ) {
                    override fun onChange(selfChange: Boolean) {
                        contactsTick = System.currentTimeMillis()
                    }
                }
                if (hasContactsPerm) {
                    try {
                        contentResolver.registerContentObserver(
                            android.provider.ContactsContract.Contacts.CONTENT_URI, true, observer
                        )
                    } catch (_: Throwable) {
                    }
                }
                onDispose {
                    try {
                        contentResolver.unregisterContentObserver(observer)
                    } catch (_: Throwable) {
                    }
                }
            }
            LaunchedEffect(hasContactsPerm, contactsTick, permTick) {
                if (hasContactsPerm) {
                    if (contactsTick > 0L) delay(1_500L) // junta várias mudanças seguidas
                    contacts = loadContacts(this@MainActivity)
                }
            }

            LaunchedEffect(screen, settings.enabledNewsSources) {
                if (screen == Screen.NEWS && news.isEmpty()) {
                    refreshNews()
                }
            }

            // Sempre ligado: na home o "voltar" não faz nada (sem isso o sistema fecha o
            // launcher e o reabre, com aquela animação de "voltar para a home").
            BackHandler(enabled = true) {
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

            Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val ease = FastOutSlowInEasing
                    when {
                        initialState == Screen.HOME && targetState == Screen.DRAWER -> {
                            (slideInVertically(tween(240, easing = ease)) { it / 3 } + fadeIn(tween(200))) togetherWith
                                (scaleOut(targetScale = 0.95f, animationSpec = tween(200)) + fadeOut(tween(180)))
                        }
                        initialState == Screen.DRAWER && targetState == Screen.HOME -> {
                            (scaleIn(initialScale = 0.95f, animationSpec = tween(220)) + fadeIn(tween(180))) togetherWith
                                (slideOutVertically(tween(220, easing = ease)) { it / 3 } + fadeOut(tween(160)))
                        }
                        initialState == Screen.HOME && targetState == Screen.NEWS -> {
                            (slideInHorizontally(tween(220, easing = ease)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(200)) { it / 5 } + fadeOut(tween(160)))
                        }
                        initialState == Screen.NEWS && targetState == Screen.HOME -> {
                            (slideInHorizontally(tween(220, easing = ease)) { it / 4 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(160)))
                        }
                        else -> fadeIn(tween(190)) togetherWith fadeOut(tween(150))
                    }
                },
                label = "screenNav"
            ) { targetScreen ->
                when (targetScreen) {
                Screen.WIZARD -> {
                    WizardScreen(
                        settings = settings,
                        initialStep = wizardStartStep,
                        apps = apps,
                        calendars = calendars,
                        previewEvents = previewEvents,
                        nowMs = nowMs,
                        hasCalendarPerm = hasCalPerm,
                        hasLocationPerm = hasLocPerm,
                        hasNotifAccess = hasNotifAccess,
                        hasContactsPerm = hasContactsPerm,
                        isDefaultHome = isDefaultHome,
                        onUpdateSettings = { fn -> settingsStore.update(fn) },
                        onRequestContactsPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                        },
                        onLeaveDefaultHome = { dev.javaijafoi.linha.data.openHomeChooserSettings(this@MainActivity) },
                        onRequestCalendarPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                        },
                        onRequestLocationPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        onOpenNotifSettings = { openNotificationListenerSettings() },
                        onOpenAppDetails = { appsRepo.openAppInfo(packageName) },
                        onOpenHomeSettings = {
                            // Último passo: ao virar a tela inicial, o Android abre um Linha novo como
                            // home; sem isto ele recomeçava o assistente no passo 1.
                            settingsStore.update { it.copy(wizardDone = true) }
                            screen = Screen.HOME
                            openDefaultHomeSettings()
                        },
                        onOpenOutlook = { openOutlookApp() },
                        onAddIcsFeed = { name, url -> addIcsFeed(name, url) },
                        onRemoveIcsFeed = { id -> removeIcsFeed(id) },
                        onFinish = {
                            settingsStore.update { it.copy(wizardDone = true) }
                            screen = Screen.HOME
                        }
                    )
                }

                Screen.HOME -> {
                    val weekendScheduled = dev.javaijafoi.linha.data.Weekend.isActive(nowMs, settings)
                    if (!weekendScheduled && weekendPaused) weekendPaused = false
                    val weekendOn = (weekendScheduled && !weekendPaused) || weekendPeek
                    HomeScreen(
                        settings = settings,
                        data = HomeData(
                            nowMs = nowMs,
                            notifs = notifs,
                            events = events,
                            weather = weather,
                            alarm = alarm,
                            favoriteApps = favoriteApps,
                            dock = settings.dockItems.mapNotNull { k ->
                                when {
                                    k.startsWith("a:") -> apps.firstOrNull { it.packageName == k.drop(2) }
                                        ?.let { dev.javaijafoi.linha.ui.DockEntry.App(it) }
                                    k.startsWith("c:") -> contacts.firstOrNull { it.favKey == k.drop(2) }
                                        ?.let { dev.javaijafoi.linha.ui.DockEntry.Person(it) }
                                    else -> null
                                }
                            },
                            hasNotifAccess = hasNotifAccess,
                            hasCalendarPerm = hasCalPerm,
                            updateVersion = when (val u = updateState) {
                                is dev.javaijafoi.linha.data.UpdateState.Available -> u.release.versionName
                                is dev.javaijafoi.linha.data.UpdateState.ReadyToInstall -> u.release.versionName
                                is dev.javaijafoi.linha.data.UpdateState.Downloading -> u.release.versionName
                                else -> null
                            },
                            homeTick = homeTick,
                            updateProgress = (updateState as? dev.javaijafoi.linha.data.UpdateState.Downloading)?.progress,
                            loadedDays = loadedDays,
                            maxDays = 90,
                            monthViewYear = monthViewYear,
                            monthViewMonth = monthViewMonth
                        ),
                        actions = HomeActions(
                            onOpenDrawer = { screen = Screen.DRAWER },
                            onHomeGesture = { action -> executeHomeGesture(action) },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenWeekend = {
                                // Switch do topo: liga ou desliga o modo de verdade.
                                val t = System.currentTimeMillis()
                                val on = dev.javaijafoi.linha.data.Weekend.isActive(t, settings)
                                settingsStore.update { dev.javaijafoi.linha.data.Weekend.setManual(!on, t, it) }
                                weekendPaused = false
                                weekendPeek = false
                                nowMs = t
                            },
                            onOpenUpdate = { dev.javaijafoi.linha.data.UpdateManager.downloadAndInstall(this@MainActivity) },
                            onOpenClock = { openClockApp() },
                            onOpenCalendar = { ev -> openCalendarApp(ev) },
                            onDismissNotif = { item -> NotifStore.dismiss(item.key) },
                            onArchiveNotif = { item -> NotifStore.archive(item.key) },
                            onReplyNotif = { item, act, txt ->
                                if (NotifStore.reply(this@MainActivity, act, txt)) {
                                    NotifStore.dismiss(item.key)
                                }
                            },
                            onMuteApp = { pkg ->
                                settingsStore.update { it.copy(mutedNotifPackages = it.mutedNotifPackages + pkg) }
                                val label = apps.firstOrNull { it.packageName == pkg }?.label
                                    ?: notifs.firstOrNull { it.packageName == pkg }?.appName ?: pkg
                                lastMuted = pkg to label
                            },
                            onLaunchApp = { entry -> appsRepo.launch(entry) },
                            onOpenNotifPermission = { openNotificationListenerSettings() },
                            onOpenContact = { c ->
                                val wa = c.whatsappDigits
                                if (wa != null) openWhatsApp(wa) else openDialer(c.phone)
                            },
                            onOpenCalendarPermission = {
                                permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                            },
                            onLoadMoreDays = {
                                if (loadedDays < 90) loadedDays = (loadedDays + 21).coerceAtMost(90)
                            },
                            onViewMonthChanged = { y, m ->
                                monthViewYear = y
                                monthViewMonth = m
                            },
                            onEnsureDateLoaded = { dayStartMs ->
                                val todayStart = dev.javaijafoi.linha.ui.startOfDayMs(nowMs)
                                val diff = ((dayStartMs - todayStart) / 86_400_000L).toInt().coerceAtLeast(0)
                                if (diff + 7 > loadedDays) {
                                    loadedDays = (diff + 10).coerceAtMost(90)
                                }
                            }
                        ),
                        weekend = if (!weekendOn) null else {
                            {
                                dev.javaijafoi.linha.ui.WeekendContent(
                                    settings = settings,
                                    untilMs = if (weekendScheduled) dev.javaijafoi.linha.data.Weekend.activeUntil(nowMs, settings) else null,
                                    peek = !weekendScheduled,
                                    onExit = {
                                        if (weekendScheduled) weekendPaused = true
                                        weekendPeek = false
                                        weekendGameOpen = false
                                    },
                                    onOpenSettings = { screen = Screen.SETTINGS },
                                    onGameOpenChanged = { weekendGameOpen = it }
                                )
                            }
                        },
                        blockGestures = weekendOn && weekendGameOpen
                    )
                }

                Screen.DRAWER -> {
                    DrawerScreen(
                        settings = settings,
                        apps = apps,
                        contacts = contacts,
                        hasContactsPerm = hasContactsPerm,
                        onRequestContactsPerm = {
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                        },
                        onDialContact = { phone -> openDialer(phone) },
                        onWhatsAppContact = { digits -> openWhatsApp(digits) },
                        onToggleDockItem = { key -> toggleDockItem(settingsStore, key) },
                        onToggleFavoriteContact = { key ->
                            settingsStore.update { cur ->
                                val next = if (key in cur.favoriteContacts) cur.favoriteContacts - key
                                else cur.favoriteContacts + key
                                cur.copy(favoriteContacts = next)
                            }
                        },
                        onSetIconOverride = { pkg, ov ->
                            settingsStore.update { cur ->
                                cur.copy(iconOverrides = if (ov == null) cur.iconOverrides - pkg else cur.iconOverrides + (pkg to ov))
                            }
                        },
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
                        onOpenWizardFavorites = {
                            wizardStartStep = WIZARD_FAVORITES_STEP
                            screen = Screen.WIZARD
                        },
                        onDrawerGesture = { action -> executeDrawerGesture(action) },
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
                        hasContactsPerm = hasContactsPerm,
                        contacts = contacts,
                        isDefaultHome = isDefaultHome,
                        actions = SettingsActions(
                            onUpdate = { fn -> settingsStore.update(fn) },
                            onResetVisual = { settingsStore.resetVisualDefaults() },
                            onOpenWizard = {
                                wizardStartStep = 0
                                screen = Screen.WIZARD
                            },
                            onOpenNotifSettings = { openNotificationListenerSettings() },
                            onOpenAppDetails = { appsRepo.openAppInfo(packageName) },
                            onRequestCalendarPerm = {
                                permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                            },
                            onRequestLocationPerm = {
                                permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                            },
                            onRequestContactsPerm = {
                                permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                            },
                            onOpenHomeSettings = { openDefaultHomeSettings() },
                            onLeaveDefaultHome = { dev.javaijafoi.linha.data.openHomeChooserSettings(this@MainActivity) },
                            onOpenOutlook = { openOutlookApp() },
                            onAddIcsFeed = { name, url -> addIcsFeed(name, url) },
                            onRemoveIcsFeed = { id -> removeIcsFeed(id) },
                            onUpdateApp = { dev.javaijafoi.linha.data.UpdateManager.downloadAndInstall(this@MainActivity) },
                            onBack = { screen = Screen.HOME }
                        ),
                        updateState = updateState
                    )
                }
            }
        }

            // "App silenciado · Desfazer" por 5 segundos depois de silenciar.
            val muted = lastMuted
            if (muted != null) {
                LaunchedEffect(muted) {
                    delay(5_000L)
                    if (lastMuted == muted) lastMuted = null
                }
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    modifier = androidx.compose.ui.Modifier
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 90.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(androidx.compose.ui.graphics.Color(0xFF26272B))
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    androidx.compose.material3.Text(
                        "${muted.second} silenciado",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 13.sp
                    )
                    androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(14.dp))
                    androidx.compose.material3.Text(
                        "Desfazer",
                        color = androidx.compose.ui.graphics.Color(settings.accent.hex),
                        fontSize = 13.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = androidx.compose.ui.Modifier.clickable {
                            settingsStore.update { it.copy(mutedNotifPackages = it.mutedNotifPackages - muted.first) }
                            lastMuted = null
                        }
                    )
                }
            }
            }
        }
    }

    private fun openNotificationListenerSettings() {
        // Android 11+: abre direto a chave do Linha, em vez da lista de todos os apps.
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        android.content.ComponentName(this, dev.javaijafoi.linha.data.NotifListener::class.java).flattenToString()
                    )
                )
                return
            } catch (_: Throwable) {
            }
        }
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Throwable) {
        }
    }

    /**
     * Tornar o Linha a tela inicial. No Android 10+ usa a janela padrão do sistema
     * ("Definir Linha como app de início padrão?"), que funciona igual em Motorola, Samsung,
     * Pixel e Xiaomi. Se ela não abrir (ou já foi negada 2x), vai para a tela de app de início.
     */
    private fun openDefaultHomeSettings() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            try {
                val rm = getSystemService(android.app.role.RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) &&
                    !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
                ) {
                    homeRoleLauncher.launch(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME))
                    return
                }
            } catch (_: Throwable) {
            }
        }
        dev.javaijafoi.linha.data.openHomeChooserSettings(this)
    }

    /** Fixa/tira um item do rodapé (máx. 5; avisa quando está cheio). */
    private fun toggleDockItem(store: dev.javaijafoi.linha.data.SettingsStore, key: String) {
        val cur = store.state.value
        if (key !in cur.dockItems && cur.dockItems.size >= 5) {
            android.widget.Toast.makeText(this, "Rodapé cheio (5). Tire um em Ajustes > Rodapé da home.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val adding = key !in cur.dockItems
        android.widget.Toast.makeText(
            this,
            if (adding) "Fixado no rodapé da home" else "Tirado do rodapé",
            android.widget.Toast.LENGTH_SHORT
        ).show()
        store.update { s ->
            val next = if (key in s.dockItems) s.dockItems - key else s.dockItems + key
            s.copy(
                dockItems = next,
                favMode = if (s.favMode == dev.javaijafoi.linha.data.FavMode.NENHUM) dev.javaijafoi.linha.data.FavMode.ICONES else s.favMode
            )
        }
    }

    private fun openClockApp() {
        // 1) O PendingIntent do próprio alarme (o HyperOS nem sempre atende SHOW_ALARMS).
        loadNextAlarm(this)?.showIntent?.let { pi ->
            try {
                val opts = android.app.ActivityOptions.makeBasic()
                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    opts.setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                }
                pi.send(this, 0, null, null, null, null, opts.toBundle())
                return
            } catch (_: Throwable) {
            }
        }
        // 2) Tela de alarmes padrão. 3) Abrir direto algum app de relógio conhecido.
        val show = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (show.resolveActivity(packageManager) != null) {
            try {
                startActivity(show)
                return
            } catch (_: Throwable) {
            }
        }
        val clockPkgs = listOf(
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.miui.clock"
        )
        for (pkg in clockPkgs) {
            val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            try {
                startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Throwable) {
            }
        }
        android.widget.Toast.makeText(this, "Não achei o app de relógio", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun openCalendarApp(event: CalEvent? = null) {
        if (event != null && event.calendarId > 0L && event.id > 0L) {
            try {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id)
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMs)
                    if (event.endMs > event.startMs) {
                        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMs)
                    }
                }
                startActivity(intent)
                return
            } catch (_: Throwable) {
            }
        }
        try {
            val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            if (event != null) builder.appendPath(event.startMs.toString())
            startActivity(Intent(Intent.ACTION_VIEW, builder.build()))
        } catch (_: Throwable) {
        }
    }

    private fun openDialer(phone: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
        } catch (_: Throwable) {
        }
    }

    private fun openWhatsApp(digits: String) {
        val clean = if (digits.length in 10..11) "55$digits" else digits
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean")))
        } catch (_: Throwable) {
            openDialer(digits)
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
        }
    }

    private fun openCameraApp() {
        try {
            startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        } catch (_: Throwable) {
        }
    }

    private fun openOutlookApp() {
        val launched = (application as LinhaApp).appsRepo.launchPackage("com.microsoft.office.outlook")
        if (!launched) {
            openUrl("https://play.google.com/store/apps/details?id=com.microsoft.office.outlook")
        }
    }
}
