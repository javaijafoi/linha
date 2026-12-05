package dev.javaijafoi.linha.data

import java.util.Calendar

/** Quando o modo fim de semana liga sozinho. */
enum class WeekendSchedule(val key: String, val label: String) {
    MANUAL("manual", "Só quando eu ligar"),
    FDS("fds", "Fim de semana"),
    DIARIO("diario", "Todo dia"),
    LIVRE("livre", "Do meu jeito");

    /** Horário de término sugerido ao trocar para este modo (minutos do dia). */
    val defaultEndMin: Int
        get() = when (this) {
            FDS -> 22 * 60
            DIARIO -> 6 * 60
            else -> 7 * 60
        }

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: MANUAL
    }
}

/** Rodapé da home durante o modo fim de semana. */
enum class WeekendFooter(val key: String, val label: String) {
    HOME("home", "Igual à home"),
    CANTO("canto", "Só ícones no canto");

    companion object {
        fun fromKey(k: String?) = entries.firstOrNull { it.key == k } ?: CANTO
    }
}

/** Ligado/desligado à mão por cima do agendamento. */
enum class WeekendForce { NONE, ON, OFF }

data class WeekendWindow(val startMs: Long, val endMs: Long)

/**
 * Regras do modo fim de semana, sem Android: dá para testar.
 * - FDS: sexta no horário de início até domingo no horário de término.
 * - DIARIO: todo dia do início ao término (passa da meia-noite se término <= início).
 * - LIVRE: igual ao diário, só nos dias escolhidos (dia em que começa).
 */
object Weekend {

    fun windowStartingOn(dayStart: Calendar, s: LauncherSettings): WeekendWindow? {
        val dow = dayStart.get(Calendar.DAY_OF_WEEK)
        val start = plusMinutes(dayStart, s.weekendStartMin)
        return when (s.weekendSchedule) {
            WeekendSchedule.MANUAL -> null
            WeekendSchedule.FDS -> if (dow != Calendar.FRIDAY) null else {
                val sunday = (dayStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 2) }
                WeekendWindow(start, plusMinutes(sunday, s.weekendEndMin))
            }
            WeekendSchedule.DIARIO, WeekendSchedule.LIVRE -> {
                if (s.weekendSchedule == WeekendSchedule.LIVRE && dow !in s.weekendDays) return null
                val endDay = (dayStart.clone() as Calendar).apply {
                    if (s.weekendEndMin <= s.weekendStartMin) add(Calendar.DAY_OF_YEAR, 1)
                }
                WeekendWindow(start, plusMinutes(endDay, s.weekendEndMin))
            }
        }
    }

    /** Janela agendada que contém [nowMs], se houver. */
    fun activeWindow(nowMs: Long, s: LauncherSettings): WeekendWindow? {
        for (back in 0..3) {
            val day = dayStart(nowMs).apply { add(Calendar.DAY_OF_YEAR, -back) }
            val w = windowStartingOn(day, s) ?: continue
            if (nowMs >= w.startMs && nowMs < w.endMs) return w
        }
        return null
    }

    /** Próxima janela que ainda vai começar. */
    fun nextWindow(nowMs: Long, s: LauncherSettings): WeekendWindow? {
        for (fwd in 0..8) {
            val day = dayStart(nowMs).apply { add(Calendar.DAY_OF_YEAR, fwd) }
            val w = windowStartingOn(day, s) ?: continue
            if (w.startMs > nowMs) return w
        }
        return null
    }

    fun isActive(nowMs: Long, s: LauncherSettings): Boolean {
        if (s.weekendForce != WeekendForce.NONE && nowMs < s.weekendForceUntil) {
            return s.weekendForce == WeekendForce.ON
        }
        return activeWindow(nowMs, s) != null
    }

    /** Ligar ou desligar à mão (botão nos Ajustes ou segurar o relógio). */
    fun setManual(on: Boolean, nowMs: Long, s: LauncherSettings): LauncherSettings {
        val window = activeWindow(nowMs, s)
        return when {
            on && window != null -> s.copy(weekendForce = WeekendForce.NONE, weekendForceUntil = 0L)
            on -> s.copy(weekendForce = WeekendForce.ON, weekendForceUntil = Long.MAX_VALUE)
            window != null -> s.copy(weekendForce = WeekendForce.OFF, weekendForceUntil = window.endMs)
            else -> s.copy(weekendForce = WeekendForce.NONE, weekendForceUntil = 0L)
        }
    }

    /** Quando termina o modo ligado agora (null = só quando a pessoa desligar). */
    fun activeUntil(nowMs: Long, s: LauncherSettings): Long? {
        if (s.weekendForce == WeekendForce.ON && nowMs < s.weekendForceUntil) return null
        return activeWindow(nowMs, s)?.endMs
    }

    private fun dayStart(ms: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun plusMinutes(day: Calendar, min: Int): Long = (day.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, min / 60); set(Calendar.MINUTE, min % 60)
    }.timeInMillis
}
