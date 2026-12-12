package dev.javaijafoi.linha.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class XiaomiAlarmTest {
    private val tz = TimeZone.getTimeZone("America/Sao_Paulo")
    private val hour = 3_600_000L

    private fun at(h: Int, m: Int, day: Int = 5): Long = Calendar.getInstance(tz).apply {
        clear(); set(2026, Calendar.DECEMBER, day, h, m)
    }.timeInMillis

    @Test fun preWakeWithoutTextAddsOneHour() {
        // 01:00: relógio avisa 06:01, alarme real é 07:01.
        val r = resolveXiaomiAlarm(at(6, 1), at(1, 0), emptyList(), 0L, tz)
        assertEquals(at(7, 1), r)
    }

    @Test fun formattedTextWins() {
        assertEquals(at(7, 1), resolveXiaomiAlarm(at(6, 1), at(1, 0), listOf("sex 07:01"), 0L, tz))
        assertEquals(at(7, 1), resolveXiaomiAlarm(at(6, 1), at(1, 0), listOf("7:01 AM"), 0L, tz))
        // Alarme novo, criado para daqui a 30 min: o relógio já manda o horário real.
        assertEquals(at(1, 30), resolveXiaomiAlarm(at(1, 30), at(1, 0), listOf("01:30"), 0L, tz))
    }

    @Test fun staleTextIsIgnored() {
        val r = resolveXiaomiAlarm(at(6, 1), at(1, 0), listOf("07:25"), 0L, tz)
        assertEquals(at(7, 1), r)
    }

    @Test fun realTimeAfterPreWakeFired() {
        // 06:10: o aviso das 06:01 já disparou e o relógio passou a informar 07:01.
        val r = resolveXiaomiAlarm(at(7, 1), at(6, 10), emptyList(), at(6, 1), tz)
        assertEquals(at(7, 1), r)
    }

    @Test fun oldPreWakeDoesNotConfuseNextDay() {
        val r = resolveXiaomiAlarm(at(6, 1, day = 6), at(20, 0), emptyList(), at(6, 1), tz)
        assertEquals(at(7, 1, day = 6), r)
    }
}
