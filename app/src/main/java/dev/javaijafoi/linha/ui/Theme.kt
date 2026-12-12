package dev.javaijafoi.linha.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.javaijafoi.linha.R
import dev.javaijafoi.linha.data.Bg
import dev.javaijafoi.linha.data.FontChoice
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.Tema
import dev.javaijafoi.linha.data.TimeFont
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    val useLightSerifHeading: Boolean,
    val tema: Tema = Tema.CLASSICO,
    /** Fundo claro: texto escuro e ícones escuros na barra de status. */
    val isLight: Boolean = false,
    /** Painéis, folhas e caixas por cima do fundo. */
    val surface: Color = Color(0xFF141519),
    val sheet: Color = Color(0xFF1A1B1E),
    /** Texto sobre a cor de destaque. */
    val onAccent: Color = Color.Black,
    /** Selo de contagem (+3). */
    val chip: Color = Color(0xFF252525),
    /** Raio dos cartões/botões do tema. */
    val corner: Dp = 12.dp,
    /** Cabine: tudo em maiúsculas. */
    val upper: Boolean = false,
    val titleSp: Float = 14f,
    val timeSp: Float = 11f,
    val timeBold: Boolean = false,
    /** Grade: o "agora" vira um bloco cheio. */
    val nowBlock: Boolean = false,
    /** Recreio: cartões cheios com uma cor por tipo (agenda/recado/tempo/alarme). */
    val kindCards: Boolean = false,
    val cardEvent: Color = Color.Unspecified,
    val cardNotif: Color = Color.Unspecified,
    val cardWeather: Color = Color.Unspecified,
    val cardAlarm: Color = Color.Unspecified,
    val onCard: Color = Color.Unspecified
) {
    val backgroundBrush: Brush
        get() = if (isLight || tema != Tema.CLASSICO) Brush.verticalGradient(listOf(bgTop, bgBottom))
        else Brush.verticalGradient(listOf(bgTop, bgBottom, Color.Black))

    /** Texto do tema (maiúsculo na Cabine). */
    fun t(s: String): String = if (upper) s.uppercase() else s
}

// Fontes empacotadas no app (variáveis: um arquivo cobre os pesos usados).
private fun family(res: Int) = FontFamily(listOf(300, 400, 500, 600, 700, 800, 900).map { Font(res, FontWeight(it)) })
val InterFamily = family(R.font.inter)
val GroteskFamily = family(R.font.space_grotesk)
val MonoFamily = family(R.font.jetbrains_mono)
val SerifFamily = family(R.font.newsreader)

fun paletteFor(settings: LauncherSettings): Pal = when (settings.tema) {
    Tema.CLASSICO -> classicPalette(settings)
    Tema.PAPEL -> Pal(
        accent = Color(0xFFB3261E), bgTop = Color(0xFFF3EEE4), bgBottom = Color(0xFFEDE6D9),
        cardBg = Color(0xFFE9E1D2), line = Color(0xFFD6CEBF), ink = Color(0xFF1C1A17),
        muted = Color(0xFF5E574D), dim = Color(0xFF6E665B), rain = Color(0xFF1F4E8C),
        primaryFont = SerifFamily, timeFont = SerifFamily, useLightSerifHeading = true,
        tema = Tema.PAPEL, isLight = true, surface = Color(0xFFE9E1D2), sheet = Color(0xFFF7F3EB),
        onAccent = Color.White, chip = Color(0xFFDCD3C3), corner = 4.dp,
        titleSp = 16.5f, timeSp = 13f
    )
    Tema.CABINE -> Pal(
        accent = Color(0xFFFFB000), bgTop = Color(0xFF0A0B0A), bgBottom = Color(0xFF0A0B0A),
        cardBg = Color(0xFF121311), line = Color(0xFF3A3A36), ink = Color(0xFFE8E4D8),
        muted = Color(0xFFA39E90), dim = Color(0xFF8A8578), rain = Color(0xFF7FB6FF),
        primaryFont = MonoFamily, timeFont = MonoFamily, useLightSerifHeading = false,
        tema = Tema.CABINE, surface = Color(0xFF121311), sheet = Color(0xFF121311),
        onAccent = Color(0xFF0A0B0A), chip = Color(0xFF2A2A26), corner = 0.dp, upper = true,
        titleSp = 13.5f, timeSp = 12f, timeBold = true
    )
    Tema.RECREIO -> Pal(
        accent = Color(0xFFFFD25A), bgTop = Color(0xFF241B35), bgBottom = Color(0xFF1C152A),
        cardBg = Color(0xFF3A2E52), line = Color(0xFF4A3D66), ink = Color(0xFFFFF6E8),
        muted = Color(0xFFCFC3E0), dim = Color(0xFFB4A8C8), rain = Color(0xFF9AD8FF),
        primaryFont = GroteskFamily, timeFont = GroteskFamily, useLightSerifHeading = false,
        tema = Tema.RECREIO, surface = Color(0xFF3A2E52), sheet = Color(0xFF2E2442),
        onAccent = Color(0xFF1E1530), chip = Color(0xFF1E1530), corner = 22.dp,
        titleSp = 16f, timeSp = 13f, timeBold = true, kindCards = true,
        cardEvent = Color(0xFFFFD25A), cardNotif = Color(0xFFFF9EBB),
        cardWeather = Color(0xFF9AD8FF), cardAlarm = Color(0xFF9BE7B8), onCard = Color(0xFF1E1530)
    )
    Tema.GRADE -> Pal(
        accent = Color(0xFFD9001B), bgTop = Color(0xFFF4F4F1), bgBottom = Color(0xFFF4F4F1),
        cardBg = Color(0xFFE6E6E2), line = Color(0xFFCFCFCA), ink = Color(0xFF111111),
        muted = Color(0xFF555555), dim = Color(0xFF666666), rain = Color(0xFF0B4FA8),
        primaryFont = InterFamily, timeFont = InterFamily, useLightSerifHeading = false,
        tema = Tema.GRADE, isLight = true, surface = Color(0xFFE6E6E2), sheet = Color(0xFFFFFFFF),
        onAccent = Color.White, chip = Color(0xFF111111), corner = 0.dp,
        titleSp = 17f, timeSp = 16f, timeBold = true, nowBlock = true
    )
}

private fun classicPalette(settings: LauncherSettings): Pal {
    val accent = Color(settings.accent.hex)
    val (bgTop, bgBottom) = when (settings.bg) {
        Bg.PRETO -> Color.Black to Color.Black
        Bg.GRAFITE -> Color(0xFF131518) to Color(0xFF131518)
        Bg.NOITE -> Color(0xFF0D1626) to Color(0xFF05080D)
    }
    val primaryFont = when (settings.font) {
        FontChoice.INTER -> InterFamily
        FontChoice.GROTESK -> GroteskFamily
        FontChoice.MONO -> MonoFamily
        FontChoice.SERIFA -> SerifFamily
    }
    val timeFont = when (settings.timeFont) {
        TimeFont.MONO -> MonoFamily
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

/**
 * Telas que continuam escuras em qualquer tema (Ajustes, assistente, notícias,
 * modo fim de semana): nos temas claros troca a tinta por clara, mantendo a fonte.
 */
fun Pal.forDarkUi(): Pal = if (!isLight) this else copy(
    accent = Color(0xFFFF6B5E), bgTop = Color.Black, bgBottom = Color.Black,
    cardBg = Color(0x12FFFFFF), line = Color(0xFF2A2A2A), ink = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9A), dim = Color(0xFF666666), rain = Color(0xFF7FB6FF),
    isLight = false, surface = Color(0xFF141519), sheet = Color(0xFF1A1B1E),
    onAccent = Color.Black, chip = Color(0xFF252525)
)
