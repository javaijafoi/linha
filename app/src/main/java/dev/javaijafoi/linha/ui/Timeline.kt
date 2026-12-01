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

data class TimelineModel(
    val hiddenPastCount: Int,
    val pastEntries: List<Entry>,
    val todayEntries: List<Entry>,
    val showTomorrowFull: Boolean,
    val tomorrowLabel: String,
    val tomorrowEntries: List<Entry>
)

private val ptBr = Locale("pt", "BR")

fun formatHHmm(ms: Long): String =
    SimpleDateFormat("HH:mm", ptBr).format(Date(ms))

fun formatShortDate(ms: Long): String =
    SimpleDateFormat("EEE, d MMM", ptBr).format(Date(ms)).replace(".", "")

fun buildTimeline(
    nowMs: Long,
    settings: LauncherSettings,
    notifs: List<NotifItem>,
    events: List<CalEvent>,
    weather: Weather?,
    alarm: AlarmInfo?
): TimelineModel {
    val windowMs = settings.pastHours * 3_600_000L
    val unmuted = notifs.filter { it.packageName !in settings.mutedNotifPackages }
    val visibleNotifs = unmuted.filter { (nowMs - it.postTimeMs) in -60_000L..windowMs }
    val hiddenPastCount = (unmuted.size - visibleNotifs.size).coerceAtLeast(0)

    val pastEntries = if (settings.groupNotifs) {
        visibleNotifs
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
        visibleNotifs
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

    val startOfToday = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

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

    for (ev in events) {
        if (settings.calendarFilterConfigured && ev.calendarId !in settings.selectedCalendarIds) {
            continue
        }
        val timeStr = if (ev.allDay) "dia" else formatHHmm(ev.startMs)
        val sub = buildString {
            val diffMin = ((ev.startMs - nowMs) / 60_000L).toInt()
            if (!ev.allDay && diffMin in 1..90) {
                append("em $diffMin min")
            } else if (!ev.allDay && ev.startMs <= nowMs && ev.endMs > nowMs) {
                append("acontecendo agora")
            }
            if (ev.location.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(ev.location)
            }
            if (ev.calendarName.isNotBlank() && isEmpty()) {
                append(ev.calendarName)
            }
        }
        val entry = Entry(
            id = "ev:${ev.id}:${ev.startMs}",
            kind = Kind.EVENT,
            timeLabel = timeStr,
            title = ev.title,
            subtitle = sub,
            sortMs = ev.startMs,
            event = ev,
            accentHex = ev.calendarColor
        )
        if (ev.startMs in startOfToday until startOfTomorrow && ev.endMs > nowMs) {
            todayRaw += entry
        } else if (ev.startMs in startOfTomorrow until endOfTomorrow) {
            tomorrowRaw += entry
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

    if (alarm != null && alarm.triggerMs > nowMs) {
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
    val tomorrowLabel = if (showTomorrowFull && weather != null) {
        "amanhã · $tomorrowDateTxt · ${weather.minC}° a ${weather.maxC}°"
    } else if (showTomorrowFull) {
        "amanhã · $tomorrowDateTxt"
    } else {
        "amanhã"
    }

    return TimelineModel(
        hiddenPastCount = hiddenPastCount,
        pastEntries = pastEntries,
        todayEntries = sortedToday,
        showTomorrowFull = showTomorrowFull,
        tomorrowLabel = tomorrowLabel,
        tomorrowEntries = tomorrowVisible
    )
}
