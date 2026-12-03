package dev.javaijafoi.linha.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import dev.javaijafoi.linha.LinhaApp
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.IconBg
import dev.javaijafoi.linha.data.IconColor
import dev.javaijafoi.linha.data.IconFallback
import dev.javaijafoi.linha.data.IconOverride
import dev.javaijafoi.linha.data.IconStyle
import dev.javaijafoi.linha.data.LauncherSettings

private val grayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Como o ícone deste app vai aparecer, já resolvendo estilo geral, escolha à mão e fallback. */
fun resolveIcon(app: AppEntry, s: LauncherSettings, force: IconOverride? = null): IconOverride? {
    val wanted = force ?: s.iconOverrides[app.packageName]
        ?: if (s.iconStyle == IconStyle.MONO) IconOverride.MONO else IconOverride.ORIGINAL
    return when (wanted) {
        IconOverride.ORIGINAL -> if (app.icon != null) IconOverride.ORIGINAL else IconOverride.LETRA
        IconOverride.LETRA -> IconOverride.LETRA
        IconOverride.MONO -> when {
            app.mono != null -> IconOverride.MONO
            // Escolhido à mão: mostra a letra. Pelo estilo geral: segue o fallback dos Ajustes.
            force != null || s.iconOverrides[app.packageName] == IconOverride.MONO -> IconOverride.LETRA
            s.iconFallback == IconFallback.CINZA && app.icon != null -> null // null = original em cinza
            else -> IconOverride.LETRA
        }
    }
}

/**
 * Ícone de um app em qualquer lugar do Linha (gaveta, rodapé, menus).
 * [shape] é o recorte do ícone original; estilos de uma cor usam círculo.
 */
@Composable
fun AppIcon(
    app: AppEntry,
    pal: Pal,
    size: Dp,
    shape: Shape = CircleShape,
    force: IconOverride? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current.applicationContext as LinhaApp
    val s by ctx.settingsStore.state.collectAsState()
    val tint = if (s.iconColor == IconColor.DESTAQUE) pal.accent else pal.ink
    val withBg = s.iconBg == IconBg.CIRCULO
    val bgColor = if (s.iconColor == IconColor.DESTAQUE) pal.accent.copy(alpha = 0.16f) else Color(0xFF1D1D1F)

    when (resolveIcon(app, s, force)) {
        IconOverride.ORIGINAL -> Image(
            bitmap = app.icon!!,
            contentDescription = app.label,
            modifier = modifier.size(size).clip(shape)
        )
        null -> Image(
            bitmap = app.icon!!,
            contentDescription = app.label,
            colorFilter = grayFilter,
            alpha = 0.85f,
            modifier = modifier.size(size).clip(shape)
        )
        IconOverride.MONO -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .then(if (withBg) Modifier.background(bgColor) else Modifier)
        ) {
            Image(
                bitmap = app.mono!!,
                contentDescription = app.label,
                colorFilter = ColorFilter.tint(tint),
                modifier = Modifier.size(size * (if (withBg) 0.62f else 0.84f))
            )
        }
        IconOverride.LETRA -> {
            val monoLook = s.iconStyle == IconStyle.MONO || force != null || s.iconOverrides.containsKey(app.packageName)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .then(
                        if (!monoLook || withBg) Modifier.background(if (monoLook) bgColor else Color(0xFF1C1C1C))
                        else Modifier
                    )
            ) {
                Text(
                    text = app.label.firstOrNull()?.uppercase() ?: "?",
                    color = if (monoLook) tint else pal.muted,
                    fontFamily = pal.primaryFont,
                    fontSize = (size.value / (if (monoLook && !withBg) 1.8f else 2.6f)).sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
