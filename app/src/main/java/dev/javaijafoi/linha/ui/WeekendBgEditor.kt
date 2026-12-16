package dev.javaijafoi.linha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager

/**
 * Telinha de ajuste da imagem de fundo do sofá: tela cheia, já com o véu do tema e um
 * relógio de mentira por cima para ver a leitura. Arrastar move, pinçar aproxima.
 */
@Composable
fun WeekendBgEditor(
    image: ImageBitmap,
    pal: Pal,
    initial: BgFrame,
    onCancel: () -> Unit,
    onSave: (BgFrame) -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Sem isto a janela do diálogo começa abaixo da barra de status e o rodapé
        // (Cancelar/Centralizar/Usar) sai da tela por essa mesma altura.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { w ->
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                // A imagem passa por baixo das barras; sem isto o sistema pinta a de status de preto.
                w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                @Suppress("DEPRECATION")
                run {
                    w.statusBarColor = android.graphics.Color.TRANSPARENT
                    w.navigationBarColor = android.graphics.Color.TRANSPARENT
                }
                w.attributes = w.attributes.apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        fitInsetsTypes = 0
                    } else {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    }
                }
            }
        }
        var box by remember { mutableStateOf(IntSize.Zero) }
        var frame by remember { mutableStateOf(initial) }
        val iw = image.width.toFloat()
        val ih = image.height.toFloat()
        fun fix(f: BgFrame) = if (box.width > 0) f.clamped(iw, ih, box.width.toFloat(), box.height.toFloat()) else f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { box = it; frame = fix(frame) }
                .weekendBackdrop(image, pal, frame)
                .pointerInput(image) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val z = (frame.zoom * zoom).coerceIn(1f, 4f)
                        val k = BgFrame(frame.x, frame.y, z).scale(iw, ih, w, h)
                        // A imagem acompanha o dedo: o centro anda para o lado oposto.
                        frame = BgFrame(frame.x - pan.x / (k * iw), frame.y - pan.y / (k * ih), z).clamped(iw, ih, w, h)
                    }
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Arraste para mover · pince para aproximar",
                    color = pal.ink,
                    fontFamily = pal.primaryFont,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).fillMaxWidth().weekendClockShade(pal)
                ) {
                    Text(
                        text = "14:32",
                        color = pal.ink,
                        fontFamily = pal.primaryFont,
                        fontSize = 92.sp,
                        fontWeight = when (pal.tema) {
                            dev.javaijafoi.linha.data.Tema.GRADE -> FontWeight.Black
                            dev.javaijafoi.linha.data.Tema.RECREIO -> FontWeight.Bold
                            dev.javaijafoi.linha.data.Tema.CABINE, dev.javaijafoi.linha.data.Tema.PAPEL -> FontWeight.Normal
                            else -> FontWeight.Light
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    EditorButton("Cancelar", pal, filled = false, Modifier.weight(1f)) { onCancel() }
                    EditorButton("Centralizar", pal, filled = false, Modifier.weight(1f)) { frame = fix(BgFrame()) }
                    EditorButton("Usar", pal, filled = true, Modifier.weight(1f)) { onSave(fix(frame)) }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun EditorButton(label: String, pal: Pal, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(gameSkin(pal).corner.coerceAtMost(24.dp))
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (filled) pal.accent else pal.cardBg.copy(alpha = 0.9f).let { if (pal.tema == dev.javaijafoi.linha.data.Tema.CLASSICO) Color(0xE6141519) else it })
            .border(1.dp, if (filled) pal.accent else pal.line, shape)
            .clickable { onClick() }
    ) {
        Text(
            text = pal.t(label),
            color = if (filled) pal.onAccent else pal.ink,
            fontFamily = pal.primaryFont,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
