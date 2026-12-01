package dev.javaijafoi.linha.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import dev.javaijafoi.linha.data.Bg
import dev.javaijafoi.linha.data.FontChoice
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.TimeFont

data class Pal(
    val accent: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val cardBg: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val dim: Color,
    val rain: Color,
    val primaryFont: FontFamily,
    val timeFont: FontFamily,
    val useLightSerifHeading: Boolean
) {
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(bgTop, bgBottom, Color.Black))
}

fun paletteFor(settings: LauncherSettings): Pal {
    val accent = Color(settings.accent.hex)
    val (bgTop, bgBottom) = when (settings.bg) {
        Bg.PRETO -> Color.Black to Color.Black
        Bg.GRAFITE -> Color(0xFF131518) to Color(0xFF131518)
        Bg.NOITE -> Color(0xFF0D1626) to Color(0xFF05080D)
    }
    val primaryFont = when (settings.font) {
        FontChoice.INTER -> FontFamily.SansSerif
        FontChoice.GROTESK -> FontFamily.SansSerif
        FontChoice.MONO -> FontFamily.Monospace
        FontChoice.SERIFA -> FontFamily.Serif
    }
    val timeFont = when (settings.timeFont) {
        TimeFont.MONO -> FontFamily.Monospace
        TimeFont.IGUAL -> primaryFont
    }
    return Pal(
        accent = accent,
        bgTop = bgTop,
        bgBottom = bgBottom,
        cardBg = Color(0x12FFFFFF),
        line = Color(0xFF2A2A2A),
        ink = Color(0xFFF2F2F2),
        muted = Color(0xFF9A9A9A),
        dim = Color(0xFF666666),
        rain = Color(0xFF7FB6FF),
        primaryFont = primaryFont,
        timeFont = timeFont,
        useLightSerifHeading = settings.font == FontChoice.SERIFA
    )
}
