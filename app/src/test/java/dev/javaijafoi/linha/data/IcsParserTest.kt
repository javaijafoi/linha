package dev.javaijafoi.linha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class IcsParserTest {

    private val feed = IcsFeed(id = -1001L, name = "Microsoft", url = "https://example.com/cal.ics")

    private fun msAt(tzId: String, year: Int, monthZeroBased: Int, day: Int, hour: Int, min: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
            set(year, monthZeroBased, day, hour, min, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun normalizesWebcalSchemeToHttps() {
        assertEquals("https://outlook.office365.com/owa/cal.ics", normalizeIcsUrl("  webcal://outlook.office365.com/owa/cal.ics  "))
        assertEquals("https://outlook.live.com/cal.ics", normalizeIcsUrl("webcals://outlook.live.com/cal.ics"))
    }

    @Test
    fun parsesWindowsTimezoneFoldedLinesAndUtcAndAllDay() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:evt-1
            SUMMARY:Alinhamento\, Microsoft
              Teams
            LOCATION:Sala\; 2
            DTSTART;TZID=E. South America Standard Time:20261202T100000
            DTEND;TZID=E. South America Standard Time:20261202T110000
            END:VEVENT
            BEGIN:VEVENT
            UID:evt-2
            SUMMARY:Feriado
            DTSTART;VALUE=DATE:20261203
            DTEND;VALUE=DATE:20261204
            END:VEVENT
            BEGIN:VEVENT
            UID:evt-3
            SUMMARY:Sync UTC
            DTSTART:20261202T180000Z
            DURATION:PT45M
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val rangeStart = msAt("UTC", 2026, Calendar.DECEMBER, 1, 0, 0)
        val rangeEnd = msAt("UTC", 2026, Calendar.DECEMBER, 5, 0, 0)

        val events = parseIcsEvents(ics, feed, rangeStart, rangeEnd)
        assertEquals(3, events.size)

        val teams = events.first { it.title.contains("Microsoft") }
        assertEquals("Alinhamento, Microsoft Teams", teams.title)
        assertEquals("Sala; 2", teams.location)
        assertEquals(msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 2, 10, 0), teams.startMs)
        assertEquals(msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 2, 11, 0), teams.endMs)

        val allDay = events.first { it.title == "Feriado" }
        assertTrue(allDay.allDay)

        val utcEv = events.first { it.title == "Sync UTC" }
        assertEquals(msAt("UTC", 2026, Calendar.DECEMBER, 2, 18, 0), utcEv.startMs)
        assertEquals(msAt("UTC", 2026, Calendar.DECEMBER, 2, 18, 45), utcEv.endMs)
    }

    @Test
    fun expandsWeeklyRruleAndRespectsExdate() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:rec-1
            SUMMARY:Daily Squad
            DTSTART;TZID=E. South America Standard Time:20261201T093000
            DTEND;TZID=E. South America Standard Time:20261201T100000
            RRULE:FREQ=WEEKLY;BYDAY=TU,TH;COUNT=4
            EXDATE;TZID=E. South America Standard Time:20261203T093000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val rangeStart = msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 1, 0, 0)
        val rangeEnd = msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 15, 0, 0)

        val events = parseIcsEvents(ics, feed, rangeStart, rangeEnd)
        // 4 occurrences (Dec 1 Tue, Dec 3 Thu [excluded], Dec 8 Tue, Dec 10 Thu) -> 3 remaining
        assertEquals(3, events.size)
        val expectedStarts = listOf(
            msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 1, 9, 30),
            msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 8, 9, 30),
            msAt("America/Sao_Paulo", 2026, Calendar.DECEMBER, 10, 9, 30)
        )
        assertEquals(expectedStarts, events.map { it.startMs })
    }
}
