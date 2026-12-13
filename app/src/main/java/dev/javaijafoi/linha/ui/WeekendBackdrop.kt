package dev.javaijafoi.linha.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.javaijafoi.linha.data.WeekendBg

/*
 * Imagem de fundo da tela do sofá, com a proteção "Recomendado" aprovada no mock
 * (https://claude.ai/artifact/VyzFSvuAC4rJxdFSnGcvFR):
 *  - véu da cor de fundo do tema, 40%, na tela toda (a imagem continua aparecendo);
 *  - faixa suave no topo (data) e uma sombra elíptica atrás do relógio (weekendClockShade);
 *  - texto pequeno na tinta do tema em vez do cinza e cartões dos jogos levemente translúcidos (WeekendScreen).
 * Medido nas 40 combinações do mock (8 imagens x 5 temas): texto pequeno sempre acima de 4,5:1.
 */

/** Opacidade do véu na tela toda. */
const val WEEKEND_VEIL = 0.40f
/** Opacidade da sombra local atrás do relógio e da data. */
const val WEEKEND_SHADE = 0.65f

/** Carrega a imagem guardada; recarrega quando o carimbo muda. null = sem imagem. */
@Composable
fun rememberWeekendBg(stamp: Long): ImageBitmap? {
    val context = LocalContext.current
    return rememberImageFile(if (stamp == 0L) null else WeekendBg.file(context), stamp)
}

/** Carrega um arquivo de imagem no tamanho da tela; key muda = recarrega. */
@Composable
fun rememberImageFile(file: java.io.File?, key: Any?, maxSidePx: Int = 0): ImageBitmap? {
    val context = LocalContext.current
    val img by produceState<ImageBitmap?>(initialValue = null, file, key, maxSidePx) {
        value = if (file == null) null else {
            val dm = context.resources.displayMetrics
            val side = if (maxSidePx > 0) maxSidePx else maxOf(dm.widthPixels, dm.heightPixels)
            WeekendBg.load(file, side)?.asImageBitmap()
        }
    }
    return img
}

/** Enquadramento: centro (x, y em 0..1 da imagem) e zoom (1 = cobre a tela). */
data class BgFrame(val x: Float = 0.5f, val y: Float = 0.5f, val zoom: Float = 1f) {
    /** Pixels da tela por pixel da imagem. */
    fun scale(iw: Float, ih: Float, w: Float, h: Float) = maxOf(w / iw, h / ih) * zoom

    /** Mantém o recorte dentro da imagem (nunca aparece borda vazia). */
    fun clamped(iw: Float, ih: Float, w: Float, h: Float): BgFrame {
        val z = zoom.coerceIn(1f, 4f)
        val k = maxOf(w / iw, h / ih) * z
        val hx = (w / k / iw / 2f).coerceAtMost(0.5f)
        val hy = (h / k / ih / 2f).coerceAtMost(0.5f)
        return BgFrame(x.coerceIn(hx, 1f - hx), y.coerceIn(hy, 1f - hy), z)
    }
}

/** Fundo da tela toda: cor do tema, imagem cobrindo (no enquadramento escolhido), véu e faixa do topo. */
fun Modifier.weekendBackdrop(image: ImageBitmap, pal: Pal, frame: BgFrame = BgFrame()): Modifier = drawBehind {
    val base = pal.bgTop
    drawRect(base)
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind
    val iw = image.width.toFloat()
    val ih = image.height.toFloat()
    val f = frame.clamped(iw, ih, w, h)
    val k = f.scale(iw, ih, w, h)
    val sw = (w / k).coerceAtMost(iw)
    val sh = (h / k).coerceAtMost(ih)
    val sx = (f.x * iw - sw / 2f).coerceIn(0f, iw - sw)
    val sy = (f.y * ih - sh / 2f).coerceIn(0f, ih - sh)
    drawImage(
        image = image,
        srcOffset = IntOffset(sx.toInt(), sy.toInt()),
        srcSize = IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)),
        dstSize = IntSize(w.toInt(), h.toInt()),
        filterQuality = FilterQuality.Medium
    )
    drawRect(base.copy(alpha = WEEKEND_VEIL))
    val top = 150.dp.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            0f to base.copy(alpha = WEEKEND_SHADE),
            1f to base.copy(alpha = 0f),
            startY = 0f,
            endY = top
        ),
        size = Size(w, top)
    )
}

/** Sombra elíptica, da cor do tema, atrás do relógio e do "de boa até…". */
fun Modifier.weekendClockShade(pal: Pal): Modifier = drawBehind {
    val base = pal.bgTop
    val c = Offset(size.width / 2f, size.height / 2f)
    val rx = size.width * 0.85f
    val ry = (size.height * 0.55f).coerceIn(140.dp.toPx(), 230.dp.toPx())
    scale(scaleX = 1f, scaleY = ry / rx, pivot = c) {
        drawRect(
            brush = Brush.radialGradient(
                0f to base.copy(alpha = WEEKEND_SHADE),
                0.5f to base.copy(alpha = WEEKEND_SHADE),
                1f to base.copy(alpha = 0f),
                center = c,
                radius = rx
            ),
            topLeft = Offset(c.x - rx, c.y - rx),
            size = Size(rx * 2f, rx * 2f)
        )
    }
}
