package dev.javaijafoi.linha.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private val WINDOWS_TO_IANA_TZ = mapOf(
    "E. South America Standard Time" to "America/Sao_Paulo",
    "Bahia Standard Time" to "America/Bahia",
    "SA Eastern Standard Time" to "America/Cayenne",
    "Eastern Standard Time" to "America/New_York",
    "Central Standard Time" to "America/Chicago",
    "Mountain Standard Time" to "America/Denver",
    "Pacific Standard Time" to "America/Los_Angeles",
    "GMT Standard Time" to "Europe/London",
    "W. Europe Standard Time" to "Europe/Berlin",
    "Romance Standard Time" to "Europe/Paris",
    "Central European Standard Time" to "Europe/Warsaw",
    "UTC" to "UTC"
)

fun normalizeIcsUrl(raw: String): String {
    val trimmed = raw.trim()
    return when {
        trimmed.startsWith("webcal://", ignoreCase = true) -> "https://" + trimmed.substring(9)
        trimmed.startsWith("webcals://", ignoreCase = true) -> "https://" + trimmed.substring(10)
        else -> trimmed
    }
}

fun resolveIcsTimeZone(tzid: String?): TimeZone {
    if (tzid.isNullOrBlank()) return TimeZone.getDefault()
    val clean = tzid.trim().removeSurrounding("\"")
    val mapped = WINDOWS_TO_IANA_TZ[clean]
    if (mapped != null) return TimeZone.getTimeZone(mapped)
    val direct = TimeZone.getTimeZone(clean)
    return if (direct.id == "GMT" && !clean.equals("GMT", ignoreCase = true) && !clean.equals("UTC", ignoreCase = true)) {
        TimeZone.getDefault()
    } else {
        direct
    }
}

suspend fun loadIcsEvents(
    context: Context,
    feeds: List<IcsFeed>,
    rangeStartMs: Long,
    rangeEndMs: Long
): List<CalEvent> = withContext(Dispatchers.IO) {
    val out = mutableListOf<CalEvent>()
    for (feed in feeds) {
        if (!feed.enabled) continue
        val cacheFile = File(context.filesDir, "ics_cache_${abs(feed.id)}.ics")
        val text = fetchIcsText(feed.url)?.also { downloaded ->
            try {
                cacheFile.writeText(downloaded, Charsets.UTF_8)
            } catch (_: Throwable) {
            }
        } ?: try {
            if (cacheFile.exists()) cacheFile.readText(Charsets.UTF_8) else null
        } catch (_: Throwable) {
            null
        }
        if (!text.isNullOrBlank()) {
            out += parseIcsEvents(text, feed, rangeStartMs, rangeEndMs)
        }
    }
    out.sortedBy { it.startMs }
}

private fun fetchIcsText(rawUrl: String): String? {
    val urlStr = normalizeIcsUrl(rawUrl)
    if (!urlStr.startsWith("http://", ignoreCase = true) && !urlStr.startsWith("https://", ignoreCase = true)) {
        return null
    }
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LinhaLauncher/0.3")
        }
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } else {
            null
        }
    } catch (_: Throwable) {
        null
    } finally {
        conn?.disconnect()
    }
}

private data class RawVEvent(
    val uid: String = "",
    val summary: String = "",
    val location: String = "",
    val description: String = "",
    val dtStartValue: String = "",
    val dtStartParams: Map<String, String> = emptyMap(),
    val dtEndValue: String = "",
    val dtEndParams: Map<String, String> = emptyMap(),
    val duration: String = "",
    val rrule: String = "",
    val exdates: List<Pair<String, Map<String, String>>> = emptyList()
)

fun parseIcsEvents(
    icsText: String,
    feed: IcsFeed,
    rangeStartMs: Long,
    rangeEndMs: Long
): List<CalEvent> {
    val unfolded = unfoldIcsLines(icsText)
    val rawEvents = mutableListOf<RawVEvent>()
    var inEvent = false
    var cur = RawVEvent()

    for (line in unfolded) {
        val upper = line.uppercase(Locale.US)
        if (upper == "BEGIN:VEVENT") {
            inEvent = true
            cur = RawVEvent()
            continue
        }
        if (upper == "END:VEVENT") {
            if (inEvent && cur.summary.isNotBlank() && cur.dtStartValue.isNotBlank()) {
                rawEvents += cur
            }
            inEvent = false
            continue
        }
        if (!inEvent) continue

        val colonIdx = line.indexOf(':')
        if (colonIdx <= 0) continue
        val left = line.substring(0, colonIdx)
        val value = line.substring(colonIdx + 1)
        val parts = left.split(';')
        val prop = parts[0].uppercase(Locale.US)
        val params = buildMap {
            for (i in 1 until parts.size) {
                val eq = parts[i].indexOf('=')
                if (eq > 0) {
                    put(
                        parts[i].substring(0, eq).uppercase(Locale.US),
                        parts[i].substring(eq + 1).removeSurrounding("\"")
                    )
                }
            }
        }

        cur = when (prop) {
            "UID" -> cur.copy(uid = value.trim())
            "SUMMARY" -> cur.copy(summary = unescapeIcsText(value))
            "LOCATION" -> cur.copy(location = unescapeIcsText(value))
            "DESCRIPTION" -> cur.copy(description = unescapeIcsText(value))
            "DTSTART" -> cur.copy(dtStartValue = value.trim(), dtStartParams = params)
            "DTEND" -> cur.copy(dtEndValue = value.trim(), dtEndParams = params)
            "DURATION" -> cur.copy(duration = value.trim())
            "RRULE" -> cur.copy(rrule = value.trim())
            "EXDATE" -> cur.copy(exdates = cur.exdates + value.split(',').map { it.trim() to params })
            else -> cur
        }
    }

    val out = mutableListOf<CalEvent>()
    for ((idx, ev) in rawEvents.withIndex()) {
        val startParsed = parseIcsDateTime(ev.dtStartValue, ev.dtStartParams) ?: continue
        val startMs = startParsed.first
        val allDay = startParsed.second
        val startTz = resolveIcsTimeZone(ev.dtStartParams["TZID"])

        val endMs = when {
            ev.dtEndValue.isNotBlank() -> parseIcsDateTime(ev.dtEndValue, ev.dtEndParams)?.first
                ?: (startMs + defaultDurationMs(allDay))
            ev.duration.isNotBlank() -> startMs + parseIsoDurationMs(ev.duration)
            else -> startMs + defaultDurationMs(allDay)
        }
        val durMs = (endMs - startMs).coerceAtLeast(if (allDay) 86_400_000L else 1_800_000L)

        val exStarts = ev.exdates.mapNotNull { (v, p) -> parseIcsDateTime(v, p)?.first }.toSet()
        val exDays = exStarts.map { dayKey(it, startTz) }.toSet()

        val baseId = (ev.uid.ifEmpty { "${feed.id}:$idx" }.hashCode().toLong() and 0x7FFFFFFFL)

        if (ev.rrule.isBlank()) {
            if (endMs > rangeStartMs && startMs < rangeEndMs) {
                out += CalEvent(
                    id = baseId,
                    calendarId = feed.id,
                    title = ev.summary,
                    startMs = startMs,
                    endMs = startMs + durMs,
                    allDay = allDay,
                    location = ev.location,
                    calendarName = feed.name,
                    calendarColor = feed.color,
                    meetingUrl = findMeetingUrl(ev.location, ev.description)
                )
            }
        } else {
            val occs = expandRrule(
                startMs = startMs,
                durMs = durMs,
                tz = if (ev.dtStartValue.endsWith("Z")) TimeZone.getTimeZone("UTC") else startTz,
                rrule = ev.rrule,
                rangeStartMs = rangeStartMs,
                rangeEndMs = rangeEndMs
            )
            for (occStart in occs) {
                if (occStart in exStarts || dayKey(occStart, startTz) in exDays) continue
                out += CalEvent(
                    id = baseId,
                    calendarId = feed.id,
                    title = ev.summary,
                    startMs = occStart,
                    endMs = occStart + durMs,
                    allDay = allDay,
                    location = ev.location,
                    calendarName = feed.name,
                    calendarColor = feed.color,
                    meetingUrl = findMeetingUrl(ev.location, ev.description)
                )
            }
        }
    }
    return out
}

private fun unfoldIcsLines(raw: String): List<String> {
    val lines = raw.replace("\r\n", "\n").replace("\r", "\n").split('\n')
    val unfolded = mutableListOf<String>()
    for (line in lines) {
        if ((line.startsWith(" ") || line.startsWith("\t")) && unfolded.isNotEmpty()) {
            unfolded[unfolded.lastIndex] = unfolded.last() + line.substring(1)
        } else if (line.isNotEmpty()) {
            unfolded += line
        }
    }
    return unfolded
}

private fun unescapeIcsText(s: String): String =
    s.replace("\\n", " ")
        .replace("\\N", " ")
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")
        .trim()

private fun parseIcsDateTime(value: String, params: Map<String, String>): Pair<Long, Boolean>? {
    val v = value.trim()
    val isDateOnly = params["VALUE"]?.equals("DATE", ignoreCase = true) == true ||
        (v.length == 8 && v.all { it.isDigit() })
    return try {
        if (isDateOnly) {
            val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            val ms = fmt.parse(v.take(8))?.time ?: return null
            ms to true
        } else if (v.endsWith("Z", ignoreCase = true)) {
            val fmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val ms = fmt.parse(v.dropLast(1).take(15))?.time ?: return null
            ms to false
        } else {
            val tz = resolveIcsTimeZone(params["TZID"])
            val fmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).apply {
                timeZone = tz
            }
            val ms = fmt.parse(v.take(15))?.time ?: return null
            ms to false
        }
    } catch (_: Throwable) {
        null
    }
}

private fun defaultDurationMs(allDay: Boolean): Long =
    if (allDay) 86_400_000L else 3_600_000L

private fun parseIsoDurationMs(dur: String): Long {
    val m = Regex("""P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?)?""").find(dur.uppercase(Locale.US))
        ?: return 3_600_000L
    val days = m.groupValues[1].toLongOrNull() ?: 0L
    val hours = m.groupValues[2].toLongOrNull() ?: 0L
    val mins = m.groupValues[3].toLongOrNull() ?: 0L
    val total = (days * 86_400L + hours * 3_600L + mins * 60L) * 1000L
    return if (total > 0L) total else 3_600_000L
}

private fun dayKey(ms: Long, tz: TimeZone): Int {
    val c = Calendar.getInstance(tz).apply { timeInMillis = ms }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

private val ICS_WEEKDAYS = mapOf(
    "SU" to Calendar.SUNDAY,
    "MO" to Calendar.MONDAY,
    "TU" to Calendar.TUESDAY,
    "WE" to Calendar.WEDNESDAY,
    "TH" to Calendar.THURSDAY,
    "FR" to Calendar.FRIDAY,
    "SA" to Calendar.SATURDAY
)

private fun expandRrule(
    startMs: Long,
    durMs: Long,
    tz: TimeZone,
    rrule: String,
    rangeStartMs: Long,
    rangeEndMs: Long
): List<Long> {
    val parts = rrule.split(';').mapNotNull {
        val eq = it.indexOf('=')
        if (eq > 0) it.substring(0, eq).uppercase(Locale.US) to it.substring(eq + 1) else null
    }.toMap()

    val freq = parts["FREQ"]?.uppercase(Locale.US) ?: return emptyList()
    val interval = (parts["INTERVAL"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
    val countLimit = parts["COUNT"]?.toIntOrNull()
    val untilMs = parts["UNTIL"]?.let { u ->
        parseIcsDateTime(u, emptyMap())?.first
    } ?: Long.MAX_VALUE
    val effectiveEnd = minOf(rangeEndMs, untilMs)
    if (startMs > effectiveEnd) return emptyList()

    val byDays = parts["BYDAY"]?.split(',')
        ?.mapNotNull { ICS_WEEKDAYS[it.takeLast(2).uppercase(Locale.US)] }
        ?.toSet()
        .orEmpty()

    val out = mutableListOf<Long>()
    val cal = Calendar.getInstance(tz).apply { timeInMillis = startMs }

    var emittedCount = 0
    var guard = 0
    while (guard++ < 2500) {
        val curMs = cal.timeInMillis
        if (curMs > effectiveEnd) break
        if (countLimit != null && emittedCount >= countLimit) break

        if (freq == "WEEKLY" && byDays.isNotEmpty()) {
            val baseHour = cal.get(Calendar.HOUR_OF_DAY)
            val baseMin = cal.get(Calendar.MINUTE)
            val baseSec = cal.get(Calendar.SECOND)
            val weekCal = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(Calendar.HOUR_OF_DAY, baseHour)
                set(Calendar.MINUTE, baseMin)
                set(Calendar.SECOND, baseSec)
            }
            for (d in 0 until 7) {
                val occMs = weekCal.timeInMillis
                val dow = weekCal.get(Calendar.DAY_OF_WEEK)
                if (dow in byDays && occMs >= startMs && occMs <= effectiveEnd) {
                    if (countLimit != null && emittedCount >= countLimit) break
                    emittedCount++
                    if (occMs + durMs > rangeStartMs && occMs < rangeEndMs) {
                        out += occMs
                    }
                }
                weekCal.add(Calendar.DAY_OF_YEAR, 1)
            }
            cal.add(Calendar.WEEK_OF_YEAR, interval)
        } else {
            emittedCount++
            if (curMs + durMs > rangeStartMs && curMs < rangeEndMs) {
                out += curMs
            }
            when (freq) {
                "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, interval)
                "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, interval)
                "MONTHLY" -> cal.add(Calendar.MONTH, interval)
                "YEARLY" -> cal.add(Calendar.YEAR, interval)
                else -> break
            }
        }
    }
    return out
}
