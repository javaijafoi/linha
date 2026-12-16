package dev.javaijafoi.linha.ui

import android.app.PendingIntent
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.AlarmInfo
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.ClockPos
import dev.javaijafoi.linha.data.ClockSize
import dev.javaijafoi.linha.data.DayTapMode
import dev.javaijafoi.linha.data.FavMode
import dev.javaijafoi.linha.data.HomeGestureAction
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.Tema
import dev.javaijafoi.linha.data.NotifAction
import dev.javaijafoi.linha.data.NotifItem
import dev.javaijafoi.linha.data.SearchBarMode
import dev.javaijafoi.linha.data.TlStyle
import dev.javaijafoi.linha.data.TopStripMode
import dev.javaijafoi.linha.data.Weather
import dev.javaijafoi.linha.data.WeatherMode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar

/** Um item do rodapé da home: app ou pessoa. */
sealed interface DockEntry {
    val label: String
    data class App(val app: AppEntry) : DockEntry { override val label get() = app.label }
    data class Person(val contact: dev.javaijafoi.linha.data.ContactEntry) : DockEntry {
        override val label get() = contact.name.substringBefore(' ')
    }
}

data class HomeData(
    val nowMs: Long,
    val notifs: List<NotifItem>,
    val events: List<CalEvent>,
    val weather: Weather?,
    val alarm: AlarmInfo?,
    val favoriteApps: List<AppEntry>,
    /** Rodapé na ordem escolhida nos Ajustes (apps e pessoas). */
    val dock: List<DockEntry> = emptyList(),
    val hasNotifAccess: Boolean,
    val hasCalendarPerm: Boolean,
    /** Versão nova disponível no GitHub (null se não há). */
    val updateVersion: String? = null,
    /** Muda a cada toque no botão Início: a home volta para o "agora". */
    val homeTick: Long = 0L,
    /** 0..1 enquanto baixa a atualização; null fora do download. */
    val updateProgress: Float? = null,
    val loadedDays: Int = 14,
    val maxDays: Int = 90,
    val monthViewYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val monthViewMonth: Int = Calendar.getInstance().get(Calendar.MONTH)
)

data class HomeActions(
    val onOpenDrawer: () -> Unit,
    val onHomeGesture: (HomeGestureAction) -> Unit,
    val onOpenSettings: () -> Unit,
    /** Switch do topo: liga/desliga o modo fim de semana. */
    val onOpenWeekend: () -> Unit = {},
    val onOpenClock: () -> Unit,
    val onOpenCalendar: (CalEvent?) -> Unit,
    val onDismissNotif: (NotifItem) -> Unit,
    /** Some só do Linha (fica na barra do celular). */
    val onArchiveNotif: (NotifItem) -> Unit = {},
    /** "Limpar tudo": apaga as que dá para apagar e arquiva as fixas. */
    val onClearAllNotifs: (List<NotifItem>) -> Unit = {},
    val onReplyNotif: (NotifItem, NotifAction, String) -> Unit,
    val onMuteApp: (String) -> Unit,
    val onLaunchApp: (AppEntry) -> Unit,
    val onOpenNotifPermission: () -> Unit,
    val onOpenCalendarPermission: () -> Unit,
    val onOpenUpdate: () -> Unit = {},
    /** Toque numa pessoa do rodapé: WhatsApp, ou liga se ela não tiver. */
    val onOpenContact: (dev.javaijafoi.linha.data.ContactEntry) -> Unit = {},
    val onLoadMoreDays: () -> Unit = {},
    val onViewMonthChanged: (year: Int, month: Int) -> Unit = { _, _ -> },
    val onEnsureDateLoaded: (dayStartMs: Long) -> Unit = {}
)

@Composable
fun HomeScreen(
    settings: LauncherSettings,
    data: HomeData,
    actions: HomeActions,
    /** Modo fim de semana: ocupa o lugar do topo e da linha do tempo; rodapé e busca continuam. */
    weekend: (@Composable () -> Unit)? = null,
    /** Um jogo do modo fim de semana está aberto: os deslizes da home não disparam. */
    blockGestures: Boolean = false
) {
    val pal = paletteFor(settings)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic(settings.hapticsEnabled)
    val todayStartMs = remember(data.nowMs) { startOfDayMs(data.nowMs) }
    val todayKey = remember(todayStartMs) { dayKeyFor(todayStartMs) }
    val tomorrowKey = remember(todayStartMs) {
        val c = Calendar.getInstance().apply {
            timeInMillis = todayStartMs
            add(Calendar.DAY_OF_YEAR, 1)
        }
        dayKeyFor(c.timeInMillis)
    }

    var monthExpanded by remember { mutableStateOf(false) }
    var showHiddenPast by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }
    LaunchedEffect(confirmClearAll) {
        if (confirmClearAll) {
            kotlinx.coroutines.delay(3_000)
            confirmClearAll = false
        }
    }
    var selectedDayKey by remember { mutableStateOf(todayKey) }
    var visibleDayKey by remember { mutableStateOf(todayKey) }
    var pinnedDayKey by remember { mutableStateOf<String?>(null) }
    var pendingJumpKey by remember { mutableStateOf<String?>(null) }

    val timeline = remember(
        data.nowMs,
        settings,
        data.notifs,
        data.events,
        data.weather,
        data.alarm,
        data.loadedDays,
        pinnedDayKey
    ) {
        buildTimeline(
            nowMs = data.nowMs,
            settings = settings,
            notifs = data.notifs,
            events = data.events,
            weather = data.weather,
            alarm = data.alarm,
            horizonDays = data.loadedDays,
            pinnedDayKey = pinnedDayKey,
            // Na última hora o alarme já aparece no cartão do topo: não repete na lista.
            hideAlarmWithinMs = 60 * 60_000L
        )
    }
    var expandedNotifId by remember { mutableStateOf<String?>(null) }
    // Gestos lidos depois dos filhos (passo Final), sem consumir, para funcionarem em qualquer
    // ponto da tela mesmo com a lista rolável por cima. Para cima só vale com a lista no fim,
    // para baixo só com a lista no topo. Um deslize lateral que um item já usou (dispensar
    // notificação) não dispara o gesto da home.
    val listState = rememberLazyListState()
    val gestureSettings by rememberUpdatedState(settings)
    val gestureActions by rememberUpdatedState(actions)

    fun selectDay(key: String, dayStartMs: Long) {
        selectedDayKey = key
        val cal = Calendar.getInstance().apply { timeInMillis = dayStartMs }
        actions.onViewMonthChanged(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))

        if (settings.dayTapMode == DayTapMode.PULAR) {
            actions.onEnsureDateLoaded(dayStartMs)
            visibleDayKey = key
            pinnedDayKey = if (key != todayKey && key != tomorrowKey) key else null
            pendingJumpKey = key
        } else {
            visibleDayKey = key
        }
        if (settings.autoCollapseMonth) {
            monthExpanded = false
        }
    }

    fun backToNow() {
        haptic(HapticKind.CONFIRM)
        selectedDayKey = todayKey
        visibleDayKey = todayKey
        pinnedDayKey = null
        pendingJumpKey = null
        monthExpanded = false
        val cal = Calendar.getInstance().apply { timeInMillis = todayStartMs }
        actions.onViewMonthChanged(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        scope.launch {
            listState.animateScrollToItem(0)
        }
    }

    // Botão Início (mesmo voltando de outro app): volta ao "agora", como os outros launchers.
    LaunchedEffect(data.homeTick) {
        if (data.homeTick == 0L) return@LaunchedEffect
        selectedDayKey = todayKey
        visibleDayKey = todayKey
        pinnedDayKey = null
        pendingJumpKey = null
        monthExpanded = false
        expandedNotifId = null
        val cal = Calendar.getInstance().apply { timeInMillis = todayStartMs }
        actions.onViewMonthChanged(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        listState.scrollToItem(0)
    }

    // Infinite scroll loader
    LaunchedEffect(listState, data.loadedDays, data.maxDays, settings.dayTapMode) {
        if (settings.dayTapMode != DayTapMode.PULAR) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val lastIdx = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastIdx to info.totalItemsCount
        }.distinctUntilChanged().collect { (lastIdx, total) ->
            if (total > 0 && lastIdx >= total - 3 && data.loadedDays < data.maxDays) {
                actions.onLoadMoreDays()
            }
        }
    }

    // Scroll-spy syncing the 7-day strip with the visible timeline day
    LaunchedEffect(listState, settings.dayTapMode, todayKey) {
        if (settings.dayTapMode != DayTapMode.PULAR) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            if (listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset < 80) {
                todayKey
            } else {
                val firstDay = info.visibleItemsInfo.firstOrNull { it.key.toString().startsWith("day:") }
                firstDay?.key?.toString()?.removePrefix("day:")
            }
        }.distinctUntilChanged().collect { detected ->
            if (detected != null) {
                visibleDayKey = detected
            }
        }
    }

    // Pending scroll jump when user taps a day in PULAR mode
    LaunchedEffect(pendingJumpKey, timeline) {
        val target = pendingJumpKey ?: return@LaunchedEffect
        if (target == todayKey) {
            listState.animateScrollToItem(0)
            pendingJumpKey = null
        } else {
            val idx = findTimelineDayIndex(
                targetKey = target,
                todayKey = todayKey,
                tomorrowKey = tomorrowKey,
                data = data,
                timeline = timeline
            )
            if (idx != null) {
                listState.animateScrollToItem(idx)
                pendingJumpKey = null
            }
        }
    }

    // Modo fim de semana com imagem de fundo (some dentro dos jogos, que têm o tabuleiro do tema).
    val weekendImage = rememberWeekendBg(if (weekend != null) settings.weekendBgStamp else 0L)
    val showWeekendImage = weekendImage != null && weekend != null && !blockGestures
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (showWeekendImage && weekendImage != null) Modifier.weekendBackdrop(weekendImage, pal, BgFrame(settings.weekendBgX, settings.weekendBgY, settings.weekendBgZoom))
                else Modifier.background(pal.backgroundBrush)
            )
            .pointerInput(settings.homeDoubleTap, weekend != null, blockGestures) {
                if (blockGestures) return@pointerInput
                detectTapGestures(
                    onDoubleTap = {
                        actions.onHomeGesture(settings.homeDoubleTap)
                    },
                    // No modo fim de semana segurar é do relógio (voltar à semana).
                    onLongPress = if (weekend != null) null else { _ ->
                        actions.onOpenSettings()
                    }
                )
            }
            .pointerInput(blockGestures) {
                if (blockGestures) return@pointerInput
                val threshold = 110f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val atTop = !listState.canScrollBackward
                    val atEnd = !listState.canScrollForward
                    var total = Offset.Zero
                    var done = false
                    var usedByChild = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Final)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        total += ch.position - ch.previousPosition
                        if (ch.isConsumed && kotlin.math.abs(total.x) > kotlin.math.abs(total.y)) usedByChild = true
                        if (!done) {
                            val st = gestureSettings
                            val ax = kotlin.math.abs(total.x)
                            val ay = kotlin.math.abs(total.y)
                            if (ay > ax * 1.2f) {
                                if (total.y < -threshold && atEnd && !listState.canScrollForward) {
                                    done = true; gestureActions.onHomeGesture(st.homeSwipeUp)
                                } else if (total.y > threshold && atTop && !listState.canScrollBackward) {
                                    done = true; gestureActions.onHomeGesture(st.homeSwipeDown)
                                }
                            } else if (!usedByChild && ax > threshold * 1.6f && ay < ax * 0.5f) {
                                done = true
                                gestureActions.onHomeGesture(if (total.x < 0) st.homeSwipeLeft else st.homeSwipeRight)
                            }
                        }
                        if (!ch.pressed) break
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        if (weekend == null) {
        // Header (Clock + Date/Weather + discreet Settings trigger)
        Box(
            modifier = Modifier.pointerInput(settings.homeSwipeDown) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragStart = { dy = 0f },
                    onVerticalDrag = { _, dragAmount -> dy += dragAmount },
                    onDragEnd = {
                        if (dy > 75f) actions.onHomeGesture(settings.homeSwipeDown)
                    }
                )
            }
        ) {
            if (pal.tema != Tema.CLASSICO) ThemedHeader(
                settings = settings,
                nowMs = data.nowMs,
                weather = data.weather,
                alarm = data.alarm,
                nextEvent = remember(data.events, data.nowMs / 60_000L) {
                    data.events.filter { !it.allDay && it.startMs > data.nowMs && it.startMs - data.nowMs < 24 * 3_600_000L }.minByOrNull { it.startMs }
                },
                pal = pal,
                onOpenClock = actions.onOpenClock,
                onToggleMonth = {
                    haptic(HapticKind.TICK)
                    monthExpanded = !monthExpanded
                },
                onOpenSettings = actions.onOpenSettings,
                onOpenWeekend = actions.onOpenWeekend,
                weekendOn = dev.javaijafoi.linha.data.Weekend.isActive(data.nowMs, settings),
                onOpenDiscover = if (settings.discoverButton) {
                    { actions.onHomeGesture(HomeGestureAction.DISCOVER) }
                } else null
            ) else HomeHeader(
                settings = settings,
                nowMs = data.nowMs,
                weather = data.weather,
                pal = pal,
                monthExpanded = monthExpanded,
                onOpenClock = actions.onOpenClock,
                onToggleMonth = {
                    haptic(HapticKind.TICK)
                    monthExpanded = !monthExpanded
                },
                onOpenSettings = actions.onOpenSettings,
                onOpenWeekend = actions.onOpenWeekend,
                weekendOn = dev.javaijafoi.linha.data.Weekend.isActive(data.nowMs, settings),
                onOpenDiscover = if (settings.discoverButton) {
                    { actions.onHomeGesture(HomeGestureAction.DISCOVER) }
                } else null
            )
        }

        // Top strip: 7-day agenda navigator (default), hourly weather, or hidden
        when (settings.topStripMode) {
            TopStripMode.DIAS -> {
                Spacer(Modifier.height(10.dp))
                AgendaDayStrip(
                    todayStartMs = todayStartMs,
                    activeDayKey = if (settings.dayTapMode == DayTapMode.FILTRAR) selectedDayKey else visibleDayKey,
                    eventDayKeys = timeline.eventDayKeys,
                    pal = pal,
                    weather = if (settings.weatherMode != WeatherMode.AVISOS) data.weather else null,
                    hapticsEnabled = settings.hapticsEnabled,
                    onSelectDay = { key, ms -> selectDay(key, ms) },
                    onToggleMonth = { monthExpanded = !monthExpanded }
                )
                if (settings.weatherMode != WeatherMode.AVISOS) {
                    DayHoursRow(
                        weather = data.weather,
                        dayKey = if (settings.dayTapMode == DayTapMode.FILTRAR) selectedDayKey else visibleDayKey,
                        nowMs = data.nowMs,
                        pal = pal
                    )
                }
            }
            TopStripMode.CLIMA -> {
                if (settings.weatherMode != WeatherMode.AVISOS && data.weather != null && data.weather.hours.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        data.weather.hours.forEach { hr ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = hr.hourLabel,
                                    color = pal.muted,
                                    fontFamily = pal.timeFont,
                                    fontSize = 11.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${hr.tempC}°",
                                    color = if (hr.isRain) pal.rain else pal.ink,
                                    fontFamily = pal.primaryFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
            TopStripMode.NENHUMA -> {}
        }

        ExpandableMonthCalendar(
            expanded = monthExpanded,
            todayStartMs = todayStartMs,
            viewYear = data.monthViewYear,
            viewMonth = data.monthViewMonth,
            selectedDayKey = selectedDayKey,
            eventDayKeys = timeline.eventDayKeys,
            pal = pal,
            hapticsEnabled = settings.hapticsEnabled,
            onPrevMonth = {
                val c = Calendar.getInstance().apply {
                    set(data.monthViewYear, data.monthViewMonth, 1)
                    add(Calendar.MONTH, -1)
                }
                actions.onViewMonthChanged(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
            },
            onNextMonth = {
                val c = Calendar.getInstance().apply {
                    set(data.monthViewYear, data.monthViewMonth, 1)
                    add(Calendar.MONTH, 1)
                }
                actions.onViewMonthChanged(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
            },
            onToday = { backToNow() },
            onSelectDay = { key, ms -> selectDay(key, ms) }
        )

        // Urgent alarm banner (next 60 minutes)
        val alarm = data.alarm
        if (alarm != null && alarm.triggerMs - data.nowMs in 1..(60 * 60_000L)) {
            val minLeft = ((alarm.triggerMs - data.nowMs) / 60_000L).coerceAtLeast(1)
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.accent.copy(alpha = 0.12f))
                    .border(1.dp, pal.accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                    .clickable { actions.onOpenClock() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = pal.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatHHmm(alarm.triggerMs),
                        color = pal.accent,
                        fontFamily = pal.timeFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "  ·  alarme em $minLeft min",
                        color = pal.muted,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("Relógio", color = pal.accent, fontSize = 11.5.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        val showBackToNow = listState.firstVisibleItemIndex > 1 ||
            visibleDayKey != todayKey ||
            (settings.dayTapMode == DayTapMode.FILTRAR && selectedDayKey != todayKey)

        // Timeline list + floating "↑ agora" pill
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalEdgeFade(enabled = settings.timelineEdgeFade)
            ) {
                if (settings.dayTapMode == DayTapMode.FILTRAR && selectedDayKey != todayKey) {
                    val selectedMs = parseDayKeyOrDefault(selectedDayKey, todayStartMs)
                    val offsetDays = ((selectedMs - todayStartMs) / 86_400_000L).toInt()
                    val dayEntries = buildSingleDayEntries(
                        dayKey = selectedDayKey,
                        nowMs = data.nowMs,
                        settings = settings,
                        events = data.events,
                        alarm = data.alarm
                    )
                    item(key = "filter:hdr") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = formatDaySectionHeader(selectedMs, offsetDays, if (settings.weatherMode != WeatherMode.AVISOS) data.weather else null),
                                color = pal.accent,
                                fontFamily = pal.timeFont,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(pal.accent.copy(alpha = 0.45f))
                            )
                        }
                    }
                    if (dayEntries.isEmpty()) {
                        item(key = "filter:empty") {
                            Text(
                                text = "Sem compromissos neste dia.",
                                color = pal.dim,
                                fontFamily = pal.primaryFont,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(dayEntries, key = { it.id }) { entry ->
                            TimelineEntryRow(
                                entry = entry,
                                style = settings.tlStyle,
                                padDp = settings.density.padDp,
                                pal = pal,
                                dimPast = false,
                                onClick = {
                                    when (entry.kind) {
                                        Kind.EVENT -> actions.onOpenCalendar(entry.event)
                                        Kind.ALARM -> actions.onOpenClock()
                                        else -> {}
                                    }
                                }
                            )
                        }
                    }
                } else {
                    if (data.updateVersion != null) {
                        item(key = "update") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.cardBg)
                                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable { actions.onOpenUpdate() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = data.updateProgress?.let { p ->
                                        "Baixando Linha ${data.updateVersion}… ${(p * 100).toInt()}%"
                                    } ?: "Linha ${data.updateVersion} disponível · toque para atualizar",
                                    color = pal.accent,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (!data.hasNotifAccess) {
                        item(key = "perm:notif") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.cardBg)
                                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable { actions.onOpenNotifPermission() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Toque aqui para ativar notificações na linha do tempo",
                                    color = pal.muted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (showPastBar(timeline)) {
                        item(key = "past:more") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (timeline.hiddenPastCount > 0) {
                                    val plural = if (timeline.hiddenPastCount > 1) "anteriores" else "anterior"
                                    val label = if (showHiddenPast) {
                                        "▴ ocultar ${timeline.hiddenPastCount} $plural"
                                    } else {
                                        "+${timeline.hiddenPastCount} $plural"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .pressSpringGesture()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (showHiddenPast) pal.cardBg else Color.Transparent)
                                            .border(1.dp, if (showHiddenPast) pal.line else Color.Transparent, RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptic(HapticKind.TICK)
                                                showHiddenPast = !showHiddenPast
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (showHiddenPast) pal.accent else pal.muted,
                                            fontFamily = pal.timeFont,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                if (timeline.allNotifs.size >= 2) {
                                    val n = timeline.allNotifs.size
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .pressSpringGesture()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (confirmClearAll) pal.accent.copy(alpha = 0.16f) else Color.Transparent)
                                            .border(1.dp, if (confirmClearAll) pal.accent else Color.Transparent, RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (confirmClearAll) {
                                                    haptic(HapticKind.CONFIRM)
                                                    confirmClearAll = false
                                                    showHiddenPast = false
                                                    expandedNotifId = null
                                                    actions.onClearAllNotifs(timeline.allNotifs)
                                                } else {
                                                    haptic(HapticKind.TICK)
                                                    confirmClearAll = true
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (confirmClearAll) "toque de novo p/ limpar $n" else "limpar tudo",
                                            color = if (confirmClearAll) pal.accent else pal.muted,
                                            fontFamily = pal.timeFont,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (timeline.hiddenPastCount > 0) {
                        if (showHiddenPast) {
                            items(timeline.hiddenPastEntries, key = { "old:${it.id}" }) { entry ->
                                val expanded = expandedNotifId == entry.id
                                Box(modifier = Modifier.animateItem()) {
                                    SwipeDismissWrapper(
                                        enabled = entry.notif != null,
                                        canDelete = entry.notif?.dismissible == true,
                                        rightDeletes = settings.swipeRightDeletes,
                                        pal = pal,
                                        haptic = haptic,
                                        onDelete = {
                                            entry.notifItems.forEach { actions.onDismissNotif(it) }
                                        },
                                        onArchive = {
                                            entry.notifItems.forEach { actions.onArchiveNotif(it) }
                                        }
                                    ) {
                                        Column {
                                            TimelineEntryRow(
                                                entry = entry,
                                                style = settings.tlStyle,
                                                padDp = settings.density.padDp,
                                                pal = pal,
                                                dimPast = !expanded,
                                                onClick = {
                                                    expandedNotifId = if (expanded) null else entry.id
                                                }
                                            )
                                            AnimatedVisibility(visible = expanded && entry.notif != null) {
                                                entry.notif?.let { notif ->
                                                    NotifExpandedActions(
                                                        notif = notif,
                                                        allItems = entry.notifItems,
                                                        pal = pal,
                                                        onOpen = {
                                                            dev.javaijafoi.linha.data.NotifStore.open(context, notif)
                                                            expandedNotifId = null
                                                        },
                                                        onReply = { act, replyText ->
                                                            actions.onReplyNotif(notif, act, replyText)
                                                            expandedNotifId = null
                                                        },
                                                        onMute = {
                                                            actions.onMuteApp(notif.packageName)
                                                            expandedNotifId = null
                                                        },
                                                        onDismiss = {
                                                            entry.notifItems.forEach { actions.onDismissNotif(it) }
                                                            expandedNotifId = null
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(timeline.pastEntries, key = { it.id }) { entry ->
                        val expanded = expandedNotifId == entry.id
                        Box(modifier = Modifier.animateItem()) {
                            SwipeDismissWrapper(
                                enabled = entry.notif != null,
                                canDelete = entry.notif?.dismissible == true,
                                rightDeletes = settings.swipeRightDeletes,
                                pal = pal,
                                haptic = haptic,
                                onDelete = {
                                    entry.notifItems.forEach { actions.onDismissNotif(it) }
                                },
                                onArchive = {
                                    entry.notifItems.forEach { actions.onArchiveNotif(it) }
                                }
                            ) {
                                Column {
                                    TimelineEntryRow(
                                        entry = entry,
                                        style = settings.tlStyle,
                                        padDp = settings.density.padDp,
                                        pal = pal,
                                        dimPast = !expanded,
                                        onClick = {
                                            expandedNotifId = if (expanded) null else entry.id
                                        }
                                    )
                                    AnimatedVisibility(visible = expanded && entry.notif != null) {
                                        entry.notif?.let { notif ->
                                            NotifExpandedActions(
                                                notif = notif,
                                                allItems = entry.notifItems,
                                                pal = pal,
                                                onOpen = {
                                                    dev.javaijafoi.linha.data.NotifStore.open(context, notif)
                                                    expandedNotifId = null
                                                },
                                                onReply = { act, replyText ->
                                                    actions.onReplyNotif(notif, act, replyText)
                                                    expandedNotifId = null
                                                },
                                                onMute = {
                                                    actions.onMuteApp(notif.packageName)
                                                    expandedNotifId = null
                                                },
                                                onDismiss = {
                                                    entry.notifItems.forEach { actions.onDismissNotif(it) }
                                                    expandedNotifId = null
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // "agora" divider
                    item(key = "now:line") {
                        if (pal.tema != Tema.CLASSICO) {
                            ThemedNowLine(pal, formatHHmm(data.nowMs))
                            return@item
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            if (settings.agoraPulse) {
                                val inf = rememberInfiniteTransition(label = "agoraPulse")
                                val pulseScale by inf.animateFloat(
                                    initialValue = 0.85f,
                                    targetValue = 1.28f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(2600),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "pulseScale"
                                )
                                val pulseAlpha by inf.animateFloat(
                                    initialValue = 0.55f,
                                    targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(2600),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "pulseAlpha"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .graphicsLayer {
                                            scaleX = pulseScale
                                            scaleY = pulseScale
                                            alpha = pulseAlpha
                                        }
                                        .clip(CircleShape)
                                        .background(pal.accent)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "agora",
                                color = pal.accent,
                                fontFamily = pal.timeFont,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(pal.accent.copy(alpha = 0.45f))
                            )
                        }
                    }

                    if (!data.hasCalendarPerm) {
                        item(key = "perm:cal") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.cardBg)
                                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable { actions.onOpenCalendarPermission() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Permitir acesso à agenda para ver seus compromissos",
                                    color = pal.muted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    item(key = "day:$todayKey") {
                        Spacer(Modifier.height(1.dp))
                    }

                    if (timeline.todayEntries.isEmpty()) {
                        item(key = "today:empty") {
                            Text(
                                text = "Nada mais hoje.",
                                color = pal.dim,
                                fontFamily = pal.primaryFont,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    } else {
                        items(timeline.todayEntries, key = { it.id }) { entry ->
                            TimelineEntryRow(
                                entry = entry,
                                style = settings.tlStyle,
                                padDp = settings.density.padDp,
                                pal = pal,
                                dimPast = false,
                                onClick = {
                                    when (entry.kind) {
                                        Kind.EVENT -> actions.onOpenCalendar(entry.event)
                                        Kind.ALARM -> actions.onOpenClock()
                                        else -> {}
                                    }
                                }
                            )
                        }
                    }

                    if (timeline.tomorrowEntries.isNotEmpty() || timeline.showTomorrowFull || pinnedDayKey == tomorrowKey) {
                        item(key = "day:$tomorrowKey") {
                            if (pal.tema != Tema.CLASSICO) ThemedDayHeader(timeline.tomorrowLabel, pal, 12)
                            else Text(
                                text = timeline.tomorrowLabel,
                                color = pal.dim,
                                fontFamily = pal.timeFont,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
                        }
                        if (timeline.tomorrowEntries.isEmpty()) {
                            item(key = "tomorrow:empty") {
                                Text(
                                    text = "Dia livre amanhã.",
                                    color = pal.dim,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        } else {
                            items(timeline.tomorrowEntries, key = { it.id }) { entry ->
                                TimelineEntryRow(
                                    entry = entry,
                                    style = settings.tlStyle,
                                    padDp = settings.density.padDp,
                                    pal = pal,
                                    dimPast = false,
                                    onClick = {
                                        when (entry.kind) {
                                            Kind.EVENT -> actions.onOpenCalendar(entry.event)
                                            Kind.ALARM -> actions.onOpenClock()
                                            else -> {}
                                        }
                                    }
                                )
                            }
                        }
                    }

                    timeline.futureDays.forEach { sec ->
                        item(key = "day:${sec.dayKey}") {
                            if (pal.tema != Tema.CLASSICO) ThemedDayHeader(sec.headerLabel, pal, 14)
                            else Text(
                                text = sec.headerLabel,
                                color = pal.dim,
                                fontFamily = pal.timeFont,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
                            )
                        }
                        if (sec.entries.isEmpty()) {
                            item(key = "empty:${sec.dayKey}") {
                                Text(
                                    text = "Sem compromissos neste dia.",
                                    color = pal.dim,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        } else {
                            items(sec.entries, key = { it.id }) { entry ->
                                TimelineEntryRow(
                                    entry = entry,
                                    style = settings.tlStyle,
                                    padDp = settings.density.padDp,
                                    pal = pal,
                                    dimPast = false,
                                    onClick = { actions.onOpenCalendar(entry.event) }
                                )
                            }
                        }
                    }

                    item(key = "scroll:footer") {
                        Text(
                            text = if (data.loadedDays >= data.maxDays) {
                                "fim dos próximos ${data.maxDays} dias"
                            } else {
                                "mostrando ${data.loadedDays} dias · role para carregar mais"
                            },
                            color = pal.dim,
                            fontFamily = pal.timeFont,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 28.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 10.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBackToNow,
                    enter = fadeIn(tween(180)) +
                        slideInVertically(spring(dampingRatio = 0.72f, stiffness = 450f)) { it / 2 } +
                        scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(140)) +
                        slideOutVertically { it / 2 } +
                        scaleOut(targetScale = 0.9f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .pressSpringGesture()
                            .clip(RoundedCornerShape(50))
                            .background(pal.surface)
                            .border(1.dp, pal.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .clickable { backToNow() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Voltar ao agora",
                            tint = pal.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "agora",
                            color = pal.accent,
                            fontFamily = pal.timeFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { weekend() }
        }

        if (weekend != null && settings.weekendFooter == dev.javaijafoi.linha.data.WeekendFooter.CANTO) {
            // Modo fim de semana, rodapé mínimo: só os ícones pequenininhos no canto e uma alça;
            // deslizar para cima (ou tocar na alça) abre a gaveta.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(settings.homeSwipeUp, blockGestures) {
                        if (blockGestures) return@pointerInput
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dy = 0f },
                            onVerticalDrag = { _, dragAmount -> dy += dragAmount },
                            onDragEnd = {
                                if (dy < -40f) actions.onHomeGesture(settings.homeSwipeUp)
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (data.dock.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            data.dock.take(5).forEach { item ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            when (item) {
                                                is DockEntry.App -> actions.onLaunchApp(item.app)
                                                is DockEntry.Person -> actions.onOpenContact(item.contact)
                                            }
                                        }
                                ) {
                                    when (item) {
                                        is DockEntry.Person -> ContactAvatar(item.contact, pal, 20.dp)
                                        is DockEntry.App -> AppIcon(item.app, pal, 20.dp, CircleShape)
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { actions.onOpenDrawer() }
                    ) {
                        Box(
                            Modifier
                                .width(34.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(pal.line)
                        )
                    }
                }
            }
        } else {
        // Rodapé ligado mas vazio: uma frase pequena para escolher os apps.
        if (settings.favMode != FavMode.NENHUM && data.dock.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "+ escolher apps do rodapé",
                color = pal.dim,
                fontFamily = pal.primaryFont,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { actions.onOpenSettings() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        // Rodapé com apps (o padrão é "5 ícones"; "Sem ícones" esconde de propósito)
        if (settings.favMode != FavMode.NENHUM && data.dock.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            when (settings.favMode) {
                FavMode.NOMES -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        data.dock.take(3).forEach { item ->
                            Text(
                                text = item.label,
                                color = pal.ink,
                                fontFamily = pal.primaryFont,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        when (item) {
                                            is DockEntry.App -> actions.onLaunchApp(item.app)
                                            is DockEntry.Person -> actions.onOpenContact(item.contact)
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                FavMode.ICONES -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        data.dock.take(5).forEach { item ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        when (item) {
                                            is DockEntry.App -> actions.onLaunchApp(item.app)
                                            is DockEntry.Person -> actions.onOpenContact(item.contact)
                                        }
                                    }
                            ) {
                                when (item) {
                                    is DockEntry.Person -> ContactAvatar(item.contact, pal, 30.dp)
                                    is DockEntry.App -> {
                                        AppIcon(item.app, pal, 30.dp, CircleShape)
                                    }
                                }
                            }
                        }
                    }
                }
                FavMode.NENHUM -> {}
            }
        }

        // Footer Search / Drawer trigger
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(settings.homeSwipeUp) {
                    var dy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f },
                        onVerticalDrag = { _, dragAmount -> dy += dragAmount },
                        onDragEnd = {
                            if (dy < -40f) actions.onHomeGesture(settings.homeSwipeUp)
                        }
                    )
                }
        ) {
            if (settings.searchBarMode == SearchBarMode.BARRA && pal.tema != Tema.CLASSICO) {
                ThemedSearchBar(pal) { actions.onOpenDrawer() }
            } else if (settings.searchBarMode == SearchBarMode.BARRA) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                        .clickable { actions.onOpenDrawer() }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.muted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Buscar app ou abrir gaveta",
                            color = pal.muted,
                            fontFamily = pal.primaryFont,
                            fontSize = 13.sp
                        )
                    }
                    Icon(Icons.Rounded.Apps, contentDescription = "Gaveta", tint = pal.dim, modifier = Modifier.size(16.dp))
                }
            } else {
                Text(
                    text = "deslize para cima para buscar · segure para ajustes",
                    color = pal.dim,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { actions.onOpenDrawer() }
                        .padding(vertical = 8.dp)
                )
            }
        }
        }
    }
}

@Composable
private fun HomeHeader(
    settings: LauncherSettings,
    nowMs: Long,
    weather: Weather?,
    pal: Pal,
    monthExpanded: Boolean,
    onOpenClock: () -> Unit,
    onToggleMonth: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWeekend: () -> Unit,
    weekendOn: Boolean,
    onOpenDiscover: (() -> Unit)? = null
) {
    val timeStr = formatHHmm(nowMs)
    val dateStr = formatShortDate(nowMs)
    val showWeatherInHeader = settings.weatherMode != WeatherMode.AVISOS && weather != null
    val chevron = if (monthExpanded) " ▴" else " ▾"
    val rightText = buildAnnotatedString {
        append(dateStr)
        append(chevron)
        if (showWeatherInHeader && weather != null) {
            append("\n")
            withStyle(SpanStyle(color = pal.ink, fontWeight = FontWeight.Medium)) {
                append("${weather.tempC}° ")
            }
            append(weather.desc)
            append("\n")
            withStyle(SpanStyle(color = pal.dim, fontSize = 10.5.sp)) {
                append(weather.cityLabel)
                // Previsão antiga (sem internet): mostra de quando é, para não enganar.
                if (weather.fetchedMs > 0L && nowMs - weather.fetchedMs > 60 * 60_000L) {
                    append(" · de ${formatHHmm(weather.fetchedMs)}")
                }
            }
        }
    }
    val clockWeight = when {
        pal.tema == Tema.GRADE -> FontWeight.Black
        pal.tema == Tema.RECREIO -> FontWeight.Bold
        pal.tema == Tema.CABINE -> FontWeight.Medium
        settings.clockSize == ClockSize.G -> FontWeight.Light
        pal.useLightSerifHeading -> FontWeight.Normal
        else -> FontWeight.Medium
    }

    val isStacked = settings.clockPos == ClockPos.CENTRO || settings.clockSize == ClockSize.G

    if (isStacked) {
        val hAlign = if (settings.clockPos == ClockPos.CENTRO) Alignment.CenterHorizontally else Alignment.Start
        val txtAlign = if (settings.clockPos == ClockPos.CENTRO) TextAlign.Center else TextAlign.Start
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = hAlign,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = timeStr,
                    color = pal.ink,
                    fontFamily = pal.primaryFont,
                    fontSize = (if (pal.tema == Tema.GRADE && settings.clockSize == ClockSize.G) 118 else settings.clockSize.sp).sp,
                    fontWeight = clockWeight,
                    letterSpacing = if (pal.tema == Tema.GRADE) (-6).sp else if (settings.clockSize == ClockSize.G) (-2).sp else (-0.5).sp,
                    modifier = Modifier.clickable { onOpenClock() }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = rightText,
                    color = pal.muted,
                    fontFamily = pal.primaryFont,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = txtAlign,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleMonth() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (onOpenDiscover != null) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = "Google Discover",
                        tint = pal.dim.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onOpenDiscover() }
                    )
                }
                WeekendSwitch(weekendOn, pal, 20.dp, onOpenWeekend)
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Ajustes",
                    tint = pal.dim.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onOpenSettings() }
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = timeStr,
                color = pal.ink,
                fontFamily = pal.primaryFont,
                fontSize = settings.clockSize.sp.sp,
                fontWeight = clockWeight,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.clickable { onOpenClock() }
            )
            // weight no Row de fora e no texto: com fonte larga (Cabine/Mono) o texto quebra
            // em vez de empurrar o fim de semana e a engrenagem para fora da tela.
            Row(
                modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = rightText,
                    color = pal.muted,
                    fontFamily = pal.primaryFont,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleMonth() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
                if (onOpenDiscover != null) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = "Google Discover",
                        tint = pal.dim.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                            .clickable { onOpenDiscover() }
                    )
                }
                WeekendSwitch(weekendOn, pal, 18.dp, onOpenWeekend, Modifier.padding(top = 2.dp))
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Ajustes",
                    tint = pal.dim.copy(alpha = 0.7f),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                        .clickable { onOpenSettings() }
                )
            }
        }
    }
}

/** Switch pequeno do modo fim de semana no topo da home: sofá + chave liga/desliga. */
@Composable
private fun WeekendSwitch(
    on: Boolean,
    pal: Pal,
    iconSize: androidx.compose.ui.unit.Dp,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val knob by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, label = "fdsKnob")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle() }
            .padding(horizontal = 2.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Weekend,
            contentDescription = if (on) "Modo fim de semana ligado" else "Modo fim de semana desligado",
            tint = if (on) pal.accent else pal.dim.copy(alpha = 0.7f),
            modifier = Modifier.size(iconSize)
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (on) pal.accent.copy(alpha = 0.85f) else pal.line)
        ) {
            Box(
                Modifier
                    .padding(2.dp)
                    .offset(x = 10.dp * knob)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (on) pal.onAccent else pal.muted)
            )
        }
    }
}

private fun findTimelineDayIndex(
    targetKey: String,
    todayKey: String,
    tomorrowKey: String,
    data: HomeData,
    timeline: TimelineModel
): Int? {
    var idx = 0
    if (data.updateVersion != null) idx++
    if (!data.hasNotifAccess) idx++
    if (showPastBar(timeline)) idx++
    idx += timeline.pastEntries.size
    idx++ // "now:line"
    if (!data.hasCalendarPerm) idx++

    if (targetKey == todayKey) return idx
    idx++ // "day:$todayKey"
    idx += maxOf(1, timeline.todayEntries.size)

    val hasTomorrow = timeline.tomorrowEntries.isNotEmpty() || timeline.showTomorrowFull
    if (targetKey == tomorrowKey && hasTomorrow) return idx
    if (hasTomorrow) {
        idx++ // "day:$tomorrowKey"
        idx += maxOf(1, timeline.tomorrowEntries.size)
    }

    for (sec in timeline.futureDays) {
        if (sec.dayKey >= targetKey) return idx
        idx++ // "day:${sec.dayKey}"
        idx += maxOf(1, sec.entries.size)
    }
    return null
}

/**
 * Deslizar uma notificação: um lado apaga (some também da barra do celular), o outro arquiva
 * (some só do Linha). Qual lado faz o quê vem dos Ajustes. Notificação que não dá para apagar
 * (serviço fixo) arquiva nos dois lados.
 */
@Composable
private fun SwipeDismissWrapper(
    enabled: Boolean,
    canDelete: Boolean,
    rightDeletes: Boolean,
    pal: Pal,
    haptic: (HapticKind) -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }
    val threshold = 110f

    fun actionFor(dx: Float): Boolean /* true = apagar */ {
        val towardRight = dx > 0f
        val deletes = if (rightDeletes) towardRight else !towardRight
        return deletes && canDelete
    }

    Box(
        modifier = if (enabled) {
            Modifier.pointerInput(canDelete, rightDeletes) {
                detectHorizontalDragGestures(
                    onDragStart = { crossedThreshold = false },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = offsetX.value + dragAmount
                        scope.launch { offsetX.snapTo(next) }
                        val nowCrossed = kotlin.math.abs(next) >= threshold
                        if (nowCrossed != crossedThreshold) {
                            crossedThreshold = nowCrossed
                            if (nowCrossed) haptic(HapticKind.TICK)
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val dx = offsetX.value
                            if (kotlin.math.abs(dx) >= threshold) {
                                haptic(HapticKind.CONFIRM)
                                offsetX.animateTo(if (dx > 0) 420f else -420f, tween(160))
                                if (actionFor(dx)) onDelete() else onArchive()
                            } else {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                            }
                            crossedThreshold = false
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f))
                            crossedThreshold = false
                        }
                    }
                )
            }
        } else {
            Modifier
        }
    ) {
        val dx = offsetX.value
        val progress = (kotlin.math.abs(dx) / threshold).coerceIn(0f, 1f)
        if (enabled && progress > 0.02f) {
            Box(
                // O rótulo aparece no lado que a linha vai descobrindo.
                contentAlignment = if (dx > 0) Alignment.CenterStart else Alignment.CenterEnd,
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .alpha(progress)
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            1.dp,
                            if (crossedThreshold) pal.accent else pal.line,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (actionFor(dx)) "apagar" else "arquivar",
                        color = if (crossedThreshold) pal.accent else pal.muted,
                        fontFamily = pal.timeFont,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
        Box(
            modifier = Modifier.graphicsLayer {
                translationX = offsetX.value
                alpha = (1f - (kotlin.math.abs(offsetX.value) / 280f)).coerceIn(0.35f, 1f)
            }
        ) {
            content()
        }
    }
}

@Composable
private fun TimelineEntryRow(
    entry: Entry,
    style: TlStyle,
    padDp: Int,
    pal: Pal,
    dimPast: Boolean,
    onClick: () -> Unit
) {
    val rowAlpha = if (dimPast) 0.58f else 1f
    val titleColor = if (entry.kind == Kind.WEATHER) pal.rain else pal.ink

    if (pal.kindCards) {
        // Recreio: cartão cheio, uma cor por tipo, texto sempre escuro por cima.
        val fill = when (entry.kind) {
            Kind.EVENT -> pal.cardEvent
            Kind.NOTIF -> pal.cardNotif
            Kind.WEATHER -> pal.cardWeather
            Kind.ALARM -> pal.cardAlarm
        }
        val cardPal = pal.copy(ink = pal.onCard, muted = pal.onCard.copy(alpha = 0.78f), rain = pal.onCard, chip = pal.onCard.copy(alpha = 0.14f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .alpha(if (dimPast) 0.78f else 1f)
                .clip(RoundedCornerShape(pal.corner))
                .background(fill)
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = (padDp + 5).dp)
        ) {
            Text(
                text = entry.timeLabel,
                color = pal.onCard,
                fontFamily = pal.timeFont,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 54.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                EntryTitleRow(entry, pal.onCard, cardPal)
                if (entry.subtitle.isNotBlank()) {
                    Text(
                        text = entry.subtitle,
                        color = cardPal.muted,
                        fontFamily = pal.primaryFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }
    val timeW = if (pal.timeBold) FontWeight.Bold else FontWeight.Normal
    val timeLabel = if (pal.tema == Tema.CABINE) {
        val tag = when (entry.kind) { Kind.NOTIF -> "MSG"; Kind.EVENT -> "AGD"; Kind.WEATHER -> "WX"; Kind.ALARM -> "ALM" }
        pal.t(entry.timeLabel) + "  " + tag
    } else pal.t(entry.timeLabel)

    when (style) {
        TlStyle.LINHA -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .alpha(rowAlpha)
                    .clickable { onClick() }
            ) {
                // Rail + dot
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(pal.line)
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = (padDp + 4).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (entry.isNow) pal.accent else pal.bgTop)
                            .border(
                                width = 1.5.dp,
                                color = if (entry.isNow) pal.accent else pal.dim,
                                shape = CircleShape
                            )
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f).padding(vertical = padDp.dp)) {
                    Text(
                        text = timeLabel,
                        color = if (entry.isNow) pal.accent else pal.muted,
                        fontFamily = pal.timeFont,
                        fontSize = pal.timeSp.sp,
                        fontWeight = timeW
                    )
                    Spacer(Modifier.height(2.dp))
                    EntryTitleRow(entry, titleColor, pal)
                    if (entry.subtitle.isNotBlank()) {
                        Text(
                            text = entry.subtitle,
                            color = pal.muted,
                            fontFamily = pal.primaryFont,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        TlStyle.LIMPO -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (pal.tema == Tema.PAPEL) Modifier.drawBehind {
                            drawLine(pal.line, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx())
                        } else Modifier
                    )
                    .alpha(rowAlpha)
                    .clickable { onClick() }
                    .padding(vertical = padDp.dp)
            ) {
                Text(
                    text = timeLabel,
                    color = if (entry.isNow) pal.accent else if (pal.tema == Tema.GRADE && !dimPast) pal.ink else pal.muted,
                    fontFamily = pal.timeFont,
                    fontSize = (pal.timeSp + 0.5f).sp,
                    fontWeight = timeW,
                    modifier = Modifier.width(if (pal.timeSp > 14f) 74.dp else if (pal.timeSp > 11f) 58.dp else 50.dp).padding(top = 2.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    EntryTitleRow(entry, titleColor, pal)
                    if (entry.subtitle.isNotBlank()) {
                        Text(
                            text = entry.subtitle,
                            color = pal.muted,
                            fontFamily = pal.primaryFont,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        TlStyle.CARTOES -> {
            val borderCol = if (entry.isNow) pal.accent.copy(alpha = 0.65f) else Color.Transparent
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .alpha(rowAlpha)
                    .clip(RoundedCornerShape(pal.corner))
                    .background(pal.cardBg)
                    .border(1.dp, if (pal.tema == Tema.CABINE && !entry.isNow) pal.line else borderCol, RoundedCornerShape(pal.corner))
                    .clickable { onClick() }
                    .padding(horizontal = 12.dp, vertical = (padDp + 2).dp)
            ) {
                Text(
                    text = timeLabel,
                    color = if (entry.isNow) pal.accent else pal.muted,
                    fontFamily = pal.timeFont,
                    fontSize = pal.timeSp.sp,
                    fontWeight = timeW
                )
                Spacer(Modifier.height(2.dp))
                EntryTitleRow(entry, titleColor, pal)
                if (entry.subtitle.isNotBlank()) {
                    Text(
                        text = entry.subtitle,
                        color = pal.muted,
                        fontFamily = pal.primaryFont,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Linha do "agora" no jeito de cada tema. */
@Composable
private fun ThemedNowLine(pal: Pal, time: String) {
    when (pal.tema) {
        Tema.GRADE -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                // A lista corta o que passa da margem: o bloco fica dentro dela, com respiro.
                .background(pal.accent)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text("Agora", color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 17.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(74.dp))
            Text(time, color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Tema.RECREIO -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(pal.accent).padding(horizontal = 12.dp, vertical = 4.dp)
            ) { Text("agora", color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(pal.accent.copy(alpha = 0.7f)))
        }
        Tema.CABINE -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("▶ AGORA $time", color = pal.accent, fontFamily = pal.timeFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(2.dp).background(pal.accent))
        }
        else -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("AGORA", color = pal.accent, fontFamily = pal.primaryFont, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.8.sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(2.dp).background(pal.accent))
        }
    }
}

@Composable
private fun EntryTitleRow(entry: Entry, titleColor: Color, pal: Pal) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = entry.title,
            color = titleColor,
            fontFamily = pal.primaryFont,
            fontSize = pal.titleSp.sp,
            lineHeight = (pal.titleSp * 1.3f).sp,
            fontWeight = FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (entry.count > 1) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pal.chip)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text("${entry.count}", color = pal.ink, fontSize = 10.sp)
            }
        }
        // Reunião com link: botão "Entrar" de 10 min antes até o fim.
        val ev = entry.event
        val url = ev?.meetingUrl
        val now = System.currentTimeMillis()
        if (ev != null && url != null && now >= ev.startMs - 10 * 60_000L && now < ev.endMs) {
            val ctx = LocalContext.current
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(pal.accent)
                    .clickable {
                        try {
                            ctx.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Throwable) {
                        }
                    }
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text("Entrar", color = pal.onAccent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NotifExpandedActions(
    notif: NotifItem,
    allItems: List<NotifItem>,
    pal: Pal,
    onOpen: () -> Unit,
    onReply: (NotifAction, String) -> Unit,
    onMute: () -> Unit,
    onDismiss: () -> Unit
) {
    val replyAction = notif.actions.firstOrNull { it.remoteInput != null }
    var replyText by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardBg)
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        if (allItems.size > 1) {
            allItems.takeLast(4).forEach { sub ->
                Text(
                    text = "• ${sub.text}",
                    color = pal.muted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (replyAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (replyText.isEmpty()) {
                        Text("Responder...", color = pal.dim, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = pal.ink, fontSize = 13.sp, fontFamily = pal.primaryFont),
                        cursorBrush = SolidColor(pal.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (replyText.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Enviar",
                        tint = pal.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onReply(replyAction, replyText.trim()) }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionPill("Abrir", pal.ink, pal, onOpen)
            ActionPill("Silenciar", pal.muted, pal, onMute)
            if (notif.dismissible) {
                ActionPill("Dispensar", pal.muted, pal, onDismiss)
            }
        }
    }
}

@Composable
private fun ActionPill(label: String, textColor: Color, pal: Pal, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, pal.line, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Temas: peças da home desenhadas como nos mockups ----------

private val ptBrTema = java.util.Locale("pt", "BR")

private fun fmt(p: String, ms: Long) = java.text.SimpleDateFormat(p, ptBrTema).format(java.util.Date(ms)).replace(".", "")

/** Ícones discretos do topo (Discover, fim de semana, Ajustes), iguais em todos os temas. */
@Composable
private fun ThemedHeaderIcons(
    pal: Pal,
    weekendOn: Boolean,
    onOpenWeekend: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDiscover: (() -> Unit)?
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onOpenDiscover != null) {
            Icon(
                Icons.Rounded.Explore, contentDescription = "Google Discover", tint = pal.dim,
                modifier = Modifier.size(19.dp).clickable { onOpenDiscover() }
            )
        }
        WeekendSwitch(weekendOn, pal, 19.dp, onOpenWeekend)
        Icon(
            Icons.Rounded.Settings, contentDescription = "Ajustes", tint = pal.dim,
            modifier = Modifier.size(19.dp).clickable { onOpenSettings() }
        )
    }
}

/** "T−36 MIN", "T−2H10" — quanto falta para o próximo compromisso (Cabine). */
private fun tMinus(nowMs: Long, startMs: Long): String {
    val min = ((startMs - nowMs) / 60_000L).coerceAtLeast(0)
    return if (min < 60) "T−$min MIN" else "T−${min / 60}H${"%02d".format(min % 60)}"
}

@Composable
private fun ThemedHeader(
    settings: LauncherSettings,
    nowMs: Long,
    weather: Weather?,
    alarm: AlarmInfo?,
    nextEvent: CalEvent?,
    pal: Pal,
    onOpenClock: () -> Unit,
    onToggleMonth: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWeekend: () -> Unit,
    weekendOn: Boolean,
    onOpenDiscover: (() -> Unit)?
) {
    val showWx = settings.weatherMode != WeatherMode.AVISOS && weather != null
    val icons = @Composable { ThemedHeaderIcons(pal, weekendOn, onOpenWeekend, onOpenSettings, onOpenDiscover) }
    val time = formatHHmm(nowMs)
    when (pal.tema) {
        // Marta: cabeçalho de jornal, fio duplo, relógio em serifa e o tempo como nota ao lado.
        Tema.PAPEL -> Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fmt("EEEE, d 'de' MMMM", nowMs).uppercase(ptBrTema), color = pal.muted, fontFamily = pal.primaryFont,
                    fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.4.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clickable { onToggleMonth() }
                )
                icons()
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(pal.ink))
            Spacer(Modifier.height(2.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.ink))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    time, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 80.sp, lineHeight = 80.sp,
                    fontWeight = FontWeight.Normal, letterSpacing = (-1.5).sp,
                    modifier = Modifier.clickable { onOpenClock() }
                )
                Spacer(Modifier.weight(1f))
                if (showWx && weather != null) {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 8.dp).clickable { onToggleMonth() }) {
                        Text("${weather.tempC}°", color = pal.ink, fontFamily = pal.primaryFont, fontSize = 30.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "${weather.desc}, mín. ${weather.minC}°", color = pal.muted, fontFamily = pal.primaryFont,
                            fontSize = 14.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, maxLines = 1
                        )
                        Text(weather.cityLabel, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.ink))
        }

        // Kenji: painel de instrumentos. Relógio em caixa, contagem para o próximo, três mostradores.
        Tema.CABINE -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fmt("EEE d MMM", nowMs).uppercase(ptBrTema) + (if (showWx && weather != null) "  ·  " + weather.cityLabel.substringBefore(" · ").uppercase(ptBrTema) else ""),
                    color = pal.muted, fontFamily = pal.primaryFont, fontSize = 12.sp, letterSpacing = 0.6.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).clickable { onToggleMonth() }
                )
                icons()
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().border(1.dp, pal.line).clickable { onOpenClock() }.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("HORA LOCAL", color = pal.muted, fontFamily = pal.primaryFont, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(time, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 50.sp, lineHeight = 54.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.5).sp)
                }
                if (nextEvent != null) {
                    Column(
                        Modifier.width(132.dp).fillMaxHeight().border(1.dp, pal.accent).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("PRÓXIMO", color = pal.accent, fontFamily = pal.primaryFont, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text(tMinus(nowMs, nextEvent.startMs), color = pal.accent, fontFamily = pal.primaryFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            formatHHmm(nextEvent.startMs) + " " + nextEvent.title.uppercase(ptBrTema), color = pal.ink, fontFamily = pal.primaryFont,
                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                @Composable
                fun Gauge(label: String, value: String, color: Color, hot: Boolean, onClick: () -> Unit) {
                    Column(
                        Modifier.weight(1f).border(1.dp, if (hot) pal.accent else pal.line).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = if (hot) pal.accent else pal.muted, fontFamily = pal.primaryFont, fontSize = 9.5.sp, letterSpacing = 0.8.sp, maxLines = 1)
                        Text(value, color = color, fontFamily = pal.primaryFont, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Gauge("TEMPO", if (weather != null) "${weather.tempC}° ${weather.desc.uppercase(ptBrTema)}" else "--", pal.ink, false, onToggleMonth)
                Gauge("ALARME", if (alarm != null) "● " + formatHHmm(alarm.triggerMs) else "DESL.", if (alarm != null) Color(0xFF7BE08F) else pal.muted, false, onOpenClock)
                val rain = weather?.rainAlertEpochMs
                if (rain != null) Gauge("CHUVA", fmt("HH'H'", rain), pal.accent, true, onToggleMonth)
                else Gauge("MÁX/MÍN", if (weather != null) "${weather.maxC}°/${weather.minC}°" else "--", pal.ink, false, onToggleMonth)
            }
        }

        // Bia: relógio gordo, data numa pílula e o tempo num selo redondo meio torto.
        Tema.RECREIO -> Box(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        time, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 72.sp, lineHeight = 72.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-2).sp, modifier = Modifier.clickable { onOpenClock() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(pal.ink).clickable { onToggleMonth() }.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) { Text(fmt("EEEE, d MMM", nowMs), color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
                if (showWx && weather != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer { rotationZ = -6f }
                            .clip(CircleShape)
                            .background(pal.cardWeather)
                            .clickable { onToggleMonth() }
                    ) {
                        Text("${weather.tempC}°", color = pal.onCard, fontFamily = pal.primaryFont, fontSize = 26.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                        Text(weather.desc, color = pal.onCard, fontFamily = pal.primaryFont, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd)) { icons() }
        }

        // Ingrid: duas notas em negrito no alto e o relógio gigante ocupando a largura.
        else -> Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (fmt("EEE", nowMs) + " " + java.text.SimpleDateFormat("d.MM", ptBrTema).format(java.util.Date(nowMs))).replaceFirstChar { it.uppercase() }, color = pal.ink, fontFamily = pal.primaryFont,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onToggleMonth() }
                )
                Spacer(Modifier.weight(1f))
                if (showWx && weather != null) {
                    Text(
                        "${weather.tempC}° ${weather.desc.replaceFirstChar { it.uppercase() }}", color = pal.ink, fontFamily = pal.primaryFont,
                        fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(end = 12.dp).clickable { onToggleMonth() }
                    )
                }
                icons()
            }
            Text(
                time, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 116.sp, lineHeight = 108.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-6).sp, maxLines = 1, softWrap = false,
                modifier = Modifier.offset(x = (-5).dp).clickable { onOpenClock() }
            )
        }
    }
}

/** Cabeçalho de cada dia na linha do tempo. A primeira parte vai grande; o resto (data, tempo) vem miúdo. */
@Composable
private fun ThemedDayHeader(label: String, pal: Pal, topPad: Int) {
    val parts = label.split(" · ")
    val head = parts.first().replaceFirstChar { it.uppercase() }
    val rest = parts.drop(1).joinToString(" · ")
    when (pal.tema) {
        Tema.PAPEL -> Column(Modifier.fillMaxWidth().padding(top = (topPad + 6).dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(head, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).height(1.dp).background(pal.ink))
            }
            if (rest.isNotEmpty()) Text(rest, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
        }
        Tema.CABINE -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = (topPad + 2).dp, bottom = 4.dp)) {
            Text(label.uppercase(ptBrTema), color = pal.muted, fontFamily = pal.primaryFont, fontSize = 10.5.sp, letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.Canvas(Modifier.weight(1f).height(1.dp)) {
                drawLine(
                    pal.line, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
            }
        }
        Tema.RECREIO -> Text(
            label.lowercase(ptBrTema), color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = (topPad + 4).dp, bottom = 4.dp)
        )
        else -> Column(Modifier.fillMaxWidth().padding(top = (topPad + 12).dp, bottom = 6.dp)) {
            Text(head, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            if (rest.isNotEmpty()) Text(rest, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Barra de busca do rodapé no jeito de cada tema. */
@Composable
private fun ThemedSearchBar(pal: Pal, onClick: () -> Unit) {
    when (pal.tema) {
        Tema.PAPEL -> Column(Modifier.fillMaxWidth().clickable { onClick() }) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(pal.ink))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Procurar apps, contatos…", color = pal.muted, fontFamily = pal.primaryFont, fontSize = 17.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            }
        }
        Tema.CABINE -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().border(1.dp, pal.accent).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Text(">", color = pal.accent, fontFamily = pal.primaryFont, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("BUSCAR_", color = pal.muted, fontFamily = pal.primaryFont, fontSize = 15.sp)
        }
        Tema.RECREIO -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(50)).background(pal.ink).clickable { onClick() }.padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.onAccent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("buscar…", color = pal.onAccent, fontFamily = pal.primaryFont, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        else -> Column(Modifier.fillMaxWidth().clickable { onClick() }) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(pal.ink))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
                Text("Buscar", color = pal.ink, fontFamily = pal.primaryFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Barra acima das notificações: "+N anteriores" e/ou "limpar tudo". */
internal fun showPastBar(t: TimelineModel): Boolean = t.hiddenPastCount > 0 || t.allNotifs.size >= 2
