package dev.javaijafoi.linha.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.LinhaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.javaijafoi.linha.data.AppEntry
import dev.javaijafoi.linha.data.IconBg
import dev.javaijafoi.linha.data.IconColor
import dev.javaijafoi.linha.data.IconFallback
import dev.javaijafoi.linha.data.IconStyle
import dev.javaijafoi.linha.data.LauncherSettings
import dev.javaijafoi.linha.data.PackIcon

private val grayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** O que desenhar para um app, já resolvendo estilo geral, escolha à mão e o que fazer quando falta. */
sealed interface IconLook {
    data object Original : IconLook
    data object Gray : IconLook
    data object Mono : IconLook
    data object Letter : IconLook
    data class GlyphLook(val glyph: Glyph) : IconLook
    data class PackLook(val pack: String, val drawable: String) : IconLook
}

/** Valor de ícone escolhido à mão -> aparência. Formatos em [LauncherSettings.iconOverrides]. */
fun parseIconChoice(v: String): IconLook? = when {
    v == "original" -> IconLook.Original
    v == "mono" -> IconLook.Mono
    v == "letra" -> IconLook.Letter
    v.startsWith("g:") -> glyphByKey(v.drop(2))?.let { IconLook.GlyphLook(it) }
    v.startsWith("p:") && '|' in v -> IconLook.PackLook(v.drop(2).substringBefore('|'), v.substringAfter('|'))
    else -> null
}

fun resolveIcon(app: AppEntry, s: LauncherSettings, packDrawable: String?, force: String? = null): IconLook {
    val chosen = (force ?: s.iconOverrides[app.packageName])?.let { parseIconChoice(it) }
    if (chosen != null) {
        return when (chosen) {
            IconLook.Original -> if (app.icon != null) chosen else IconLook.Letter
            IconLook.Mono -> if (app.mono != null) chosen else guessGlyph(app.label)?.let { IconLook.GlyphLook(it) } ?: IconLook.Letter
            else -> chosen
        }
    }
    val fallback: IconLook = when {
        s.iconFallback == IconFallback.CINZA && app.icon != null -> IconLook.Gray
        else -> guessGlyph(app.label)?.let { IconLook.GlyphLook(it) } ?: IconLook.Letter
    }
    return when (s.iconStyle) {
        IconStyle.ORIGINAL -> if (app.icon != null) IconLook.Original else IconLook.Letter
        IconStyle.MONO -> if (app.mono != null) IconLook.Mono else fallback
        IconStyle.PACOTE -> when {
            s.iconPack.isNotEmpty() && packDrawable != null -> IconLook.PackLook(s.iconPack, packDrawable)
            app.icon != null && s.iconPack.isEmpty() -> IconLook.Original
            else -> if (app.mono != null) IconLook.Mono else fallback
        }
    }
}

/**
 * Ícone de um app em qualquer lugar do Linha (gaveta, rodapé, menus).
 * [shape] é o recorte do ícone original; desenhos de uma cor usam círculo.
 * [force] mostra uma escolha específica (prévia no menu Trocar ícone).
 */
@Composable
fun AppIcon(
    app: AppEntry,
    pal: Pal,
    size: Dp,
    shape: Shape = CircleShape,
    force: String? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current.applicationContext as LinhaApp
    val s by ctx.settingsStore.state.collectAsState()
    val usePack = s.iconStyle == IconStyle.PACOTE && s.iconPack.isNotEmpty()
    // Lê o pacote fora da thread principal (o appfilter de pacotes grandes tem milhares de linhas).
    val packState by produceState<Pair<Boolean, String?>>(if (usePack) false to null else true to null, usePack, s.iconPack, app.packageName, app.activityName) {
        value = if (usePack) true to withContext(Dispatchers.IO) { ctx.iconPacks.drawableFor(s.iconPack, app) } else true to null
    }
    if (!packState.first) {
        Box(modifier.size(size))
        return
    }
    val packDrawable = packState.second
    when (val look = resolveIcon(app, s, packDrawable, force)) {
        IconLook.Original -> Image(
            bitmap = app.icon!!,
            contentDescription = app.label,
            modifier = modifier.size(size).clip(shape)
        )
        IconLook.Gray -> Image(
            bitmap = app.icon!!,
            contentDescription = app.label,
            colorFilter = grayFilter,
            alpha = 0.85f,
            modifier = modifier.size(size).clip(shape)
        )
        IconLook.Mono -> TintedBox(s, pal, size, modifier) { inner, tint ->
            Image(bitmap = app.mono!!, contentDescription = app.label, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(inner))
        }
        is IconLook.GlyphLook -> TintedBox(s, pal, size, modifier, glyph = true) { inner, tint ->
            Icon(look.glyph.icon, contentDescription = app.label, tint = tint, modifier = Modifier.size(inner))
        }
        is IconLook.PackLook -> PackImage(look.pack, look.drawable, app.label, size, modifier, tintBox = { content ->
            // Pacote de uma cor (Arcticons, Lawnicons): ganha a cor e o fundo dos Ajustes, como os outros.
            TintedBox(s, pal, size, modifier, glyph = true) { inner, tint -> content(inner, tint) }
        }) {
            // Desenho sumiu do pacote (desinstalado/atualizado): cai no desenho parecido ou letra.
            TintedBox(s, pal, size, modifier, glyph = true) { inner, tint ->
                val gl = guessGlyph(app.label)
                if (gl != null) Icon(gl.icon, contentDescription = app.label, tint = tint, modifier = Modifier.size(inner))
                else LetterText(app, pal, inner, tint)
            }
        }
        IconLook.Letter -> {
            val oneColor = s.iconStyle != IconStyle.ORIGINAL || force != null || s.iconOverrides.containsKey(app.packageName)
            if (oneColor) {
                TintedBox(s, pal, size, modifier, glyph = true) { inner, tint -> LetterText(app, pal, inner, tint) }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = modifier.size(size).clip(CircleShape).background(Color(0xFF1C1C1C))
                ) {
                    LetterText(app, pal, size * 0.7f, pal.muted)
                }
            }
        }
    }
}

@Composable
private fun LetterText(app: AppEntry, pal: Pal, box: Dp, color: Color) {
    Text(
        text = app.label.firstOrNull()?.uppercase() ?: "?",
        color = color,
        fontFamily = pal.primaryFont,
        fontSize = (box.value * 0.62f).sp,
        fontWeight = FontWeight.Medium
    )
}

/** Caixa redonda (com ou sem fundo) para desenhos de uma cor, na cor escolhida nos Ajustes. */
@Composable
private fun TintedBox(
    s: LauncherSettings,
    pal: Pal,
    size: Dp,
    modifier: Modifier,
    glyph: Boolean = false,
    content: @Composable (Dp, Color) -> Unit
) {
    val tint = if (s.iconColor == IconColor.DESTAQUE) pal.accent else pal.ink
    val withBg = s.iconBg == IconBg.CIRCULO
    val bgColor = if (s.iconColor == IconColor.DESTAQUE) pal.accent.copy(alpha = 0.16f) else Color(0xFF1D1D1F)
    // Desenhos da galeria têm margem própria; a camada mono já vem recortada justa.
    val ratio = when {
        withBg && glyph -> 0.56f
        withBg -> 0.62f
        glyph -> 0.78f
        else -> 0.84f
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (withBg) Modifier.background(bgColor) else Modifier)
    ) {
        content(size * ratio, tint)
    }
}

@Composable
fun PackImage(
    pack: String,
    drawable: String,
    label: String,
    size: Dp,
    modifier: Modifier = Modifier,
    tintBox: (@Composable (@Composable (Dp, Color) -> Unit) -> Unit)? = null,
    missing: @Composable () -> Unit = {}
) {
    val repo = (LocalContext.current.applicationContext as LinhaApp).iconPacks
    val state by produceState<Pair<Boolean, PackIcon?>>(
        repo.cached(pack, drawable)?.let { true to it } ?: (false to null), pack, drawable
    ) {
        if (!value.first) value = true to repo.bitmap(pack, drawable)
    }
    val icon = state.second
    when {
        icon != null && icon.mono && tintBox != null -> tintBox { inner, tint ->
            Image(bitmap = icon.bitmap, contentDescription = label, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(inner * 1.12f))
        }
        icon != null -> Image(bitmap = icon.bitmap, contentDescription = label, modifier = modifier.size(size))
        state.first -> missing()
        else -> Box(modifier.size(size))
    }
}
