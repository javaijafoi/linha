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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
import dev.javaijafoi.linha.data.IcsFeed
import dev.javaijafoi.linha.data.normalizeIcsUrl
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

    // Agendas sem nada nos próximos 14 dias (e não marcadas) ficam escondidas atrás de um botão.
    var showEmpty by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val emptyCalendars = remember(sortedCalendars, eventsByCal, activeIds) {
        sortedCalendars.filter { eventsByCal[it.id].isNullOrEmpty() && it.id !in activeIds }
    }
    val shownCalendars = remember(sortedCalendars, emptyCalendars, showEmpty) {
        if (showEmpty) sortedCalendars else sortedCalendars - emptyCalendars.toSet()
    }
    val toggleEmptyLabel = if (showEmpty) "Esconder agendas vazias"
    else "+ ${emptyCalendars.size} ${if (emptyCalendars.size == 1) "agenda" else "agendas"} sem eventos nas próximas 2 semanas"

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
                items(shownCalendars, key = { it.id }) { cal ->
                    CalendarOptionCard(
                        cal = cal,
                        calEvents = eventsByCal[cal.id].orEmpty(),
                        selected = cal.id in activeIds,
                        pal = pal,
                        nowMs = nowMs,
                        onClick = { onToggleCalendar(cal) }
                    )
                }
                if (emptyCalendars.isNotEmpty()) {
                    item(key = "toggle-empty") {
                        QuickPill(label = toggleEmptyLabel, pal = pal, onClick = { showEmpty = !showEmpty })
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shownCalendars.forEach { cal ->
                    CalendarOptionCard(
                        cal = cal,
                        calEvents = eventsByCal[cal.id].orEmpty(),
                        selected = cal.id in activeIds,
                        pal = pal,
                        nowMs = nowMs,
                        onClick = { onToggleCalendar(cal) }
                    )
                }
                if (emptyCalendars.isNotEmpty()) {
                    QuickPill(label = toggleEmptyLabel, pal = pal, onClick = { showEmpty = !showEmpty })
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

@Composable
fun MicrosoftCalendarSection(
    feeds: List<IcsFeed>,
    pal: Pal,
    onOpenOutlook: () -> Unit,
    onAddFeed: (name: String, url: String) -> Unit,
    onRemoveFeed: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showForm by remember { mutableStateOf(false) }
    var feedName by remember { mutableStateOf("Microsoft / Trabalho") }
    var feedUrl by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardBg)
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Microsoft / Outlook",
            color = pal.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Opção 1: no app Outlook, abra Configurações → sua conta → ative “Sincronizar calendários” para ela aparecer na lista acima.",
            color = pal.muted,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickPill(label = "Abrir Outlook", pal = pal, onClick = onOpenOutlook)
            QuickPill(
                label = if (showForm) "Fechar link ICS" else "+ Link ICS (Outlook web)",
                pal = pal,
                onClick = { showForm = !showForm }
            )
        }

        if (feeds.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            feeds.forEach { f ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, pal.line, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(f.name, color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = f.url,
                            color = pal.dim,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remover link ICS",
                        tint = pal.muted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRemoveFeed(f.id) }
                    )
                }
            }
        }

        if (showForm) {
            Text(
                text = "Opção 2: no Outlook web (outlook.office.com → Configurações → Calendário → Calendários compartilhados → Publicar um calendário → ICS), cole o link abaixo:",
                color = pal.muted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (feedName.isEmpty()) Text("Nome da agenda", color = pal.dim, fontSize = 13.sp)
                BasicTextField(
                    value = feedName,
                    onValueChange = { feedName = it },
                    singleLine = true,
                    textStyle = TextStyle(color = pal.ink, fontSize = 13.sp, fontFamily = pal.primaryFont),
                    cursorBrush = SolidColor(pal.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (feedUrl.isEmpty()) Text("https://... ou webcal://... (.ics)", color = pal.dim, fontSize = 13.sp)
                BasicTextField(
                    value = feedUrl,
                    onValueChange = { feedUrl = it },
                    singleLine = true,
                    textStyle = TextStyle(color = pal.ink, fontSize = 13.sp, fontFamily = pal.timeFont),
                    cursorBrush = SolidColor(pal.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val cleanUrl = normalizeIcsUrl(feedUrl)
            val canAdd = feedName.isNotBlank() &&
                (cleanUrl.startsWith("https://", ignoreCase = true) || cleanUrl.startsWith("http://", ignoreCase = true))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (canAdd) pal.accent else pal.line)
                    .clickable(enabled = canAdd) {
                        onAddFeed(feedName.trim(), cleanUrl)
                        feedUrl = ""
                        showForm = false
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Adicionar agenda ICS",
                    color = if (canAdd) Color.Black else pal.muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
