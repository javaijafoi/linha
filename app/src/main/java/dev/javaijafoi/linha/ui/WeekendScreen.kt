package dev.javaijafoi.linha.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.LauncherSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class FdsGame(val title: String, val sub: String) {
    BOLHAS("Bolhas", "estourar plástico"),
    PALAVRA("Palavra", "5 letras, 6 chances"),
    SUDOKU("Sudoku", "1 a 9, sem repetir"),
    SOMAR("Somar", "deslize e junte"),
    CORES("Cores", "ligue os pontos")
}

private val ptBrLocale = Locale("pt", "BR")

/**
 * Modo fim de semana (direção A, "Noite calma"): ocupa o lugar do topo e da linha do tempo
 * da home. Rodapé, busca e gestos da home continuam iguais. Usa a paleta do Linha.
 */
@Composable
fun WeekendContent(
    settings: LauncherSettings,
    untilMs: Long?,
    peek: Boolean = false,
    onExit: () -> Unit,
    onOpenSettings: () -> Unit,
    onGameOpenChanged: (Boolean) -> Unit
) {
    val pal = paletteFor(settings)
    val context = LocalContext.current
    val sound = remember { WeekendSound(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { sound.release() } }
    val haptic = rememberHaptic(settings.hapticsEnabled)
    val buzz = rememberBuzz(settings.hapticsEnabled)

    var gameKey by rememberSaveable { mutableStateOf<String?>(null) }
    val game = gameKey?.let { k -> FdsGame.entries.firstOrNull { it.name == k } }
    BackHandler(enabled = game != null) { gameKey = null }
    val gameChanged by rememberUpdatedState(onGameOpenChanged)
    LaunchedEffect(game) { gameChanged(game != null) }
    DisposableEffect(Unit) { onDispose { gameChanged(false) } }

    // Relógio próprio, certinho na virada do minuto.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 50L)
        }
    }

    AnimatedContent(
        targetState = game,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
        label = "fdsGame",
        modifier = Modifier.fillMaxSize()
    ) { g ->
        if (g == null) {
            WeekendHome(
                pal = pal,
                nowMs = now,
                untilMs = untilMs,
                peek = peek,
                haptic = haptic,
                onPick = { gameKey = it.name },
                onExit = onExit,
                onOpenSettings = onOpenSettings
            )
        } else {
            GameFrame(g, pal, now, onBack = { gameKey = null }) {
                when (g) {
                    FdsGame.BOLHAS -> BubblesGame(pal, sound, buzz, it)
                    FdsGame.PALAVRA -> WordGame(pal, sound, buzz, it)
                    FdsGame.SUDOKU -> SudokuGame(pal, sound, buzz, it)
                    FdsGame.SOMAR -> MergeGame(pal, sound, buzz, it)
                    FdsGame.CORES -> FlowGame(pal, sound, buzz, it)
                }
            }
        }
    }
}

private fun hhmm(ms: Long) = SimpleDateFormat("HH:mm", ptBrLocale).format(Date(ms))

internal fun weekendUntilText(nowMs: Long, untilMs: Long?): String {
    if (untilMs == null) return "de boa até você desligar"
    val a = Calendar.getInstance().apply { timeInMillis = nowMs }
    val b = Calendar.getInstance().apply { timeInMillis = untilMs }
    val sameDay = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) "de boa até ${hhmm(untilMs)}"
    else "de boa até " + SimpleDateFormat("EEEE", ptBrLocale).format(Date(untilMs)) + ", " + hhmm(untilMs)
}

@Composable
private fun WeekendHome(
    pal: Pal,
    nowMs: Long,
    untilMs: Long?,
    peek: Boolean,
    haptic: (HapticKind) -> Unit,
    onPick: (FdsGame) -> Unit,
    onExit: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val exitNow by rememberUpdatedState(onExit)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = SimpleDateFormat("EEEE, d 'de' MMMM", ptBrLocale).format(Date(nowMs)),
                color = pal.muted,
                fontFamily = pal.primaryFont,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Ajustes",
                tint = pal.dim.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onOpenSettings() }
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Segurar o relógio 1,5 s volta para a semana; a linha do "agora" enche enquanto segura.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .semantics { contentDescription = "Relógio. Segure para voltar à semana" }
                        .pointerInput(Unit) {
                            detectTapGestures(onPress = {
                                haptic(HapticKind.TICK)
                                val job = scope.launch {
                                    hold.animateTo(1f, tween(1500, easing = LinearEasing))
                                    haptic(HapticKind.CONFIRM)
                                    exitNow()
                                }
                                tryAwaitRelease()
                                if (hold.value < 1f) {
                                    job.cancel()
                                    scope.launch { hold.animateTo(0f, tween(220)) }
                                }
                            })
                        }
                ) {
                    Text(
                        text = hhmm(nowMs),
                        color = pal.ink,
                        // Mesma fonte e peso do relógio grande da home.
                        fontFamily = pal.primaryFont,
                        fontWeight = FontWeight.Light,
                        fontSize = 92.sp,
                        letterSpacing = (-2).sp
                    )
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(pal.line.copy(alpha = if (hold.value > 0f) 1f else 0f))
                    ) {
                        Box(Modifier.fillMaxWidth(hold.value).height(2.dp).background(pal.accent))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (hold.value > 0f) "continue segurando…" else if (peek) "de boa por um tempinho" else weekendUntilText(nowMs, untilMs),
                        color = pal.muted,
                        fontFamily = pal.primaryFont,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (peek) "segure o relógio para voltar à semana"
                    else "segure o relógio para espiar a semana",
                    color = pal.dim,
                    fontFamily = pal.primaryFont,
                    fontSize = 12.sp
                )
            }
        }

        val context = LocalContext.current
        val stats = remember { FdsGame.entries.associateWith { FdsScore.get(context, it) } }
        listOf(
            listOf(FdsGame.BOLHAS, FdsGame.PALAVRA),
            listOf(FdsGame.SUDOKU, FdsGame.SOMAR),
            listOf(FdsGame.CORES)
        ).forEachIndexed { i, row ->
            if (i > 0) Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { g ->
                    GameCard(g, pal, statsLine(g, stats.getValue(g)), Modifier.weight(1f)) { haptic(HapticKind.TICK); onPick(g) }
                }
            }
        }
        val total = stats.values.sumOf { it.total }
        if (total > 0) {
            Text(
                text = "placar do modo: ${pts(total)} pontos",
                color = pal.dim,
                fontFamily = pal.primaryFont,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun GameCard(game: FdsGame, pal: Pal, stats: String?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pal.cardBg)
            .border(1.dp, pal.line.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Canvas(Modifier.size(26.dp)) { drawGameIcon(game, pal.accent) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(game.title, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(stats ?: game.sub, color = if (stats != null) pal.accent.copy(alpha = 0.85f) else pal.muted, fontFamily = pal.primaryFont, fontSize = 12.sp, maxLines = 1)
        }
    }
}

private fun DrawScope.drawGameIcon(game: FdsGame, color: Color) {
    val s = size.minDimension / 24f
    val st = Stroke(width = 1.6f * s, cap = StrokeCap.Round)
    when (game) {
        FdsGame.BOLHAS -> {
            listOf(7f to 7f, 17f to 7f, 7f to 17f).forEach { (x, y) -> drawCircle(color, 3.5f * s, Offset(x * s, y * s), style = st) }
            drawCircle(color, 3.5f * s, Offset(17 * s, 17 * s), style = Stroke(1.6f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * s, 2 * s))))
        }
        FdsGame.PALAVRA -> {
            listOf(3f, 9.5f, 16f).forEachIndexed { k, x ->
                drawRoundRect(color, Offset(x * s, 8.5f * s), Size(5.5f * s, 7f * s), androidx.compose.ui.geometry.CornerRadius(1.2f * s), style = if (k == 1) androidx.compose.ui.graphics.drawscope.Fill else st)
            }
        }
        FdsGame.SUDOKU -> {
            drawRoundRect(color, Offset(3 * s, 3 * s), Size(18 * s, 18 * s), androidx.compose.ui.geometry.CornerRadius(2 * s), style = st)
            listOf(9f, 15f).forEach { k ->
                drawLine(color, Offset(k * s, 3 * s), Offset(k * s, 21 * s), 1f * s)
                drawLine(color, Offset(3 * s, k * s), Offset(21 * s, k * s), 1f * s)
            }
            drawCircle(color, 1.6f * s, Offset(6 * s, 6 * s))
            drawCircle(color, 1.6f * s, Offset(18 * s, 12 * s))
        }
        FdsGame.SOMAR -> {
            drawRoundRect(color, Offset(3 * s, 3 * s), Size(8 * s, 8 * s), androidx.compose.ui.geometry.CornerRadius(2 * s), style = st)
            drawRoundRect(color, Offset(13 * s, 3 * s), Size(8 * s, 8 * s), androidx.compose.ui.geometry.CornerRadius(2 * s), style = st)
            drawRoundRect(color, Offset(8 * s, 13 * s), Size(8 * s, 8 * s), androidx.compose.ui.geometry.CornerRadius(2 * s))
        }
        FdsGame.CORES -> {
            val p = Path().apply { moveTo(5 * s, 5 * s); lineTo(5 * s, 19 * s); lineTo(19 * s, 19 * s) }
            drawPath(p, color, style = Stroke(2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color, 2.8f * s, Offset(5 * s, 5 * s))
            drawCircle(color, 2.8f * s, Offset(19 * s, 19 * s))
            drawCircle(color, 2.4f * s, Offset(19 * s, 5 * s), style = st)
        }
    }
}

/** Ação do rodapé de cada jogo (o botão à direita). */
class GameAction {
    var label by mutableStateOf("")
    var hint by mutableStateOf("")
    var onClick: () -> Unit = {}
}

@Composable
private fun GameFrame(
    game: FdsGame,
    pal: Pal,
    nowMs: Long,
    onBack: () -> Unit,
    content: @Composable BoxScope.(GameAction) -> Unit
) {
    val action = remember(game) { GameAction() }
    val subtitle = when (game) {
        FdsGame.BOLHAS -> "Toque ou passe o dedo para estourar."
        FdsGame.PALAVRA -> "Adivinhe a palavra de 5 letras. Acentos entram sozinhos."
        FdsGame.SUDOKU -> "Cada linha, coluna e quadrado 3×3 tem 1 a 9, sem repetir."
        FdsGame.SOMAR -> "Deslize: números iguais se juntam e somam."
        FdsGame.CORES -> "Ligue os pontos da mesma cor sem cruzar os caminhos."
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onBack() }
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao relógio", tint = pal.muted) }
            Spacer(Modifier.width(6.dp))
            Text(game.title, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(hhmm(nowMs), color = pal.muted, fontFamily = pal.timeFont, fontSize = 14.sp)
        }
        Text(subtitle, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
        ) { content(action) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
            Text(action.hint, color = pal.dim, fontFamily = pal.primaryFont, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (action.label.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, Color(0xFF33333A), RoundedCornerShape(9.dp))
                        .clickable { action.onClick() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) { Text(action.label, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}


// ---------- Jogo 1: Bolhas ----------

@Composable
private fun BubblesGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val cols = 5
    val rows = 8
    val popped = remember { mutableStateListOf<Long>().apply { repeat(cols * rows) { add(0L) } } }
    var frame by remember { mutableLongStateOf(0L) }
    var sheets by remember { mutableIntStateOf(0) }

    fun newSheet() {
        for (i in popped.indices) popped[i] = 0L
        sheets++
    }
    action.label = "Folha nova"
    val context = LocalContext.current
    var popTotal by remember { mutableIntStateOf(FdsScore.get(context, FdsGame.BOLHAS).total) }
    action.hint = (if (popTotal == 1) "1 estourada" else "${pts(popTotal)} estouradas") + " no total"
    action.onClick = { newSheet(); buzz(Buzz.CLICK) }

    // Anima o "murchar" das bolhas e troca a folha quando acaba.
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { frame = it }
            if (popped.all { it != 0L } && System.currentTimeMillis() - (popped.maxOrNull() ?: 0L) > 1200) {
                sound.note(4, 0.4f)
                newSheet()
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellW = constraints.maxWidth / cols.toFloat()
        val cellH = constraints.maxHeight / rows.toFloat()
        val r = min(cellW, cellH) * 0.42f
        val offX = (constraints.maxWidth - cellW * cols) / 2f
        fun hit(p: Offset) {
            val c = ((p.x - offX) / cellW).toInt()
            val rr = (p.y / cellH).toInt()
            if (c !in 0 until cols || rr !in 0 until rows) return
            val center = Offset(offX + (c + 0.5f) * cellW, (rr + 0.5f) * cellH)
            if ((p - center).getDistance() > r * 1.1f) return
            val i = rr * cols + c
            if (popped[i] == 0L) {
                popped[i] = System.currentTimeMillis()
                FdsScore.addPoints(context, FdsGame.BOLHAS, 1)
                popTotal++
                sound.pop()
                buzz(Buzz.CLICK)
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Folha de plástico-bolha" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        hit(down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            hit(ch.position)
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION") frame
            val nowT = System.currentTimeMillis()
            for (i in 0 until cols * rows) {
                val c = i % cols
                val rr = i / cols
                val center = Offset(offX + (c + 0.5f) * cellW, (rr + 0.5f) * cellH)
                val t = popped[i]
                if (t == 0L) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color(0xFF3A3A3F), Color(0xFF17171A)),
                            center = center + Offset(-r * 0.3f, -r * 0.35f),
                            radius = r * 1.3f
                        ),
                        r, center
                    )
                    drawCircle(Color(0xFF5A5A60), r, center, style = Stroke(1.5.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.18f), r * 0.16f, center + Offset(-r * 0.38f, -r * 0.4f))
                } else {
                    val k = ((nowT - t) / 160f).coerceIn(0f, 1f)
                    val rad = r * (1f - 0.14f * k)
                    if (k < 1f) drawCircle(pal.accent.copy(alpha = 0.25f * (1 - k)), r * (1 + 0.3f * k), center)
                    drawCircle(
                        Color(0xFF38383C), rad, center,
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    )
                }
            }
        }
    }
}

