package dev.javaijafoi.linha.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val WEEK_SHORT = arrayOf("DOM", "SEG", "TER", "QUA", "QUI", "SEX", "SAB")
private val WEEK_LETTERS = arrayOf("D", "S", "T", "Q", "Q", "S", "S")
private val ptBr = Locale("pt", "BR")

@Composable
fun AgendaDayStrip(
    todayStartMs: Long,
    activeDayKey: String,
    eventDayKeys: Set<String>,
    pal: Pal,
    weather: dev.javaijafoi.linha.data.Weather? = null,
    hapticsEnabled: Boolean = true,
    onSelectDay: (dayKey: String, dayStartMs: Long) -> Unit,
    onToggleMonth: () -> Unit
) {
    val haptic = rememberHaptic(hapticsEnabled)
    val days = remember(todayStartMs, activeDayKey) {
        val anchorMs = parseDayKeyOrDefault(activeDayKey, todayStartMs)
        val diffDays = ((anchorMs - todayStartMs) / 86_400_000L).toInt().coerceAtLeast(0)
        val startOffset = (diffDays - 1).coerceAtLeast(0)
        val cal = Calendar.getInstance().apply {
            timeInMillis = todayStartMs
            add(Calendar.DAY_OF_YEAR, startOffset)
        }
        buildList(7) {
            repeat(7) {
                val ms = cal.timeInMillis
                add(
                    Triple(
                        dayKeyFor(ms),
                        ms,
                        WEEK_SHORT[cal.get(Calendar.DAY_OF_WEEK) - 1] to cal.get(Calendar.DAY_OF_MONTH)
                    )
                )
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    val todayKey = remember(todayStartMs) { dayKeyFor(todayStartMs) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .pointerInput(todayStartMs, activeDayKey) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dx += dragAmount
                        },
                        onDragEnd = {
                            val step = when {
                                dx < -55f -> 7
                                dx > 55f -> -7
                                else -> 0
                            }
                            if (step != 0) {
                                val anchorMs = parseDayKeyOrDefault(activeDayKey, todayStartMs)
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = anchorMs
                                    add(Calendar.DAY_OF_YEAR, step)
                                }
                                val targetMs = cal.timeInMillis.coerceAtLeast(todayStartMs)
                                haptic(HapticKind.TICK)
                                onSelectDay(dayKeyFor(targetMs), targetMs)
                            }
                        }
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            days.forEach { (key, ms, labelPair) ->
                val (wd, dayNum) = labelPair
                val isActive = key == activeDayKey
                val isToday = key == todayKey
                val hasEvents = key in eventDayKeys

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .pressSpringGesture()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isActive) Color.White.copy(alpha = 0.09f) else Color.Transparent)
                        .clickable {
                            haptic(HapticKind.TICK)
                            onSelectDay(key, ms)
                        }
                        .padding(vertical = 5.dp)
                ) {
                    Text(
                        text = wd,
                        color = if (isActive) pal.accent else pal.dim,
                        fontFamily = pal.timeFont,
                        fontSize = 9.5.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dayNum.toString(),
                        color = when {
                            isActive -> pal.ink
                            isToday -> pal.ink.copy(alpha = 0.85f)
                            else -> pal.muted
                        },
                        fontFamily = pal.primaryFont,
                        fontSize = 13.sp,
                        fontWeight = if (isActive || isToday) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    hasEvents && isActive -> pal.accent
                                    hasEvents -> pal.muted.copy(alpha = 0.7f)
                                    else -> Color.Transparent
                                }
                            )
                    )
                    // Previsão do dia (máxima), azul quando há chuva provável.
                    val wx = weather?.dayFor(key)
                    if (weather != null && weather.days.isNotEmpty()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = wx?.let { "${it.maxC}°" + if (it.isRain) RAIN_MARK else "" } ?: " ",
                            color = pal.dim,
                            fontFamily = pal.timeFont,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .pressSpringGesture()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    haptic(HapticKind.TICK)
                    onToggleMonth()
                }
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Expandir mês",
                tint = pal.muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun ExpandableMonthCalendar(
    expanded: Boolean,
    todayStartMs: Long,
    viewYear: Int,
    viewMonth: Int,
    selectedDayKey: String,
    eventDayKeys: Set<String>,
    pal: Pal,
    hapticsEnabled: Boolean = true,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onSelectDay: (dayKey: String, dayStartMs: Long) -> Unit
) {
    val haptic = rememberHaptic(hapticsEnabled)
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        val todayKey = remember(todayStartMs) { dayKeyFor(todayStartMs) }
        val monthOrdinal = viewYear * 12 + viewMonth

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF111215))
                .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                .pointerInput(viewYear, viewMonth) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dx += dragAmount
                        },
                        onDragEnd = {
                            when {
                                dx < -60f -> {
                                    haptic(HapticKind.TICK)
                                    onNextMonth()
                                }
                                dx > 60f -> {
                                    haptic(HapticKind.TICK)
                                    onPrevMonth()
                                }
                            }
                        }
                    )
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val monthTitle = remember(viewYear, viewMonth) {
                val c = Calendar.getInstance().apply { set(viewYear, viewMonth, 1) }
                SimpleDateFormat("MMMM yyyy", ptBr).format(c.time)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Mês anterior",
                        tint = pal.muted,
                        modifier = Modifier
                            .size(26.dp)
                            .pressSpringGesture()
                            .clip(CircleShape)
                            .clickable {
                                haptic(HapticKind.TICK)
                                onPrevMonth()
                            }
                            .padding(3.dp)
                    )
                    Text(
                        text = monthTitle,
                        color = pal.ink,
                        fontFamily = pal.primaryFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Próximo mês",
                        tint = pal.muted,
                        modifier = Modifier
                            .size(26.dp)
                            .pressSpringGesture()
                            .clip(CircleShape)
                            .clickable {
                                haptic(HapticKind.TICK)
                                onNextMonth()
                            }
                            .padding(3.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .pressSpringGesture()
                        .clip(RoundedCornerShape(7.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(7.dp))
                        .clickable {
                            haptic(HapticKind.CONFIRM)
                            onToday()
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "hoje",
                        color = pal.muted,
                        fontFamily = pal.timeFont,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEK_LETTERS.forEach { l ->
                    Text(
                        text = l,
                        color = pal.dim,
                        fontFamily = pal.timeFont,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            AnimatedContent(
                targetState = monthOrdinal,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val enter = slideInHorizontally(tween(210)) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(tween(190))
                    val exit = slideOutHorizontally(tween(190)) { w -> if (forward) -w / 3 else w / 3 } + fadeOut(tween(150))
                    enter togetherWith exit
                },
                label = "monthGridSlide"
            ) { ordinal ->
                val y = ordinal / 12
                val m = ordinal % 12
                val cells = remember(y, m) {
                    val cal = Calendar.getInstance().apply {
                        set(y, m, 1, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                    val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val list = ArrayList<Pair<Int, Long>?>(leadingBlanks + maxDays)
                    repeat(leadingBlanks) { list.add(null) }
                    for (d in 1..maxDays) {
                        cal.set(Calendar.DAY_OF_MONTH, d)
                        list.add(d to cal.timeInMillis)
                    }
                    while (list.size % 7 != 0) list.add(null)
                    list.chunked(7)
                }

                Column {
                    cells.forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { cell ->
                                if (cell == null) {
                                    Spacer(Modifier.weight(1f).height(30.dp))
                                } else {
                                    val (dayNum, ms) = cell
                                    val key = dayKeyFor(ms)
                                    val isSelected = key == selectedDayKey
                                    val isToday = key == todayKey
                                    val isPast = ms < todayStartMs
                                    val hasEv = key in eventDayKeys

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .pressSpringGesture()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) pal.accent else Color.Transparent)
                                            .then(
                                                if (!isSelected && isToday) {
                                                    Modifier.border(1.dp, pal.accent, RoundedCornerShape(8.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .alpha(if (isPast && !isSelected) 0.45f else 1f)
                                            .clickable {
                                                haptic(HapticKind.TICK)
                                                onSelectDay(key, ms)
                                            }
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            color = if (isSelected) Color.Black else pal.ink,
                                            fontFamily = pal.primaryFont,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                            lineHeight = 12.sp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(3.5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        hasEv && isSelected -> Color.Black
                                                        hasEv -> pal.accent
                                                        else -> Color.Transparent
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun parseDayKeyOrDefault(key: String, fallbackMs: Long): Long {
    val parts = key.split('-')
    if (parts.size != 3) return fallbackMs
    val y = parts[0].toIntOrNull() ?: return fallbackMs
    val m = parts[1].toIntOrNull() ?: return fallbackMs
    val d = parts[2].toIntOrNull() ?: return fallbackMs
    return startOfDayMs(y, m - 1, d)
}


/** Guarda-chuva como letra (não emoji), na cor do texto. */
const val RAIN_MARK = "\u2602\uFE0E"

/**
 * Clima por hora do dia escolhido na faixa de 7 dias (6h a 21h, de 3 em 3 horas).
 * Hoje mostra só as horas que ainda não passaram.
 */
@Composable
fun DayHoursRow(
    weather: dev.javaijafoi.linha.data.Weather?,
    dayKey: String,
    nowMs: Long,
    pal: Pal
) {
    val hours = weather?.hoursByDay?.get(dayKey).orEmpty()
        .filter { it.epochMs >= nowMs - 60 * 60_000L }
    if (hours.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 4.dp, end = 40.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        hours.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = h.hourLabel,
                    color = pal.dim,
                    fontFamily = pal.timeFont,
                    fontSize = 10.sp
                )
                Text(
                    text = " ${h.tempC}°" + if (h.isRain) RAIN_MARK else "",
                    color = pal.muted,
                    fontFamily = pal.timeFont,
                    fontSize = 10.5.sp
                )
            }
        }
    }
}
