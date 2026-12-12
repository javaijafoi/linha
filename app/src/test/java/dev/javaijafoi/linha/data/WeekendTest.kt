package dev.javaijafoi.linha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WeekendTest {
    // 2026-12-04 é sexta-feira.
    private fun at(day: Int, h: Int, m: Int = 0): Long = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.DECEMBER, day, h, m)
    }.timeInMillis

    private val fds = LauncherSettings(weekendSchedule = WeekendSchedule.FDS)

    @Test
    fun manualNeverTurnsOnAlone() {
        assertFalse(Weekend.isActive(at(5, 12), LauncherSettings()))
    }

    @Test
    fun weekendFromFridayEveningToSundayNight() {
        assertFalse(Weekend.isActive(at(4, 17, 59), fds))
        assertTrue(Weekend.isActive(at(4, 18, 0), fds))
        assertTrue(Weekend.isActive(at(5, 3), fds))
        assertTrue(Weekend.isActive(at(6, 21, 59), fds))
        assertFalse(Weekend.isActive(at(6, 22, 0), fds))
        assertFalse(Weekend.isActive(at(8, 20), fds))
    }

    @Test
    fun dailyCrossesMidnight() {
        val s = LauncherSettings(weekendSchedule = WeekendSchedule.DIARIO, weekendEndMin = 6 * 60)
        assertTrue(Weekend.isActive(at(8, 19), s))
        assertTrue(Weekend.isActive(at(9, 5, 59), s))
        assertFalse(Weekend.isActive(at(9, 6), s))
        assertFalse(Weekend.isActive(at(9, 17), s))
    }

    @Test
    fun customOnlyOnChosenDays() {
        val s = LauncherSettings(
            weekendSchedule = WeekendSchedule.LIVRE,
            weekendStartMin = 20 * 60, weekendEndMin = 23 * 60,
            weekendDays = setOf(Calendar.WEDNESDAY)
        )
        assertTrue(Weekend.isActive(at(9, 21), s)) // quarta
        assertFalse(Weekend.isActive(at(10, 21), s)) // quinta
    }

    @Test
    fun turningOffEarlyLastsUntilWindowEnds() {
        val off = Weekend.setManual(false, at(5, 10), fds)
        assertFalse(Weekend.isActive(at(5, 11), off))
        assertFalse(Weekend.isActive(at(6, 21), off))
        assertTrue(Weekend.isActive(at(11, 19), off)) // sexta seguinte volta sozinho
    }

    @Test
    fun turningOnByHandStaysUntilTurnedOff() {
        val on = Weekend.setManual(true, at(8, 10), fds)
        assertTrue(Weekend.isActive(at(9, 10), on))
        assertNull(Weekend.activeUntil(at(9, 10), on))
        val off = Weekend.setManual(false, at(9, 11), on)
        assertFalse(Weekend.isActive(at(9, 12), off))
    }

    @Test
    fun nextWindowIsNextFriday() {
        assertEquals(at(11, 18), Weekend.nextWindow(at(7, 9), fds)?.startMs)
    }
}
