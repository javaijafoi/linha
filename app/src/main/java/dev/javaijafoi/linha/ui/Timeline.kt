package dev.javaijafoi.linha.ui

import dev.javaijafoi.linha.data.AlarmInfo
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.NotifItem
import dev.javaijafoi.linha.data.TomorrowMode
import dev.javaijafoi.linha.data.Weather
import dev.javaijafoi.linha.data.WeatherMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class Kind {
    NOTIF,
    EVENT,
    WEATHER,
    ALARM
}

data class Entry(
    val id: String,
    val kind: Kind,
    val timeLabel: String,
    val title: String,
    val subtitle: String,
    val sortMs: Long,
    val isPast: Boolean = false,
    val isNow: Boolean = false,
    val count: Int = 1,
    val notif: NotifItem? = null,
    val notifItems: List<NotifItem> = emptyList(),
    val event: CalEvent? = null,
    val accentHex: Int? = null
)

data class DaySection(
    val dayKey: String,
    val dayStartMs: Long,
    val offsetFromToday: Int,
    val headerLabel: String,
    val entries: List<Entry>
)

data class TimelineModel(
    val hiddenPastCount: Int,
    val hiddenPastEntries: List<Entry> = emptyList(),
    val pastEntries: List<Entry>,
    val todayEntries: List<Entry>,
    val showTomorrowFull: Boolean,
    val tomorrowLabel: String,
    val tomorrowEntries: List<Entry>,
    val futureDays: List<DaySection> = emptyList(),
    val eventDayKeys: Set<String> = emptySet(),
    /** Todas as notificações da home (visíveis e guardadas), para o "limpar tudo". */
    val allNotifs: List<NotifItem> = emptyList()
)

/** Quantas linhas de notificação ficam soltas acima do "agora"; o resto vai para o "+N anteriores". */
const val MAX_VISIBLE_NOTIF_ROWS = 10

private val ptBr = Locale("pt", "BR")

fun formatHHmm(ms: Long): String =
    SimpleDateFormat("HH:mm", ptBr).format(Date(ms))

fun formatShortDate(ms: Long): String =
    SimpleDateFormat("EEE, d MMM", ptBr).format(Date(ms)).replace(".", "")

fun dayKeyFor(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))

fun startOfDayMs(ms: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

fun startOfDayMs(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long =
    Calendar.getInstance().apply {
        set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

fun formatDaySectionHeader(dayStartMs: Long, offsetFromToday: Int, weather: Weather? = null): String {
    val base = when (offsetFromToday) {
        0 -> "hoje"
        1 -> "amanhã · ${formatShortDate(dayStartMs)}"
        else -> formatShortDate(dayStartMs)
    }
    val wx = weather?.dayFor(dayKeyFor(dayStartMs)) ?: return base
    return "$base · ${dayWeatherText(wx)}"
}

/** "19° a 27° · chuva 70%" — a previsão daquele dia, não a de hoje. */
fun dayWeatherText(wx: dev.javaijafoi.linha.data.DayWeather): String {
    val extra = if (wx.isRain) " · ${wx.desc} ${wx.rainProb}%" else ""
    return "${wx.minC}° a ${wx.maxC}°$extra"
}

/** Nomes de agenda que não dizem nada (a agenda padrão da conta). */
private val GENERIC_CAL_NAMES = setOf("calendar", "agenda", "calendário", "calendario", "meu calendário", "my calendar", "principal")

/** "Reuniões do Microsoft Teams" -> "Teams"; nome padrão de agenda ou e-mail -> vazio. */
fun shortCalendarLabel(raw: String): String {
    val t = raw.trim()
    if (t.isEmpty()) return ""
    if (t.contains("Microsoft Teams", ignoreCase = true)) return "Teams"
    if (t.contains("Google Meet", ignoreCase = true)) return "Meet"
    if (t.lowercase() in GENERIC_CAL_NAMES || t.contains('@')) return ""
    return t
}

/** Título vazio ou só pontuação ("." ) vira "(sem título)". */
fun cleanEventTitle(raw: String): String =
    if (raw.any { it.isLetterOrDigit() }) raw.trim() else "(sem título)"

private fun eventToEntry(ev: CalEvent, nowMs: Long): Entry {
    val timeStr = if (ev.allDay) "dia" else formatHHmm(ev.startMs)
    val sub = buildString {
        val diffMin = ((ev.startMs - nowMs) / 60_000L).toInt()
        if (!ev.allDay && diffMin in 1..90) {
            append("em $diffMin min")
        } else if (!ev.allDay && ev.startMs <= nowMs && ev.endMs > nowMs) {
            append("acontecendo agora")
        }
        val loc = when {
            ev.location.startsWith("http") -> ""
            ev.location.contains("Microsoft Teams", ignoreCase = true) -> "Teams"
            else -> ev.location.trim()
        }
        if (loc.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(loc)
        }
        val cal = shortCalendarLabel(ev.calendarName)
        if (cal.isNotBlank() && isEmpty()) {
            append(cal)
        }
    }
    return Entry(
        id = "ev:${ev.id}:${ev.startMs}",
        kind = Kind.EVENT,
        timeLabel = timeStr,
        title = cleanEventTitle(ev.title),
        subtitle = sub,
        sortMs = ev.startMs,
        event = ev,
        accentHex = ev.calendarColor
    )
}

fun buildTimeline(
    nowMs: Long,
    settings: LauncherSettings,
    notifs: List<NotifItem>,
    events: List<CalEvent>,
    weather: Weather?,
    alarm: AlarmInfo?,
    horizonDays: Int = 2,
    pinnedDayKey: String? = null,
    hideAlarmWithinMs: Long = 0L
): TimelineModel {
    val windowMs = settings.pastHours * 3_600_000L
    // Clima nos títulos dos dias segue a mesma regra do topo: some só no modo "só avisos".
    val headerWeather = if (settings.weatherMode != WeatherMode.AVISOS) weather else null
    val unmuted = notifs.filter { it.packageName !in settings.mutedNotifPackages }
    val visibleNotifs = unmuted.filter { (nowMs - it.postTimeMs) in -60_000L..windowMs }
    val olderNotifs = unmuted.filter { (nowMs - it.postTimeMs) > windowMs }
    // Mais de 10 linhas: as mais recentes ficam à vista, as mais velhas se juntam às anteriores.
    val recentEntries = buildNotifEntries(visibleNotifs, settings.groupNotifs)
    val overflow = (recentEntries.size - MAX_VISIBLE_NOTIF_ROWS).coerceAtLeast(0)
    val pastEntries = recentEntries.drop(overflow)
    val hiddenPastEntries = buildNotifEntries(olderNotifs, settings.groupNotifs) + recentEntries.take(overflow)
    val hiddenPastCount = hiddenPastEntries.sumOf { it.notifItems.size }

    val startOfToday = startOfDayMs(nowMs)
    val startOfTomorrow = Calendar.getInstance().apply {
        timeInMillis = startOfToday
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
    val endOfTomorrow = Calendar.getInstance().apply {
        timeInMillis = startOfTomorrow
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

    val todayRaw = mutableListOf<Entry>()
    val tomorrowRaw = mutableListOf<Entry>()
    val futureByKey = linkedMapOf<String, MutableList<Entry>>()
    val eventDayKeys = hashSetOf<String>()

    for (ev in events) {
        if (settings.calendarFilterConfigured && ev.calendarId !in settings.selectedCalendarIds) {
            continue
        }
        val key = dayKeyFor(ev.startMs)
        if (ev.endMs > nowMs) {
            eventDayKeys += key
        }
        val entry = eventToEntry(ev, nowMs)
        if (ev.startMs in startOfToday until startOfTomorrow && ev.endMs > nowMs) {
            todayRaw += entry
        } else if (ev.startMs in startOfTomorrow until endOfTomorrow) {
            tomorrowRaw += entry
        } else if (ev.startMs >= endOfTomorrow) {
            futureByKey.getOrPut(key) { mutableListOf() }.add(entry)
        }
    }

    if (weather != null && settings.weatherMode != WeatherMode.LINHA) {
        val rainMs = weather.rainAlertEpochMs
        val rainTxt = weather.rainAlertText
        if (rainMs != null && rainTxt != null && rainMs in nowMs until startOfTomorrow) {
            todayRaw += Entry(
                id = "wx:rain",
                kind = Kind.WEATHER,
                timeLabel = formatHHmm(rainMs),
                title = rainTxt,
                subtitle = "leve um guarda-chuva",
                sortMs = rainMs
            )
        }
        val heatMs = weather.heatAlertEpochMs
        val heatTxt = weather.heatAlertText
        if (heatMs != null && heatTxt != null && heatMs in nowMs until startOfTomorrow) {
            todayRaw += Entry(
                id = "wx:heat",
                kind = Kind.WEATHER,
                timeLabel = formatHHmm(heatMs),
                title = heatTxt,
                subtitle = "hidrate-se",
                sortMs = heatMs
            )
        }
    }

    if (alarm != null && alarm.triggerMs > nowMs && alarm.triggerMs - nowMs > hideAlarmWithinMs) {
        val diffH = ((alarm.triggerMs - nowMs) / 3_600_000L).toInt()
        val diffM = (((alarm.triggerMs - nowMs) % 3_600_000L) / 60_000L).toInt()
        val sleepSub = if (diffH >= 1) "em ${diffH}h${diffM.toString().padStart(2, '0')}" else "em $diffM min"
        val alarmEntry = Entry(
            id = "alarm:${alarm.triggerMs}",
            kind = Kind.ALARM,
            timeLabel = formatHHmm(alarm.triggerMs),
            title = alarm.label,
            subtitle = sleepSub,
            sortMs = alarm.triggerMs
        )
        if (alarm.triggerMs < startOfTomorrow) {
            todayRaw += alarmEntry
        } else if (alarm.triggerMs < endOfTomorrow) {
            tomorrowRaw += alarmEntry
        }
    }

    val sortedToday = todayRaw.sortedBy { it.sortMs }
        .mapIndexed { idx, entry -> if (idx == 0) entry.copy(isNow = true) else entry }

    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val isNight = nowCal.get(Calendar.HOUR_OF_DAY) >= 20
    val showTomorrowFull = isNight || settings.tomorrowMode == TomorrowMode.SEMPRE

    val sortedTomorrow = tomorrowRaw.sortedBy { it.sortMs }
    val tomorrowVisible = if (showTomorrowFull) {
        sortedTomorrow
    } else {
        sortedTomorrow.filter { it.kind == Kind.ALARM }
    }

    val tomorrowDateTxt = formatShortDate(startOfTomorrow)
    val tomorrowWx = headerWeather?.dayFor(dayKeyFor(startOfTomorrow))
    val tomorrowLabel = if (showTomorrowFull && tomorrowWx != null) {
        "amanhã · $tomorrowDateTxt · ${dayWeatherText(tomorrowWx)}"
    } else if (showTomorrowFull) {
        "amanhã · $tomorrowDateTxt"
    } else {
        "amanhã"
    }

    val futureDays = mutableListOf<DaySection>()
    if (horizonDays > 2) {
        val iterCal = Calendar.getInstance().apply {
            timeInMillis = startOfToday
            add(Calendar.DAY_OF_YEAR, 2)
        }
        for (offset in 2 until horizonDays) {
            val dayStart = iterCal.timeInMillis
            val key = dayKeyFor(dayStart)
            val entries = futureByKey[key]?.sortedBy { it.sortMs }.orEmpty()
            if (entries.isNotEmpty() || key == pinnedDayKey) {
                futureDays += DaySection(
                    dayKey = key,
                    dayStartMs = dayStart,
                    offsetFromToday = offset,
                    headerLabel = formatDaySectionHeader(dayStart, offset, headerWeather),
                    entries = entries
                )
            }
            iterCal.add(Calendar.DAY_OF_YEAR, 1)
        }
    }

    return TimelineModel(
        hiddenPastCount = hiddenPastCount,
        hiddenPastEntries = hiddenPastEntries,
        pastEntries = pastEntries,
        todayEntries = sortedToday,
        showTomorrowFull = showTomorrowFull,
        tomorrowLabel = tomorrowLabel,
        tomorrowEntries = tomorrowVisible,
        futureDays = futureDays,
        eventDayKeys = eventDayKeys,
        allNotifs = unmuted
    )
}

private fun buildNotifEntries(notifs: List<NotifItem>, groupNotifs: Boolean): List<Entry> {
    if (notifs.isEmpty()) return emptyList()
    return if (groupNotifs) {
        notifs
            .groupBy { "${it.packageName}::${it.sender}" }
            .values
            .map { group ->
                val sorted = group.sortedBy { it.postTimeMs }
                val latest = sorted.last()
                val sameAppAndSender = latest.sender.equals(latest.appName, ignoreCase = true)
                val title = if (sameAppAndSender) latest.appName else latest.sender
                val sub = if (sameAppAndSender) latest.text else "${latest.appName} · ${latest.text}"
                Entry(
                    id = "ng:${latest.key}",
                    kind = Kind.NOTIF,
                    timeLabel = formatHHmm(latest.postTimeMs),
                    title = title,
                    subtitle = sub,
                    sortMs = latest.postTimeMs,
                    isPast = true,
                    count = sorted.size,
                    notif = latest,
                    notifItems = sorted
                )
            }
            .sortedBy { it.sortMs }
    } else {
        notifs
            .sortedBy { it.postTimeMs }
            .map { n ->
                val sameAppAndSender = n.sender.equals(n.appName, ignoreCase = true)
                Entry(
                    id = "n:${n.key}",
                    kind = Kind.NOTIF,
                    timeLabel = formatHHmm(n.postTimeMs),
                    title = if (sameAppAndSender) "${n.appName}: ${n.text}" else "${n.sender}: ${n.text}",
                    subtitle = if (sameAppAndSender) "" else n.appName,
                    sortMs = n.postTimeMs,
                    isPast = true,
                    count = 1,
                    notif = n,
                    notifItems = listOf(n)
                )
            }
    }
}

fun buildSingleDayEntries(
    dayKey: String,
    nowMs: Long,
    settings: LauncherSettings,
    events: List<CalEvent>,
    alarm: AlarmInfo?
): List<Entry> {
    val out = mutableListOf<Entry>()
    for (ev in events) {
        if (settings.calendarFilterConfigured && ev.calendarId !in settings.selectedCalendarIds) {
            continue
        }
        if (dayKeyFor(ev.startMs) == dayKey) {
            out += eventToEntry(ev, nowMs)
        }
    }
    if (alarm != null && alarm.triggerMs > nowMs && dayKeyFor(alarm.triggerMs) == dayKey) {
        out += Entry(
            id = "alarm:${alarm.triggerMs}",
            kind = Kind.ALARM,
            timeLabel = formatHHmm(alarm.triggerMs),
            title = alarm.label,
            subtitle = "",
            sortMs = alarm.triggerMs
        )
    }
    return out.sortedBy { it.sortMs }
        .mapIndexed { idx, e -> if (idx == 0) e.copy(isNow = true) else e }
}
