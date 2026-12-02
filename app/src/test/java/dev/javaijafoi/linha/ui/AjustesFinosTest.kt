package dev.javaijafoi.linha.ui

import dev.javaijafoi.linha.data.findMeetingUrl
import dev.javaijafoi.linha.data.normalizeSearchText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AjustesFinosTest {
    @Test
    fun buscaIgnoraEmoji() {
        assertTrue(normalizeSearchText("❤️❤️ Helena").startsWith("helena"))
        assertEquals("jose", normalizeSearchText("José"))
    }

    @Test
    fun tituloSoPontuacao() {
        assertEquals("(sem título)", cleanEventTitle("."))
        assertEquals("Almoço", cleanEventTitle(" Almoço "))
    }

    @Test
    fun nomeDaAgenda() {
        assertEquals("Teams", shortCalendarLabel("Reuniões do Microsoft Teams"))
        assertEquals("", shortCalendarLabel("Calendar"))
        assertEquals("", shortCalendarLabel("peter@gmail.com"))
        assertEquals("Trabalho", shortCalendarLabel("Trabalho"))
    }

    @Test
    fun linkDeReuniao() {
        val d = "Entre: <https://teams.microsoft.com/l/meetup-join/19%3ameeting_abc/0?context=x> obrigado"
        assertTrue(findMeetingUrl(null, d)!!.startsWith("https://teams.microsoft.com/l/meetup-join/19"))
        assertNull(findMeetingUrl("Sala 3", "nada"))
    }
}
