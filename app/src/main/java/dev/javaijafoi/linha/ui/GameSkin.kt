package dev.javaijafoi.linha.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.javaijafoi.linha.data.Tema

/** Bolhas: cada tema desenha as suas de um jeito. */
enum class BubbleLook { VIDRO, PAPEL, ANEL, BALA, DISCO }

/**
 * A "cara" dos jogos do fim de semana em cada tema: tabuleiro, casas, marcas
 * da Palavra, cores do Sudoku, rampa do Somar, cores do Cores e estilo das bolhas.
 * Texto sobre cor (onMark, onTileHot) foi conferido para dar 4,5:1 ou mais.
 */
data class GameSkin(
    val board: Color,
    val cell: Color,
    val key: Color,
    val keyOut: Color,
    val onKey: Color,
    val onKeyOut: Color,
    val related: Color,
    val gridThin: Color,
    val gridThick: Color,
    val good: Color,
    val maybe: Color,
    val out: Color,
    val onMark: Color,
    val onOut: Color,
    /** Sudoku: número com erro, certo e "talvez". */
    val bad: Color,
    val ok: Color,
    val unsure: Color,
    val tileEmpty: Color,
    val tileLow: Color,
    val tileHot: Color,
    val onTileLow: Color,
    val onTileHot: Color,
    val flow: List<Color>,
    val flowDone: Color,
    val bubble: BubbleLook,
    val bubbleColors: List<Color>,
    val bubbleRim: Color,
    val bubblePopped: Color,
    val timer: Color,
    val overlay: Color,
    val button: Color,
    val corner: Dp,
    val smallCorner: Dp
)

fun gameSkin(pal: Pal): GameSkin = when (pal.tema) {
    Tema.CLASSICO -> GameSkin(
        board = Color(0xFF16161A), cell = Color(0xFF222227), key = Color(0xFF34343A), keyOut = Color(0xFF1B1B1F),
        onKey = pal.ink, onKeyOut = pal.dim, related = Color.White.copy(alpha = 0.05f),
        gridThin = pal.line, gridThick = Color(0xFF5A5A62),
        good = Color(0xFF4E9F5D), maybe = Color(0xFFC29A3A), out = Color(0xFF2A2A2F), onMark = pal.ink, onOut = pal.ink,
        bad = Color(0xFFE0806F), ok = Color(0xFF6FBF7E), unsure = Color(0xFFE2C062),
        tileEmpty = Color(0xFF222227), tileLow = Color(0xFF34343B), tileHot = pal.accent,
        onTileLow = pal.ink, onTileHot = Color.Black,
        flow = listOf(
            Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFFFFD54F), Color(0xFF81C784),
            Color(0xFFBA68C8), Color(0xFFFF8A65), Color(0xFF4DD0E1), Color(0xFFF48FB1)
        ),
        flowDone = Color.White.copy(alpha = 0.55f),
        bubble = BubbleLook.VIDRO, bubbleColors = listOf(Color(0xFF3A3A3F), Color(0xFF17171A)),
        bubbleRim = Color(0xFF5A5A60), bubblePopped = Color(0xFF38383C),
        timer = Color.White.copy(alpha = 0.7f), overlay = Color(0xEE141417), button = Color(0xFF33333A),
        corner = 14.dp, smallCorner = 8.dp
    )
    // Marta: papel e tinta. Casas cor de papel com fio de tinta; marcas em cores de gravura.
    Tema.PAPEL -> GameSkin(
        board = Color(0xFFE9E1D2), cell = Color(0xFFF7F3EB), key = Color(0xFFE2D9C8), keyOut = Color(0xFFF3EEE4),
        onKey = Color(0xFF1C1A17), onKeyOut = Color(0xFF8A8276), related = Color(0xFF1C1A17).copy(alpha = 0.06f),
        gridThin = Color(0xFFCFC5B3), gridThick = Color(0xFF1C1A17),
        good = Color(0xFF2F6B3A), maybe = Color(0xFF8A5A00), out = Color(0xFFB9AF9E), onMark = Color.White, onOut = Color(0xFF1C1A17),
        bad = Color(0xFFB3261E), ok = Color(0xFF2F6B3A), unsure = Color(0xFF8A5A00),
        tileEmpty = Color(0xFFE2D9C8), tileLow = Color(0xFFF7F3EB), tileHot = Color(0xFFB3261E),
        onTileLow = Color(0xFF1C1A17), onTileHot = Color.White,
        flow = listOf(
            Color(0xFFB3261E), Color(0xFF1F4E8C), Color(0xFF2F6B3A), Color(0xFF8A5A00),
            Color(0xFF5B3A7A), Color(0xFF1C1A17), Color(0xFF0E6B6B), Color(0xFFA0476E)
        ),
        flowDone = Color(0xFFF3EEE4),
        bubble = BubbleLook.PAPEL, bubbleColors = listOf(Color(0xFFF7F3EB)),
        bubbleRim = Color(0xFF1C1A17), bubblePopped = Color(0xFFB9AF9E),
        timer = Color(0xFF1C1A17), overlay = Color(0xF2F7F3EB), button = Color(0xFF1C1A17),
        corner = 4.dp, smallCorner = 2.dp
    )
    // Kenji: painel. Preto, caixas retas de 1 px, anéis de instrumento, âmbar e verde.
    Tema.CABINE -> GameSkin(
        board = Color(0xFF0A0B0A), cell = Color(0xFF121311), key = Color(0xFF121311), keyOut = Color(0xFF0A0B0A),
        onKey = Color(0xFFE8E4D8), onKeyOut = Color(0xFF5C5950), related = Color(0xFFFFB000).copy(alpha = 0.07f),
        gridThin = Color(0xFF2A2A26), gridThick = Color(0xFFA39E90),
        good = Color(0xFF7BE08F), maybe = Color(0xFFFFB000), out = Color(0xFF2A2A26), onMark = Color(0xFF0A0B0A), onOut = Color(0xFFA39E90),
        bad = Color(0xFFFF5A4A), ok = Color(0xFF7BE08F), unsure = Color(0xFFFFB000),
        tileEmpty = Color(0xFF121311), tileLow = Color(0xFF1E1F1C), tileHot = Color(0xFFFFB000),
        onTileLow = Color(0xFFE8E4D8), onTileHot = Color(0xFF0A0B0A),
        flow = listOf(
            Color(0xFFFFB000), Color(0xFF7BE08F), Color(0xFF7FB6FF), Color(0xFFFF5A4A),
            Color(0xFFE8E4D8), Color(0xFFC792EA), Color(0xFF4DD0E1), Color(0xFFFF8A3D)
        ),
        flowDone = Color(0xFF0A0B0A),
        bubble = BubbleLook.ANEL, bubbleColors = listOf(Color(0xFF121311)),
        bubbleRim = Color(0xFF5C5950), bubblePopped = Color(0xFF2A2A26),
        timer = Color(0xFFE8E4D8), overlay = Color(0xF20A0B0A), button = Color(0xFFFFB000),
        corner = 0.dp, smallCorner = 0.dp
    )
    // Bia: balas coloridas, cantos bem redondos, texto escuro sobre cor.
    Tema.RECREIO -> GameSkin(
        board = Color(0xFF2E2442), cell = Color(0xFF3A2E52), key = Color(0xFF4A3D66), keyOut = Color(0xFF2E2442),
        onKey = Color(0xFFFFF6E8), onKeyOut = Color(0xFF8E82A6), related = Color(0xFFFFF6E8).copy(alpha = 0.07f),
        gridThin = Color(0xFF4A3D66), gridThick = Color(0xFFCFC3E0),
        good = Color(0xFF9BE7B8), maybe = Color(0xFFFFD25A), out = Color(0xFF1C152A), onMark = Color(0xFF1E1530), onOut = Color(0xFFFFF6E8),
        bad = Color(0xFFFF9EBB), ok = Color(0xFF9BE7B8), unsure = Color(0xFFFFD25A),
        tileEmpty = Color(0xFF3A2E52), tileLow = Color(0xFF9AD8FF), tileHot = Color(0xFFFF9EBB),
        onTileLow = Color(0xFF1E1530), onTileHot = Color(0xFF1E1530),
        flow = listOf(
            Color(0xFFFF9EBB), Color(0xFFFFD25A), Color(0xFF9BE7B8), Color(0xFF9AD8FF),
            Color(0xFFC9B6FF), Color(0xFFFFB38A), Color(0xFF7FE3E0), Color(0xFFFFF6E8)
        ),
        flowDone = Color(0xFF1E1530),
        bubble = BubbleLook.BALA,
        bubbleColors = listOf(Color(0xFFFF9EBB), Color(0xFFFFD25A), Color(0xFF9BE7B8), Color(0xFF9AD8FF), Color(0xFFC9B6FF)),
        bubbleRim = Color(0xFF1E1530), bubblePopped = Color(0xFF4A3D66),
        timer = Color(0xFFFFF6E8), overlay = Color(0xF23A2E52), button = Color(0xFFFFD25A),
        corner = 22.dp, smallCorner = 14.dp
    )
    // Ingrid: só preto, branco e um vermelho. Discos chapados, grade de traço forte.
    Tema.GRADE -> GameSkin(
        board = Color(0xFFFFFFFF), cell = Color(0xFFFFFFFF), key = Color(0xFFE6E6E2), keyOut = Color(0xFFF4F4F1),
        onKey = Color(0xFF111111), onKeyOut = Color(0xFF9A9A96), related = Color(0xFF111111).copy(alpha = 0.06f),
        gridThin = Color(0xFFCFCFCA), gridThick = Color(0xFF111111),
        good = Color(0xFF111111), maybe = Color(0xFFD9001B), out = Color(0xFFCFCFCA), onMark = Color.White, onOut = Color(0xFF111111),
        bad = Color(0xFFD9001B), ok = Color(0xFF0B4FA8), unsure = Color(0xFF6B6B6B),
        tileEmpty = Color(0xFFE6E6E2), tileLow = Color(0xFFFFFFFF), tileHot = Color(0xFF111111),
        onTileLow = Color(0xFF111111), onTileHot = Color.White,
        flow = listOf(
            Color(0xFFD9001B), Color(0xFF111111), Color(0xFF0B4FA8), Color(0xFFF2B600),
            Color(0xFF00875A), Color(0xFF7A7A76), Color(0xFF6A1B9A), Color(0xFFE5631A)
        ),
        flowDone = Color.White,
        bubble = BubbleLook.DISCO, bubbleColors = listOf(Color(0xFF111111)),
        bubbleRim = Color(0xFF111111), bubblePopped = Color(0xFFCFCFCA),
        timer = Color(0xFF111111), overlay = Color(0xF7FFFFFF), button = Color(0xFF111111),
        corner = 0.dp, smallCorner = 0.dp
    )
}

/** Escolhe a tinta (clara ou escura) que mais contrasta com o fundo. */
fun inkOn(bg: Color, light: Color, dark: Color): Color {
    fun lum(c: Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    val b = lum(bg)
    val cl = (maxOf(lum(light), b) + 0.05f) / (minOf(lum(light), b) + 0.05f)
    val cd = (maxOf(lum(dark), b) + 0.05f) / (minOf(lum(dark), b) + 0.05f)
    return if (cl >= cd) light else dark
}

private fun lin(c: Float): Float = if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
