package dev.javaijafoi.linha.ui

import dev.javaijafoi.linha.data.AlarmInfo
import dev.javaijafoi.linha.data.CalEvent
import dev.javaijafoi.linha.data.CalendarAccount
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
    fun moreThanTenRowsCollapseOldestIntoAnteriores() {
        val now = calAt(15, 50)
        val notifs = (0 until 14).map { i ->
            notif("k$i", "com.app$i", "App $i", "App $i", "Msg $i", calAt(15, 30) + i * 60_000L)
        } + notif("old", "com.wa", "WhatsApp", "Ana", "Antiga", calAt(10, 0))
        val settings = LauncherSettings(pastHours = 3, groupNotifs = false)

        val model = buildTimeline(now, settings, notifs, emptyList(), null, null)

        assertEquals(10, model.pastEntries.size)
        assertEquals("App 4: Msg 4", model.pastEntries.first().title) // as 10 mais recentes ficam
        assertEquals(5, model.hiddenPastCount) // 1 antiga + 4 que passaram da 10ª
        assertEquals(5, model.hiddenPastEntries.size)
        assertEquals(15, model.allNotifs.size)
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

    @Test
    fun sortCalendarsForPickerPutsCalendarsWithEventsFirst() {
        val cals = listOf(
            CalendarAccount(1L, "Feriados", "feriados@local", "LOCAL", 0, visible = true, isPrimary = false),
            CalendarAccount(2L, "Principal Vazia", "p@local", "LOCAL", 0, visible = true, isPrimary = true),
            CalendarAccount(3L, "Trabalho", "t@local", "LOCAL", 0, visible = true, isPrimary = false),
            CalendarAccount(4L, "Pessoal", "pe@local", "LOCAL", 0, visible = true, isPrimary = false)
        )
        val events = listOf(
            CalEvent(10L, 4L, "Dentista", calAt(10, 0), calAt(11, 0), false, "", "Pessoal", 0),
            CalEvent(11L, 3L, "Daily", calAt(11, 0), calAt(11, 30), false, "", "Trabalho", 0),
            CalEvent(12L, 3L, "Review", calAt(15, 0), calAt(16, 0), false, "", "Trabalho", 0)
        )

        val sorted = sortCalendarsForPicker(cals, events)

        assertEquals(listOf(3L, 4L, 2L, 1L), sorted.map { it.id })
    }

    @Test
    fun formatPreviewWhenFormatsTodayTomorrowAndLaterDays() {
        val now = calAt(10, 0)
        assertEquals("Hoje 15:30", formatPreviewWhen(now, calAt(15, 30), allDay = false))
        assertEquals("Hoje · dia todo", formatPreviewWhen(now, calAt(0, 0), allDay = true))
        assertEquals("Amanhã 09:00", formatPreviewWhen(now, calAt(9, 0, addDays = 1), allDay = false))
        assertEquals("Amanhã · dia todo", formatPreviewWhen(now, calAt(0, 0, addDays = 1), allDay = true))
        val later = formatPreviewWhen(now, calAt(14, 15, addDays = 3), allDay = false)
        assertTrue(later.contains("14:15"))
    }

    @Test
    fun buildsMultiDaySectionsPinnedEmptyDayAndSingleDayFilter() {
        val now = calAt(10, 0)
        val day3Start = calAt(14, 0, addDays = 3)
        val day7Start = calAt(9, 30, addDays = 7)
        val pinnedEmptyKey = dayKeyFor(calAt(0, 0, addDays = 5))
        val events = listOf(
            CalEvent(1L, 10L, "Workshop", day3Start, day3Start + 3_600_000L, false, "Sala A", "Trabalho", 0),
            CalEvent(2L, 10L, "Relatório", day7Start, day7Start + 3_600_000L, false, "", "Trabalho", 0)
        )
        val settings = LauncherSettings(selectedCalendarIds = setOf(10L), calendarFilterConfigured = true)

        val model = buildTimeline(
            nowMs = now,
            settings = settings,
            notifs = emptyList(),
            events = events,
            weather = null,
            alarm = null,
            horizonDays = 14,
            pinnedDayKey = pinnedEmptyKey
        )

        assertEquals(3, model.futureDays.size)
        assertEquals(dayKeyFor(day3Start), model.futureDays[0].dayKey)
        assertEquals("Workshop", model.futureDays[0].entries.single().title)
        assertEquals(pinnedEmptyKey, model.futureDays[1].dayKey)
        assertTrue(model.futureDays[1].entries.isEmpty())
        assertEquals(dayKeyFor(day7Start), model.futureDays[2].dayKey)
        assertTrue(dayKeyFor(day3Start) in model.eventDayKeys)
        assertTrue(dayKeyFor(day7Start) in model.eventDayKeys)

        val filtered = buildSingleDayEntries(dayKeyFor(day7Start), now, settings, events, null)
        assertEquals(1, filtered.size)
        assertEquals("Relatório", filtered[0].title)
        assertTrue(filtered[0].isNow)
    }

    @Test
    fun splitsHiddenOlderNotificationsIntoExpandableList() {
        val now = 1_700_000_000_000L
        val s = LauncherSettings(pastHours = 1, groupNotifs = false)
        val recent = NotifItem("r1", "com.wpp", "WhatsApp", "Ana", "Oi", now - 20 * 60_000L, null, emptyList(), true)
        val older = NotifItem("o1", "com.gmail", "Gmail", "Gmail", "Fatura", now - 3 * 3_600_000L, null, emptyList(), true)

        val model = buildTimeline(now, s, listOf(recent, older), emptyList(), null, null)
        assertEquals(1, model.pastEntries.size)
        assertEquals(1, model.hiddenPastCount)
        assertEquals(1, model.hiddenPastEntries.size)
        assertTrue(model.hiddenPastEntries.first().title.contains("Fatura"))
    }
}
