package dev.javaijafoi.linha.data

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class CalendarAccount(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val visible: Boolean,
    val isPrimary: Boolean
)

data class CalEvent(
    val id: Long,
    val calendarId: Long,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val allDay: Boolean,
    val location: String,
    val calendarName: String,
    val calendarColor: Int,
    /** Link de reunião (Teams, Meet, Zoom) achado no local ou na descrição. */
    val meetingUrl: String? = null
)

private val MEETING_URL = Regex(
    "https://(teams\\.microsoft\\.com/l/meetup-join/|teams\\.live\\.com/meet/|meet\\.google\\.com/|[\\w.-]*zoom\\.us/j/)[^\\s<>\"')]+"
)

fun findMeetingUrl(vararg texts: String?): String? =
    texts.firstNotNullOfOrNull { t -> t?.let { MEETING_URL.find(it)?.value } }

data class AlarmInfo(
    val triggerMs: Long,
    val label: String = "Alarme",
    /** Intent do próprio app de alarme (abre o relógio certo, inclusive o do HyperOS). */
    val showIntent: android.app.PendingIntent? = null
)

data class Hour(
    val epochMs: Long,
    val hourLabel: String,
    val tempC: Int,
    val rainProb: Int,
    val isRain: Boolean
)

/** Previsão de um dia (chave yyyy-MM-dd no fuso do aparelho). */
data class DayWeather(
    val dayKey: String,
    val minC: Int,
    val maxC: Int,
    val desc: String,
    val rainProb: Int,
    val isRain: Boolean
)

data class Weather(
    val tempC: Int,
    val desc: String,
    val maxC: Int,
    val minC: Int,
    val hours: List<Hour>,
    val rainAlertEpochMs: Long? = null,
    val rainAlertText: String? = null,
    val heatAlertEpochMs: Long? = null,
    val heatAlertText: String? = null,
    val cityLabel: String = "São Paulo",
    val days: List<DayWeather> = emptyList(),
    val fetchedMs: Long = 0L,
    /** Horas de cada dia (6h, 9h, 12h, 15h, 18h, 21h), chave yyyy-MM-dd. */
    val hoursByDay: Map<String, List<Hour>> = emptyMap()
) {
    fun dayFor(dayKey: String): DayWeather? = days.firstOrNull { it.dayKey == dayKey }
}

data class NewsSourceDef(
    val id: String,
    val name: String,
    val rssUrl: String
)

data class News(
    val sourceId: String,
    val sourceName: String,
    val title: String,
    val link: String,
    val publishedMs: Long
)

data class ContactEntry(
    val id: String,
    val name: String,
    val normalizedName: String,
    val phone: String,
    val digits: String,
    /** Chave estável para favoritar: "contactId:últimos8dígitos". */
    val favKey: String = "",
    val photoUri: String? = null,
    /** Todos os números da pessoa (uma linha por pessoa na busca). */
    val phones: List<String> = emptyList(),
    /** Número com WhatsApp, quando a agenda sabe (null = sem WhatsApp conhecido). */
    val whatsappDigits: String? = null
) {
    val hasWhatsApp: Boolean get() = whatsappDigits != null
}

val ALL_NEWS_SOURCES = listOf(
    NewsSourceDef("g1", "g1", "https://g1.globo.com/rss/g1/"),
    NewsSourceDef("folha", "Folha", "https://feeds.folha.uol.com.br/emcimadahora/rss091.xml"),
    NewsSourceDef("tecnoblog", "Tecnoblog", "https://tecnoblog.net/feed/"),
    NewsSourceDef("ge", "ge", "https://ge.globo.com/rss/ge/"),
    NewsSourceDef("uol", "UOL", "https://rss.home.uol.com.br/index.xml")
)

fun hasCalendarPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun hasContactsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

suspend fun loadContacts(context: Context): List<ContactEntry> = withContext(Dispatchers.IO) {
    if (!hasContactsPermission(context)) return@withContext emptyList()
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
    )

    // Números com WhatsApp (o WhatsApp grava "5511999999999@s.whatsapp.net" na agenda).
    val waByContact = hashMapOf<Long, MutableList<String>>()
    try {
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data.CONTACT_ID, ContactsContract.Data.DATA1),
            "${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf("vnd.android.cursor.item/vnd.com.whatsapp.profile"),
            null
        )?.use { c ->
            while (c.moveToNext()) {
                val digits = c.getString(1)?.substringBefore('@')?.filter { it.isDigit() }.orEmpty()
                if (digits.isNotEmpty()) waByContact.getOrPut(c.getLong(0)) { mutableListOf() } += digits
            }
        }
    } catch (_: Throwable) {
    }

    class Acc(val cid: Long, val name: String, val photo: String?) {
        val phones = linkedMapOf<String, String>() // últimos 8 dígitos -> número como está na agenda
    }
    val byContact = linkedMapOf<Long, Acc>()
    try {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            null
        )?.use { c ->
            while (c.moveToNext()) {
                val cid = c.getLong(0)
                val name = c.getString(1)?.trim().orEmpty()
                val phone = c.getString(2)?.trim().orEmpty()
                if (name.isEmpty() || phone.isEmpty()) continue
                val digits = phone.filter { it.isDigit() }
                if (digits.isEmpty()) continue
                val acc = byContact.getOrPut(cid) { Acc(cid, name, c.getString(3)?.takeIf { it.isNotBlank() }) }
                acc.phones.putIfAbsent(digits.takeLast(8), phone)
            }
        }
    } catch (_: Throwable) {
    }

    byContact.values.map { acc ->
        val phones = acc.phones.values.toList()
        val wa = waByContact[acc.cid].orEmpty()
        // Número principal: o que tem WhatsApp, senão o primeiro.
        val primary = phones.firstOrNull { p ->
            val d = p.filter { it.isDigit() }
            wa.any { it.endsWith(d.takeLast(8)) }
        } ?: phones.first()
        val primaryDigits = primary.filter { it.isDigit() }
        ContactEntry(
            id = acc.cid.toString(),
            name = acc.name,
            normalizedName = normalizeSearchText(acc.name),
            phone = primary,
            digits = primaryDigits,
            favKey = acc.cid.toString(),
            photoUri = acc.photo,
            phones = phones,
            whatsappDigits = wa.firstOrNull { it.endsWith(primaryDigits.takeLast(8)) } ?: wa.firstOrNull()
        )
    }.sortedBy { it.normalizedName }
}

suspend fun loadCalendars(context: Context): List<CalendarAccount> = withContext(Dispatchers.IO) {
    if (!hasCalendarPermission(context)) return@withContext emptyList()
    val projection = arrayOf(
        CalendarContract.Calendars._ID,
        CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
        CalendarContract.Calendars.ACCOUNT_NAME,
        CalendarContract.Calendars.ACCOUNT_TYPE,
        CalendarContract.Calendars.CALENDAR_COLOR,
        CalendarContract.Calendars.VISIBLE,
        CalendarContract.Calendars.IS_PRIMARY
    )
    val result = mutableListOf<CalendarAccount>()
    try {
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            null,
            null,
            "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val display = c.getString(1)?.takeIf { it.isNotBlank() } ?: "Agenda $id"
                val account = c.getString(2).orEmpty()
                val type = c.getString(3).orEmpty()
                val color = c.getInt(4)
                val visible = c.getInt(5) == 1
                val primary = c.getInt(6) == 1
                result += CalendarAccount(
                    id = id,
                    displayName = display,
                    accountName = account,
                    accountType = type,
                    color = color,
                    visible = visible,
                    isPrimary = primary
                )
            }
        }
    } catch (_: Throwable) {
    }
    result
}

suspend fun loadEvents(
    context: Context,
    selectedCalendarIds: Set<Long>,
    calendarFilterConfigured: Boolean
): List<CalEvent> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startMs = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 2)
    val endMs = cal.timeInMillis

    return loadEventsInRange(context, selectedCalendarIds, calendarFilterConfigured, startMs, endMs)
}

suspend fun loadEventsInRange(
    context: Context,
    selectedCalendarIds: Set<Long>,
    calendarFilterConfigured: Boolean,
    startMs: Long,
    endMs: Long
): List<CalEvent> = withContext(Dispatchers.IO) {
    if (!hasCalendarPermission(context)) return@withContext emptyList()
    if (calendarFilterConfigured && selectedCalendarIds.isEmpty()) return@withContext emptyList()

    queryInstances(context, startMs, endMs) { calId, visible ->
        if (calendarFilterConfigured) calId in selectedCalendarIds else visible
    }
}

suspend fun loadCalendarPreviewEvents(
    context: Context,
    daysAhead: Int = 14
): List<CalEvent> = withContext(Dispatchers.IO) {
    if (!hasCalendarPermission(context)) return@withContext emptyList()
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startMs = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, daysAhead)
    val endMs = cal.timeInMillis

    queryInstances(context, startMs, endMs) { _, _ -> true }
        .distinctBy { Triple(it.calendarId, it.id, it.startMs) }
}

private fun queryInstances(
    context: Context,
    startMs: Long,
    endMs: Long,
    allowCalendar: (Long, Boolean) -> Boolean
): List<CalEvent> {
    val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(builder, startMs)
    ContentUris.appendId(builder, endMs)

    val projection = arrayOf(
        CalendarContract.Instances.EVENT_ID,
        CalendarContract.Instances.CALENDAR_ID,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.EVENT_LOCATION,
        CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        CalendarContract.Instances.CALENDAR_COLOR,
        CalendarContract.Instances.VISIBLE,
        CalendarContract.Instances.DESCRIPTION
    )

    val events = mutableListOf<CalEvent>()
    try {
        context.contentResolver.query(
            builder.build(),
            projection,
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val calId = c.getLong(1)
                val visible = c.getInt(9) == 1
                if (!allowCalendar(calId, visible)) continue

                val title = c.getString(2)?.takeIf { it.isNotBlank() } ?: continue
                val begin = c.getLong(3)
                val end = c.getLong(4)
                val allDay = c.getInt(5) == 1
                val location = c.getString(6).orEmpty()
                val calName = c.getString(7).orEmpty()
                val calColor = c.getInt(8)

                events += CalEvent(
                    id = c.getLong(0),
                    calendarId = calId,
                    title = title,
                    startMs = begin,
                    endMs = end,
                    allDay = allDay,
                    location = location,
                    calendarName = calName,
                    calendarColor = calColor,
                    meetingUrl = findMeetingUrl(location, c.getString(10))
                )
            }
        }
    } catch (_: Throwable) {
    }
    return events
}

private fun isClockPackage(context: Context, pkg: String): Boolean {
    if (pkg.contains("clock", ignoreCase = true)) return true
    return try {
        val r = context.packageManager.resolveActivity(
            android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS), 0
        )
        r?.activityInfo?.packageName == pkg
    } catch (_: Throwable) {
        false
    }
}

fun loadNextAlarm(context: Context): AlarmInfo? {
    return try {
        val am = context.getSystemService(AlarmManager::class.java)
        val info = am?.nextAlarmClock ?: return null
        val now = System.currentTimeMillis()
        if (info.triggerTime <= now) return null
        // Só conta alarme de verdade, criado pelo app de relógio. O Calendário da Xiaomi
        // registra um "despertador" técnico à meia-noite (com.miui.action.MIDNIGHT) que
        // aparecia como "Alarme 00:00".
        val creator = info.showIntent?.creatorPackage
        if (creator != null && !isClockPackage(context, creator)) return null
        val trigger = if (isXiaomiClock(creator)) {
            fixXiaomiPreWake(context, info.triggerTime, now)
        } else {
            info.triggerTime
        }
        AlarmInfo(triggerMs = trigger, showIntent = info.showIntent)
    } catch (_: Throwable) {
        null
    }
}

private const val ALARM_PREFS = "linha_alarm"
private const val HOUR_MS = 60 * 60_000L

private fun isXiaomiClock(creator: String?): Boolean {
    val brand = (android.os.Build.MANUFACTURER + " " + android.os.Build.BRAND).lowercase(Locale.ROOT)
    val xiaomi = brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
    if (!xiaomi) return false
    return creator == null || creator == "com.android.deskclock" || creator.contains("miui") ||
        creator.contains("xiaomi")
}

/**
 * O relógio da Xiaomi/HyperOS avisa ao Android um horário 1 h ANTES do alarme (para
 * "acordar" o celular com antecedência). Só na última hora ele troca pelo horário real.
 * Corrige lendo o texto que o próprio relógio grava nos Ajustes e, se não houver,
 * lembrando qual aviso antecipado já vimos.
 */
private fun fixXiaomiPreWake(context: Context, reported: Long, now: Long): Long {
    val prefs = context.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE)
    val formatted = listOf("next_alarm_clock_formatted", "next_alarm_formatted").mapNotNull {
        try {
            android.provider.Settings.System.getString(context.contentResolver, it)
        } catch (_: Throwable) {
            null
        }
    }
    val result = resolveXiaomiAlarm(
        reported = reported,
        now = now,
        formatted = formatted,
        lastPreWake = prefs.getLong("pre_wake", 0L),
        tz = TimeZone.getDefault()
    )
    if (result != reported) prefs.edit().putLong("pre_wake", reported).apply()
    return result
}

/** Lógica pura (testável) da correção do alarme da Xiaomi. */
internal fun resolveXiaomiAlarm(
    reported: Long,
    now: Long,
    formatted: List<String>,
    lastPreWake: Long,
    tz: TimeZone
): Long {
    val shifted = reported + HOUR_MS
    val cal = Calendar.getInstance(tz)
    fun minuteOfDay(ms: Long): Int {
        cal.timeInMillis = ms
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    // 1) O texto do relógio ("7:01", "sex 07:01", "7:01 AM") diz a hora certa.
    for (text in formatted) {
        val m = Regex("""(\d{1,2})[:h.](\d{2})\s*([AaPp]\.?\s*[Mm]\.?)?""").find(text) ?: continue
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        val ampm = m.groupValues[3].lowercase(Locale.ROOT)
        if (ampm.startsWith("p") && h < 12) h += 12
        if (ampm.startsWith("a") && h == 12) h = 0
        val mod = h * 60 + min
        if (mod == minuteOfDay(shifted)) return shifted
        if (mod == minuteOfDay(reported)) return reported
    }
    // 2) Já vimos o aviso antecipado 1 h antes deste horário e ele já passou:
    //    então este é o horário real.
    if (lastPreWake == reported - HOUR_MS && now >= lastPreWake) return reported
    // 3) Senão, é o aviso antecipado.
    return shifted
}

suspend fun loadWeather(context: Context): Weather? = withContext(Dispatchers.IO) {
    val coords = resolveCoarseCoords(context)
    val lat = coords?.first ?: -23.5505
    val lon = coords?.second ?: -46.6333
    val cityLabel = if (coords != null) {
        cityNameFor(context, coords.first, coords.second) ?: "sua região"
    } else {
        "São Paulo · sem localização"
    }

    val url = "https://api.open-meteo.com/v1/forecast" +
        "?latitude=$lat&longitude=$lon" +
        "&current=temperature_2m,weather_code" +
        "&hourly=temperature_2m,precipitation_probability,weather_code" +
        "&daily=temperature_2m_max,temperature_2m_min,weather_code,precipitation_probability_max" +
        // Horários no fuso do celular (o parser lê como hora local). Com "auto" vinham no fuso
        // do lugar, e a previsão por hora ficava deslocada quando os dois não batiam.
        "&forecast_days=8&timezone=" + java.net.URLEncoder.encode(java.util.TimeZone.getDefault().id, "UTF-8")

    val body = httpGet(url) ?: return@withContext null
    val fetchedMs = System.currentTimeMillis()
    val parsed = parseWeather(body, cityLabel, fetchedMs)
    if (parsed != null) {
        try {
            context.getSharedPreferences(WEATHER_PREFS, Context.MODE_PRIVATE).edit()
                .putString("body", body)
                .putString("city", cityLabel)
                .putLong("fetched", fetchedMs)
                .apply()
        } catch (_: Throwable) {
        }
    }
    parsed
}

private const val WEATHER_PREFS = "linha_weather"

/**
 * Última previsão salva, para a home já abrir com clima (sem esperar a rede).
 * Só vale se tiver menos de 12 h.
 */
suspend fun loadCachedWeather(context: Context): Weather? = withContext(Dispatchers.IO) {
    try {
        val prefs = context.getSharedPreferences(WEATHER_PREFS, Context.MODE_PRIVATE)
        val body = prefs.getString("body", null) ?: return@withContext null
        val fetched = prefs.getLong("fetched", 0L)
        if (System.currentTimeMillis() - fetched > 12 * 60 * 60_000L) return@withContext null
        parseWeather(body, prefs.getString("city", null) ?: "sua região", fetched)
    } catch (_: Throwable) {
        null
    }
}

/** Abaixo disso não tem aviso de chuva nem guarda-chuva (Peter: 0% com guarda-chuva era bobeira). */
internal const val RAIN_ALERT_MIN_PROB = 40

/**
 * Chuva "valendo"? Quando o Open-Meteo dá a probabilidade, ela manda: o código do tempo
 * às vezes diz garoa/pancada com 0% de chance, e isso não deve virar guarda-chuva.
 * Só sem probabilidade é que o código do tempo decide.
 */
internal fun isRainLikely(prob: Int?, code: Int, threshold: Int = RAIN_ALERT_MIN_PROB): Boolean {
    if (prob != null) return prob >= threshold
    return code in 51..67 || code in 80..99
}

private fun parseWeather(body: String, cityLabel: String, fetchedMs: Long): Weather? {
    return try {
        val json = JSONObject(body)
        val current = json.getJSONObject("current")
        val tempC = current.getDouble("temperature_2m").roundToInt()
        val wmo = current.getInt("weather_code")

        val daily = json.getJSONObject("daily")
        val dMax = daily.getJSONArray("temperature_2m_max")
        val dMin = daily.getJSONArray("temperature_2m_min")
        val dTime = daily.getJSONArray("time")
        val dCode = daily.optJSONArray("weather_code")
        val dRain = daily.optJSONArray("precipitation_probability_max")
        val days = buildList {
            for (i in 0 until dTime.length()) {
                if (dMax.isNull(i) || dMin.isNull(i)) continue
                val code = dCode?.optInt(i, 0) ?: 0
                val probOrNull = if (dRain == null || dRain.isNull(i)) null else dRain.optInt(i, 0)
                val prob = probOrNull ?: 0
                add(
                    DayWeather(
                        dayKey = dTime.getString(i).take(10),
                        minC = dMin.getDouble(i).roundToInt(),
                        maxC = dMax.getDouble(i).roundToInt(),
                        desc = wmoDescription(code),
                        rainProb = prob,
                        isRain = isRainLikely(probOrNull, code, threshold = 50)
                    )
                )
            }
        }
        val maxC = days.firstOrNull()?.maxC ?: tempC
        val minC = days.firstOrNull()?.minC ?: tempC

        val hourly = json.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val probs = hourly.getJSONArray("precipitation_probability")
        val codes = hourly.getJSONArray("weather_code")

        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
        val nowMs = System.currentTimeMillis()
        val allHours = mutableListOf<Hour>()

        for (i in 0 until times.length()) {
            val epochMs = isoFmt.parse(times.getString(i))?.time ?: continue
            val t = temps.getDouble(i).roundToInt()
            val pOrNull = if (probs.isNull(i)) null else probs.optInt(i, 0)
            val p = pOrNull ?: 0
            val code = codes.optInt(i, 0)
            val isRain = isRainLikely(pOrNull, code, threshold = RAIN_ALERT_MIN_PROB)
            val hourStr = times.getString(i).substring(11, 13).toIntOrNull()?.let { "${it}h" } ?: ""
            allHours += Hour(epochMs, hourStr, t, p, isRain)
        }

        val upcoming = allHours.filter { it.epochMs >= nowMs - 30 * 60_000L }

        // Hoje: mínima/máxima do que ainda falta do dia (a manhã que já passou não conta).
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(nowMs))
        val restOfToday = allHours.filter {
            it.epochMs >= nowMs - 60 * 60_000L &&
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(it.epochMs)) == todayKey
        }
        val daysAdj = if (restOfToday.size >= 2) {
            days.map { d ->
                if (d.dayKey == todayKey) d.copy(
                    minC = minOf(restOfToday.minOf { it.tempC }, tempC),
                    maxC = maxOf(restOfToday.maxOf { it.tempC }, tempC)
                ) else d
            }
        } else days
        val strip = upcoming.filterIndexed { index, _ -> index % 2 == 0 }.take(5)

        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
        }.timeInMillis

        val rainAlert = upcoming.firstOrNull { it.epochMs > nowMs && it.epochMs <= endOfToday && it.isRain }
        val heatAlert = upcoming.firstOrNull { it.epochMs > nowMs && it.epochMs <= endOfToday && it.tempC >= 30 }

        Weather(
            tempC = tempC,
            desc = wmoDescription(wmo),
            maxC = maxC,
            minC = minC,
            hours = strip,
            rainAlertEpochMs = rainAlert?.epochMs,
            rainAlertText = rainAlert?.let { "Chuva provável (${it.rainProb}%)" },
            heatAlertEpochMs = if (rainAlert == null) heatAlert?.epochMs else null,
            heatAlertText = if (rainAlert == null) heatAlert?.let { "Calor de ${it.tempC}° no pico" } else null,
            cityLabel = cityLabel,
            days = daysAdj,
            fetchedMs = fetchedMs,
            hoursByDay = allHours.groupBy {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(it.epochMs))
            }.mapValues { (_, hs) ->
                hs.filter { h -> h.hourLabel.removeSuffix("h").toIntOrNull()?.let { it in 6..21 && it % 3 == 0 } == true }
            }
        )
    } catch (_: Throwable) {
        null
    }
}

/** Nome da cidade pela coordenada (Geocoder do sistema); null se não der. */
@Suppress("DEPRECATION")
private fun cityNameFor(context: Context, lat: Double, lon: Double): String? = try {
    val geo = android.location.Geocoder(context, Locale("pt", "BR"))
    val a = geo.getFromLocation(lat, lon, 1)?.firstOrNull()
    (a?.locality ?: a?.subAdminArea ?: a?.adminArea)?.takeIf { it.isNotBlank() }
} catch (_: Throwable) {
    null
}

private fun resolveCoarseCoords(context: Context): Pair<Double, Double>? {
    if (!hasLocationPermission(context)) return null
    return try {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            val loc = try {
                @Suppress("MissingPermission")
                lm.getLastKnownLocation(p)
            } catch (_: Throwable) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        best?.let { it.latitude to it.longitude }
    } catch (_: Throwable) {
        null
    }
}

private fun wmoDescription(code: Int): String = when (code) {
    0 -> "céu limpo"
    1, 2 -> "poucas nuvens"
    3 -> "nublado"
    45, 48 -> "neblina"
    51, 53, 55 -> "garoa"
    61, 63, 65 -> "chuva"
    66, 67 -> "chuva fria"
    80, 81, 82 -> "pancadas"
    95, 96, 99 -> "trovoada"
    else -> "variável"
}

suspend fun loadNews(enabledSourceIds: Set<String>): List<News> = withContext(Dispatchers.IO) {
    val sources = ALL_NEWS_SOURCES.filter { it.id in enabledSourceIds }
        .ifEmpty { ALL_NEWS_SOURCES.take(3) }

    val items = mutableListOf<News>()
    for (src in sources) {
        try {
            val xml = httpGet(src.rssUrl) ?: continue
            items += parseRss(src, xml)
        } catch (_: Throwable) {
        }
    }
    items.sortedByDescending { it.publishedMs }.take(30)
}

private fun parseRss(src: NewsSourceDef, xml: String): List<News> {
    val out = mutableListOf<News>()
    val factory = XmlPullParserFactory.newInstance()
    factory.isNamespaceAware = false
    val parser = factory.newPullParser()
    parser.setInput(StringReader(xml))

    var inItem = false
    var tag = ""
    var title = ""
    var link = ""
    var pubDate = ""

    var eventType = parser.eventType
    while (eventType != XmlPullParser.END_DOCUMENT) {
        when (eventType) {
            XmlPullParser.START_TAG -> {
                tag = parser.name.lowercase(Locale.ROOT)
                if (tag == "item" || tag == "entry") {
                    inItem = true
                    title = ""
                    link = ""
                    pubDate = ""
                } else if (inItem && tag == "link") {
                    val href = parser.getAttributeValue(null, "href")
                    if (!href.isNullOrBlank()) link = href
                }
            }
            XmlPullParser.TEXT -> {
                if (inItem) {
                    val text = parser.text.orEmpty().trim()
                    when (tag) {
                        "title" -> if (title.isEmpty()) title = text
                        "link" -> if (link.isEmpty()) link = text
                        "pubdate", "published", "updated" -> if (pubDate.isEmpty()) pubDate = text
                    }
                }
            }
            XmlPullParser.END_TAG -> {
                val endTag = parser.name.lowercase(Locale.ROOT)
                if ((endTag == "item" || endTag == "entry") && inItem) {
                    if (title.isNotBlank() && link.isNotBlank()) {
                        out += News(
                            sourceId = src.id,
                            sourceName = src.name,
                            title = title.replace(Regex("\\s+"), " "),
                            link = link,
                            publishedMs = parseRssDate(pubDate)
                        )
                    }
                    inItem = false
                }
                tag = ""
            }
        }
        eventType = parser.next()
    }
    return out.take(10)
}

private val RSS_DATE_FORMATS = listOf(
    "EEE, dd MMM yyyy HH:mm:ss Z",
    "EEE, dd MMM yyyy HH:mm:ss zzz",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss'Z'"
)

private fun parseRssDate(raw: String): Long {
    if (raw.isBlank()) return System.currentTimeMillis()
    for (pattern in RSS_DATE_FORMATS) {
        try {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = fmt.parse(raw)
            if (parsed != null) return parsed.time
        } catch (_: Throwable) {
        }
    }
    return System.currentTimeMillis()
}

private fun httpGet(urlStr: String): String? {
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "LinhaLauncher/0.2")
        }
        if (conn.responseCode in 200..299) {
            val bytes = conn.inputStream.use { it.readBytes() }
            val contentTypeCharset = conn.contentType
                ?.substringAfter("charset=", "")
                ?.substringBefore(';')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val headerProbe = String(bytes, 0, minOf(bytes.size, 256), Charsets.ISO_8859_1)
            val xmlEncoding = Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(headerProbe)?.groupValues?.get(1)
            val charsetName = contentTypeCharset ?: xmlEncoding ?: "UTF-8"
            val charset = try {
                java.nio.charset.Charset.forName(charsetName)
            } catch (_: Throwable) {
                Charsets.UTF_8
            }
            String(bytes, charset)
        } else {
            null
        }
    } catch (_: Throwable) {
        null
    } finally {
        conn?.disconnect()
    }
}
