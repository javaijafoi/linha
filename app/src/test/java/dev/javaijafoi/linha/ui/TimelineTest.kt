package dev.javaijafoi.linha.ui

import dev.javaijafoi.linha.data.AlarmInfo
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.NotifItem
import dev.javaijafoi.linha.data.TomorrowMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimelineTest {

    private fun calAt(hour: Int, minute: Int, addDays: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, addDays)
        }.timeInMillis
    }

    private fun notif(
        key: String,
        pkg: String,
        app: String,
        sender: String,
        text: String,
        postMs: Long
    ) = NotifItem(
        key = key,
        packageName = pkg,
        appName = app,
        sender = sender,
        text = text,
        postTimeMs = postMs,
        contentIntent = null,
        actions = emptyList(),
        dismissible = true
    )

    @Test
    fun filtersPastNotifsByWindowAndExcludesMuted() {
        val now = calAt(15, 50)
        val notifs = listOf(
            notif("k1", "com.wa", "WhatsApp", "Ana", "Antiga", calAt(12, 0)), // 3h50m ago -> hidden for 3h
            notif("k2", "com.wa", "WhatsApp", "Ana", "Recente 1", calAt(15, 30)),
            notif("k3", "com.wa", "WhatsApp", "Ana", "Recente 2", calAt(15, 45)),
            notif("k4", "com.shopee", "Shopee", "Shopee", "Promo", calAt(15, 40))
        )
        val settings = LauncherSettings(
            pastHours = 3,
            groupNotifs = true,
            mutedNotifPackages = setOf("com.shopee")
        )

        val model = buildTimeline(now, settings, notifs, emptyList(), null, null)

        assertEquals(1, model.hiddenPastCount)
        assertEquals(1, model.pastEntries.size)
        assertEquals("Ana", model.pastEntries[0].title)
        assertEquals(2, model.pastEntries[0].count)
        assertTrue(model.pastEntries[0].subtitle.contains("Recente 2"))
    }

    @Test
    fun ungroupedNotifsAppearIndividually() {
        val now = calAt(15, 50)
        val notifs = listOf(
            notif("k1", "com.wa", "WhatsApp", "Ana", "Oi", calAt(15, 30)),
            notif("k2", "com.wa", "WhatsApp", "Ana", "Tudo bem?", calAt(15, 45))
        )
        val settings = LauncherSettings(pastHours = 3, groupNotifs = false)

        val model = buildTimeline(now, settings, notifs, emptyList(), null, null)

        assertEquals(2, model.pastEntries.size)
        assertEquals(1, model.pastEntries[0].count)
        assertEquals(1, model.pastEntries[1].count)
    }

    @Test
    fun filtersEventsStrictlyBySelectedCalendarIds() {
        val now = calAt(10, 0)
        val events = listOf(
            CalEvent(1L, 10L, "Daily Trabalho", calAt(11, 0), calAt(11, 30), false, "Meet", "Trabalho", 0xFF0000),
            CalEvent(2L, 20L, "Dentista Pessoal", calAt(14, 0), calAt(15, 0), false, "", "Pessoal", 0x00FF00)
        )
        val settings = LauncherSettings(
            selectedCalendarIds = setOf(10L),
            calendarFilterConfigured = true
        )

        val model = buildTimeline(now, settings, emptyList(), events, null, null)

        assertEquals(1, model.todayEntries.size)
        assertEquals("Daily Trabalho", model.todayEntries[0].title)
        assertTrue(model.todayEntries[0].isNow)
    }

    @Test
    fun tomorrowEventsRespectNoiteVsSempre() {
        val afternoon = calAt(15, 0)
        val night = calAt(21, 30)
        val events = listOf(
            CalEvent(1L, 10L, "Dentista Amanhã", calAt(9, 0, addDays = 1), calAt(10, 0, addDays = 1), false, "", "Agenda", 0)
        )
        val alarm = AlarmInfo(calAt(6, 40, addDays = 1), "Alarme")

        val afternoonNoite = buildTimeline(
            afternoon,
            LauncherSettings(tomorrowMode = TomorrowMode.NOITE),
            emptyList(),
            events,
            null,
            alarm
        )
        assertFalse(afternoonNoite.showTomorrowFull)
        assertEquals(1, afternoonNoite.tomorrowEntries.size)
        assertEquals(Kind.ALARM, afternoonNoite.tomorrowEntries[0].kind)

        val afternoonSempre = buildTimeline(
            afternoon,
            LauncherSettings(tomorrowMode = TomorrowMode.SEMPRE),
            emptyList(),
            events,
            null,
            alarm
        )
        assertTrue(afternoonSempre.showTomorrowFull)
        assertEquals(2, afternoonSempre.tomorrowEntries.size)

        val nightNoite = buildTimeline(
            night,
            LauncherSettings(tomorrowMode = TomorrowMode.NOITE),
            emptyList(),
            events,
            null,
            alarm
        )
        assertTrue(nightNoite.showTomorrowFull)
        assertEquals(2, nightNoite.tomorrowEntries.size)
    }
}
