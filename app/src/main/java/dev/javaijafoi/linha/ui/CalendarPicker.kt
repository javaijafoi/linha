package dev.javaijafoi.linha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ptBrLocale = Locale("pt", "BR")

fun sortCalendarsForPicker(
    calendars: List<CalendarAccount>,
    previewEvents: List<CalEvent>
): List<CalendarAccount> {
    val countByCal = previewEvents.groupingBy { it.calendarId }.eachCount()
    return calendars.sortedWith(
        compareByDescending<CalendarAccount> { countByCal[it.id] ?: 0 }
            .thenByDescending { it.isPrimary }
            .thenBy { it.displayName.lowercase(ptBrLocale) }
    )
}

fun formatPreviewWhen(nowMs: Long, startMs: Long, allDay: Boolean): String {
    val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
    val calStart = Calendar.getInstance().apply { timeInMillis = startMs }

    val sameYear = calNow.get(Calendar.YEAR) == calStart.get(Calendar.YEAR)
    val dayNow = calNow.get(Calendar.DAY_OF_YEAR)
    val dayStart = calStart.get(Calendar.DAY_OF_YEAR)

    val calTomorrow = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val isToday = sameYear && dayNow == dayStart
    val isTomorrow = calTomorrow.get(Calendar.YEAR) == calStart.get(Calendar.YEAR) &&
        calTomorrow.get(Calendar.DAY_OF_YEAR) == dayStart

    return when {
        isToday && allDay -> "Hoje · dia todo"
        isToday -> "Hoje ${formatHHmm(startMs)}"
        isTomorrow && allDay -> "Amanhã · dia todo"
        isTomorrow -> "Amanhã ${formatHHmm(startMs)}"
        allDay -> SimpleDateFormat("EEE, d MMM", ptBrLocale).format(Date(startMs)).replace(".", "")
        else -> SimpleDateFormat("EEE, d MMM · HH:mm", ptBrLocale).format(Date(startMs)).replace(".", "")
    }
}

@Composable
fun CalendarPickerSection(
    calendars: List<CalendarAccount>,
    previewEvents: List<CalEvent>,
    selectedIds: Set<Long>,
    filterConfigured: Boolean,
    pal: Pal,
    nowMs: Long,
    onToggleCalendar: (CalendarAccount) -> Unit,
    onSelectIds: (Set<Long>) -> Unit,
    scrollable: Boolean,
    modifier: Modifier = Modifier
) {
    val activeIds = remember(calendars, selectedIds, filterConfigured) {
        if (filterConfigured) selectedIds
        else calendars.filter { it.visible }.map { it.id }.toSet()
    }

    val upcoming = remember(previewEvents, nowMs) {
        previewEvents.filter { it.endMs > nowMs }
    }

    val eventsByCal = remember(upcoming) {
        upcoming.groupBy { it.calendarId }
    }

    val sortedCalendars = remember(calendars, upcoming) {
        sortCalendarsForPicker(calendars, upcoming)
    }

    val selectedUpcoming = remember(upcoming, activeIds) {
        upcoming.filter { it.calendarId in activeIds }
    }

    val nonEmptyCalIds = remember(eventsByCal) {
        eventsByCal.keys
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Live aggregated preview card
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.accent.copy(alpha = 0.08f))
                .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Prévia — o que vai puxar",
                    color = pal.accent,
                    fontFamily = pal.timeFont,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${activeIds.size} ${if (activeIds.size == 1) "agenda" else "agendas"}",
                    color = pal.muted,
                    fontFamily = pal.timeFont,
                    fontSize = 11.sp
                )
            }

            if (selectedUpcoming.isEmpty()) {
                Text(
                    text = if (activeIds.isEmpty()) {
                        "Nenhuma agenda marcada."
                    } else {
                        "Nenhum evento nos próximos 14 dias nas agendas marcadas."
                    },
                    color = pal.muted,
                    fontSize = 12.5.sp
                )
            } else {
                selectedUpcoming.take(5).forEach { ev ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(ev.calendarColor))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatPreviewWhen(nowMs, ev.startMs, ev.allDay),
                            color = pal.muted,
                            fontFamily = pal.timeFont,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ev.title,
                            color = pal.ink,
                            fontFamily = pal.primaryFont,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (selectedUpcoming.size > 5) {
                    Text(
                        text = "+${selectedUpcoming.size - 5} nos próximos 14 dias",
                        color = pal.dim,
                        fontFamily = pal.timeFont,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Quick action pills
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickPill(
                label = "Só com eventos (${nonEmptyCalIds.size})",
                pal = pal,
                onClick = { onSelectIds(nonEmptyCalIds) }
            )
            QuickPill(
                label = "Limpar",
                pal = pal,
                onClick = { onSelectIds(emptySet()) }
            )
        }

        // Per-calendar cards with sample events
        if (scrollable) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedCalendars, key = { it.id }) { cal ->
                    CalendarOptionCard(
                        cal = cal,
                        calEvents = eventsByCal[cal.id].orEmpty(),
                        selected = cal.id in activeIds,
                        pal = pal,
                        nowMs = nowMs,
                        onClick = { onToggleCalendar(cal) }
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sortedCalendars.forEach { cal ->
                    CalendarOptionCard(
                        cal = cal,
                        calEvents = eventsByCal[cal.id].orEmpty(),
                        selected = cal.id in activeIds,
                        pal = pal,
                        nowMs = nowMs,
                        onClick = { onToggleCalendar(cal) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarOptionCard(
    cal: CalendarAccount,
    calEvents: List<CalEvent>,
    selected: Boolean,
    pal: Pal,
    nowMs: Long,
    onClick: () -> Unit
) {
    val hasEvents = calEvents.isNotEmpty()
    val cardAlpha = if (hasEvents || selected) 1f else 0.68f
    val borderCol = if (selected) pal.accent.copy(alpha = 0.55f) else pal.line

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardBg)
            .border(1.dp, borderCol, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(cal.color))
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = cal.displayName,
                        color = pal.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cal.isPrimary) {
                        Text(
                            text = "Principal",
                            color = pal.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(pal.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                val showAccount = cal.accountName.isNotBlank() &&
                    !cal.accountName.equals(cal.displayName, ignoreCase = true)
                val countLabel = if (hasEvents) {
                    "${calEvents.size} ${if (calEvents.size == 1) "evento" else "eventos"} (14d)"
                } else {
                    "vazia (14d)"
                }
                Text(
                    text = if (showAccount) "${cal.accountName} · $countLabel" else countLabel,
                    color = pal.muted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) pal.accent else Color.Transparent)
                    .border(1.dp, if (selected) pal.accent else pal.line, RoundedCornerShape(6.dp))
            ) {
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                }
            }
        }

        if (hasEvents) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 21.dp)
            ) {
                calEvents.take(2).forEach { ev ->
                    Text(
                        text = "• ${formatPreviewWhen(nowMs, ev.startMs, ev.allDay)} — ${ev.title}",
                        color = pal.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPill(label: String, pal: Pal, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, pal.line, RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = pal.ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
