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
    AREIA("Areia", "riscar com o dedo"),
    PEDRAS("Pedrinhas", "empilhar sem pressa"),
    LAGO("Lago", "tocar na água")
}

private val ptBrLocale = Locale("pt", "BR")

/**
 * Modo fim de semana (direção A, "Noite calma"): sem agenda e sem notificações, só o relógio
 * e 4 jogos bobos. Usa a paleta do próprio Linha (fundo, cor de destaque, fontes).
 */
@Composable
fun WeekendScreen(
    settings: LauncherSettings,
    untilMs: Long?,
    onExit: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenCamera: () -> Unit
) {
    val pal = paletteFor(settings)
    val context = LocalContext.current
    val sound = remember { WeekendSound(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { sound.release() } }
    val haptic = rememberHaptic(settings.hapticsEnabled)

    var gameKey by rememberSaveable { mutableStateOf<String?>(null) }
    val game = gameKey?.let { k -> FdsGame.entries.firstOrNull { it.name == k } }
    BackHandler(enabled = game != null) { gameKey = null }

    // Relógio próprio, certinho na virada do minuto.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 50L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = game,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "fdsGame"
        ) { g ->
            if (g == null) {
                WeekendHome(
                    pal = pal,
                    nowMs = now,
                    untilMs = untilMs,
                    keepEssentials = settings.weekendKeepEssentials,
                    haptic = haptic,
                    onPick = { gameKey = it.name },
                    onExit = onExit,
                    onOpenPhone = onOpenPhone,
                    onOpenCamera = onOpenCamera
                )
            } else {
                GameFrame(g, pal, now, onBack = { gameKey = null }) {
                    when (g) {
                        FdsGame.BOLHAS -> BubblesGame(pal, sound, haptic, it)
                        FdsGame.AREIA -> SandGame(pal, it)
                        FdsGame.PEDRAS -> StonesGame(pal, sound, haptic, it)
                        FdsGame.LAGO -> PondGame(pal, sound, haptic, it)
                    }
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
    keepEssentials: Boolean,
    haptic: (HapticKind) -> Unit,
    onPick: (FdsGame) -> Unit,
    onExit: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenCamera: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val exitNow by rememberUpdatedState(onExit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp)
    ) {
        Text(
            text = SimpleDateFormat("EEEE, d 'de' MMMM", ptBrLocale).format(Date(nowMs)),
            color = pal.muted,
            fontFamily = pal.primaryFont,
            fontSize = 15.sp
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Segurar o relógio 1,5 s volta para a semana; a linha laranja (a do "agora")
                // enche enquanto segura.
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
                        fontSize = 96.sp,
                        letterSpacing = (-2).sp
                    )
                    Box(
                        modifier = Modifier
                            .width(220.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(pal.line.copy(alpha = if (hold.value > 0f) 1f else 0f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hold.value)
                                .height(2.dp)
                                .background(pal.accent)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (hold.value > 0f) "continue segurando para voltar à semana" else weekendUntilText(nowMs, untilMs),
                        color = pal.muted,
                        fontFamily = pal.primaryFont,
                        fontSize = 14.sp
                    )
                }
            }
        }

        listOf(FdsGame.BOLHAS to FdsGame.AREIA, FdsGame.PEDRAS to FdsGame.LAGO).forEachIndexed { i, (a, b) ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                GameCard(a, pal, Modifier.weight(1f)) { haptic(HapticKind.TICK); onPick(a) }
                GameCard(b, pal, Modifier.weight(1f)) { haptic(HapticKind.TICK); onPick(b) }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
        ) {
            Text(
                text = "segure o relógio para voltar à semana",
                color = pal.dim,
                fontFamily = pal.primaryFont,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            if (keepEssentials) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onOpenPhone() }
                ) { Icon(Icons.Rounded.Call, contentDescription = "Telefone", tint = pal.muted, modifier = Modifier.size(20.dp)) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onOpenCamera() }
                ) { Icon(Icons.Rounded.PhotoCamera, contentDescription = "Câmera", tint = pal.muted, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun GameCard(game: FdsGame, pal: Pal, modifier: Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pal.cardBg)
            .border(1.dp, pal.line.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(16.dp)
            .heightIn(min = 80.dp)
    ) {
        Canvas(Modifier.size(28.dp)) { drawGameIcon(game, pal.accent) }
        Column {
            Text(game.title, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(game.sub, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.sp)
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
        FdsGame.AREIA -> listOf(7f, 12f, 17f).forEach { y ->
            val p = Path().apply {
                moveTo(3 * s, y * s)
                cubicTo(6 * s, (y - 2) * s, 9 * s, (y + 2) * s, 12 * s, y * s)
                cubicTo(15 * s, (y - 2) * s, 18 * s, (y + 2) * s, 21 * s, y * s)
            }
            drawPath(p, color, style = st)
        }
        FdsGame.PEDRAS -> listOf(
            Triple(12f, 19f, 7.5f to 2.6f), Triple(11f, 13.4f, 5.2f to 2.3f),
            Triple(12.5f, 8.4f, 3.6f to 2f), Triple(12f, 4.6f, 2f to 1.3f)
        ).forEach { (x, y, r) ->
            drawOval(color, Offset((x - r.first) * s, (y - r.second) * s), Size(2 * r.first * s, 2 * r.second * s), style = st)
        }
        FdsGame.LAGO -> {
            drawCircle(color, 1.6f * s, Offset(12 * s, 12 * s), style = st)
            drawCircle(color, 5f * s, Offset(12 * s, 12 * s), style = st)
            drawCircle(color, 9f * s, Offset(12 * s, 12 * s), style = Stroke(1.6f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * s, 2.5f * s))))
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
        FdsGame.AREIA -> "Arraste o dedo para riscar. Chacoalhe o celular para alisar."
        FdsGame.PEDRAS -> "Arraste a pedra e solte. Se cair, faz um barulhinho bom."
        FdsGame.LAGO -> "Toque na água. Cada toque vira uma nota calma."
    }
    Column(modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onBack() }
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao relógio", tint = pal.muted) }
            Spacer(Modifier.weight(1f))
            Text(hhmm(nowMs), color = pal.muted, fontFamily = pal.timeFont, fontSize = 15.sp, modifier = Modifier.padding(end = 6.dp))
        }
        Text(game.title, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
        Text(subtitle, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 14.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
        ) { content(action) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(action.hint, color = pal.dim, fontFamily = pal.primaryFont, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (action.label.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, Color(0xFF33333A), RoundedCornerShape(9.dp))
                        .clickable { action.onClick() }
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) { Text(action.label, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 13.5.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}

// ---------- Jogo 1: Bolhas ----------

@Composable
private fun BubblesGame(pal: Pal, sound: WeekendSound, haptic: (HapticKind) -> Unit, action: GameAction) {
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
    action.hint = "sem placar, sem fim"
    action.onClick = { newSheet(); haptic(HapticKind.CONFIRM) }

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
                sound.pop()
                haptic(HapticKind.TICK)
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

// ---------- Jogo 2: Areia ----------

@Composable
private fun SandGame(pal: Pal, action: GameAction) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    val fade = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun smooth() {
        if (fade.isRunning || (strokes.isEmpty() && current.isEmpty())) return
        scope.launch {
            fade.animateTo(0f, tween(900))
            strokes.clear(); current.clear()
            fade.snapTo(1f)
        }
    }
    action.label = "Alisar"
    action.hint = "areia nova a cada fim de semana"
    action.onClick = { smooth() }

    // Chacoalhar o celular alisa a areia.
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var last = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH
                val t = System.currentTimeMillis()
                if (g > 2.3f && t - last > 1500) { last = t; smooth() }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (acc != null) sm.registerListener(listener, acc, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141416))
            .semantics { contentDescription = "Caixa de areia" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    current.clear(); current.add(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
                        if (!ch.pressed) break
                        val lastP = current.lastOrNull()
                        if (lastP == null || (ch.position - lastP).getDistance() > 4f) current.add(ch.position)
                        ch.consume()
                    }
                    if (current.size > 1) strokes.add(current.toList())
                    current.clear()
                }
            }
    ) {
        val step = 22.dp.toPx()
        val amp = 4.dp.toPx()
        var y = step
        while (y < size.height) {
            val p = Path().apply {
                moveTo(0f, y)
                var x = 0f
                while (x < size.width) {
                    val nx = x + 45.dp.toPx()
                    quadraticBezierTo(x + 22.dp.toPx(), y + if ((x / 45.dp.toPx()).toInt() % 2 == 0) -amp else amp, nx, y)
                    x = nx
                }
            }
            drawPath(p, Color(0xFF2C2C30), style = Stroke(2.dp.toPx()))
            y += step
        }
        // Pedras fixas da caixa.
        listOf(Triple(0.72f, 0.22f, 34f), Triple(0.25f, 0.18f, 18f), Triple(0.62f, 0.78f, 24f)).forEach { (fx, fy, rw) ->
            val c = Offset(size.width * fx, size.height * fy)
            val w = rw.dp.toPx()
            drawOval(Color(0xFF141416), Offset(c.x - w * 1.5f, c.y - w), Size(w * 3f, w * 2f))
            drawOval(Color(0xFF26262A), Offset(c.x - w, c.y - w * 0.65f), Size(w * 2f, w * 1.3f))
            drawOval(Color(0xFF8A8A90), Offset(c.x - w, c.y - w * 0.65f), Size(w * 2f, w * 1.3f), style = Stroke(1.5.dp.toPx()))
        }
        fun groove(pts: List<Offset>, alpha: Float) {
            if (pts.size < 2) return
            val p = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(p, Color(0xFF0A0A0B).copy(alpha = alpha), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            translate(left = 0f, top = 2.5.dp.toPx()) {
                drawPath(p, Color(0xFF5A5A60).copy(alpha = 0.55f * alpha), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            translate(left = 0f, top = -2.5.dp.toPx()) {
                drawPath(p, Color(0xFF2C2C30).copy(alpha = alpha), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        strokes.forEach { groove(it, fade.value) }
        groove(current.toList(), fade.value)
    }
}

// ---------- Jogo 3: Pedrinhas ----------

private data class Stone(val x: Float, val w: Float, val h: Float, val shade: Int)

@Composable
private fun StonesGame(pal: Pal, sound: WeekendSound, haptic: (HapticKind) -> Unit, action: GameAction) {
    val density = LocalDensity.current
    val stones = remember { mutableStateListOf<Stone>() }
    val scope = rememberCoroutineScope()
    val dropY = remember { Animatable(0f) }
    val fall = remember { Animatable(0f) }
    var falling by remember { mutableStateOf<Stone?>(null) }
    var fallFromY by remember { mutableFloatStateOf(0f) }
    var dropping by remember { mutableStateOf(false) }
    var hangX by remember { mutableFloatStateOf(-1f) }
    var next by remember { mutableStateOf(randomStone(density.density, 0)) }

    action.label = "Recomeçar"
    action.hint = when (stones.size) {
        0 -> "cair também é parte"
        1 -> "1 pedra"
        else -> "${stones.size} pedras"
    }
    action.onClick = { if (!dropping) stones.clear() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(pal.cardBg)
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val ground = h - with(density) { 28.dp.toPx() }
        val hangY = with(density) { 70.dp.toPx() }
        if (hangX < 0f) hangX = w / 2f
        val stackH = stones.sumOf { (it.h * 0.86f).toDouble() }.toFloat()
        val cam by animateFloatAsState((stackH - (ground - hangY) * 0.55f).coerceAtLeast(0f), tween(500), label = "cam")

        fun drop() {
            if (dropping) return
            dropping = true
            val stone = next.copy(x = hangX.coerceIn(next.w / 2, w - next.w / 2))
            scope.launch {
                val restY = ground + cam - stackH - stone.h / 2
                dropY.snapTo(hangY)
                dropY.animateTo(restY, tween(380, easing = FastOutLinearInEasing))
                val top = stones.lastOrNull()
                val unstable = top != null && abs(stone.x - top.x) > top.w * 0.5f
                if (unstable) {
                    sound.knock()
                    falling = stone.copy(x = stone.x)
                    fallFromY = restY
                    fall.snapTo(0f)
                    sound.tumble()
                    haptic(HapticKind.LONG_PRESS)
                    fall.animateTo(1f, tween(750))
                    falling = null
                } else {
                    stones.add(stone)
                    sound.knock()
                    haptic(HapticKind.CONFIRM)
                }
                next = randomStone(density.density, stones.size)
                dropping = false
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Pedrinhas para empilhar" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!dropping) hangX = down.position.x
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            if (!dropping) hangX = ch.position.x
                        }
                        drop()
                    }
                }
        ) {
            val sw = 1.5.dp.toPx()
            drawLine(Color(0xFF2C2C30), Offset(20f, ground + cam + 2f), Offset(size.width - 20f, ground + cam + 2f), strokeWidth = 2.dp.toPx())
            var bottom = ground + cam
            stones.forEach { s ->
                drawStone(s, Offset(s.x, bottom - s.h / 2), sw, false)
                bottom -= s.h * 0.86f
            }
            if (!dropping) {
                val x = hangX.coerceIn(next.w / 2, size.width - next.w / 2)
                drawLine(
                    pal.accent.copy(alpha = 0.55f), Offset(x, hangY + next.h), Offset(x, bottom - 6f),
                    strokeWidth = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f))
                )
                drawStone(next, Offset(x, hangY), sw, true)
            } else if (falling == null) {
                val x = hangX.coerceIn(next.w / 2, size.width - next.w / 2)
                drawStone(next, Offset(x, dropY.value), sw, true)
            }
            falling?.let { s ->
                val top = stones.lastOrNull()
                val dir = if (top == null || s.x >= top.x) 1f else -1f
                val k = fall.value
                val pos = Offset(s.x + dir * k * s.w * 1.6f, fallFromY + k * k * size.height * 0.5f)
                rotate(dir * 110f * k, pos) { drawStone(s, pos, sw, true, alpha = 1f - k * 0.8f) }
            }
        }
    }
}

private fun randomStone(density: Float, level: Int): Stone {
    val shrink = (1f - level * 0.04f).coerceAtLeast(0.55f)
    val w = (Random.nextInt(70, 130) * shrink) * density
    return Stone(x = 0f, w = w, h = w * Random.nextDouble(0.26, 0.36).toFloat(), shade = Random.nextInt(0, 4))
}

private fun DrawScope.drawStone(s: Stone, c: Offset, sw: Float, active: Boolean, alpha: Float = 1f) {
    val fills = listOf(Color(0xFF26262A), Color(0xFF2B2B2F), Color(0xFF303034), Color(0xFF36363A))
    val strokes = listOf(Color(0xFF8A8A90), Color(0xFF9A9AA0), Color(0xFFA8A8AE), Color(0xFFB6B6BC))
    val tl = Offset(c.x - s.w / 2, c.y - s.h / 2)
    drawOval(fills[s.shade].copy(alpha = alpha), tl, Size(s.w, s.h))
    drawOval((if (active) Color(0xFFF2F2F2) else strokes[s.shade]).copy(alpha = alpha), tl, Size(s.w, s.h), style = Stroke(sw))
}

// ---------- Jogo 4: Lago ----------

private data class Ripple(val x: Float, val y: Float, val t0: Long, val strong: Boolean)

private class Fish(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float, val phase: Float)

@Composable
private fun PondGame(pal: Pal, sound: WeekendSound, haptic: (HapticKind) -> Unit, action: GameAction) {
    val ripples = remember { mutableStateListOf<Ripple>() }
    var frame by remember { mutableLongStateOf(0L) }
    var rain by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<Offset?>(null) }
    var area by remember { mutableStateOf(Size.Zero) }
    val fish = remember { mutableListOf<Fish>() }

    action.label = if (rain) "Parar a chuva" else "Chuva"
    action.hint = "os peixes vêm ver onde você tocou"
    action.onClick = { rain = !rain }

    LaunchedEffect(Unit) {
        var last = 0L
        var nextDrop = 0L
        while (true) {
            withFrameMillis { t ->
                val dt = if (last == 0L) 16f else (t - last).coerceAtMost(50).toFloat()
                last = t
                frame = t
                if (area.width > 0 && fish.isEmpty()) {
                    repeat(3) { i ->
                        fish += Fish(area.width * (0.2f + 0.3f * i), area.height * (0.3f + 0.2f * i), 0.02f, 0.01f, if (i == 0) 1.2f else 0.9f, i * 2f)
                    }
                }
                val tgt = target
                fish.forEachIndexed { i, f ->
                    val goal = tgt?.let { it + Offset((i - 1) * 40f, (i % 2) * 30f) }
                        ?: Offset(area.width * (0.5f + 0.35f * sin(t / 6000f + f.phase)), area.height * (0.5f + 0.3f * sin(t / 8000f + f.phase * 1.7f)))
                    val dx = goal.x - f.x
                    val dy = goal.y - f.y
                    val d = hypot(dx, dy).coerceAtLeast(1f)
                    val speed = if (tgt != null) 0.11f else 0.035f
                    f.vx += (dx / d * speed - f.vx) * 0.02f * dt / 16f
                    f.vy += (dy / d * speed - f.vy) * 0.02f * dt / 16f
                    f.x += f.vx * dt
                    f.y += f.vy * dt
                }
                ripples.removeAll { System.currentTimeMillis() - it.t0 > 3000 }
            }
            val now = System.currentTimeMillis()
            if (rain && now > nextDrop && area.width > 0) {
                ripples.add(Ripple(Random.nextFloat() * area.width, Random.nextFloat() * area.height, now, false))
                if (Random.nextInt(4) == 0) sound.note(Random.nextInt(7), 0.12f)
                nextDrop = now + Random.nextLong(250, 800)
            }
            if (target != null && ripples.none { it.strong && now - it.t0 < 4000 }) target = null
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E10))
            .semantics { contentDescription = "Lago. Toque na água" }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    ripples.add(Ripple(p.x, p.y, System.currentTimeMillis(), true))
                    target = p
                    val idx = ((p.x / size.width.toFloat()) * 7).toInt().coerceIn(0, 6)
                    sound.note(idx, 0.55f)
                    haptic(HapticKind.TICK)
                }
            }
    ) {
        @Suppress("UNUSED_EXPRESSION") frame
        if (area != size) area = size
        val now = System.currentTimeMillis()
        val sw = 1.5.dp.toPx()
        // Folha de vitória-régia.
        val pad = Offset(size.width * 0.78f, size.height * 0.2f)
        drawOval(Color(0xFF1E1E22), pad - Offset(36.dp.toPx(), 16.dp.toPx()), Size(72.dp.toPx(), 32.dp.toPx()))
        drawOval(Color(0xFF5A5A60), pad - Offset(36.dp.toPx(), 16.dp.toPx()), Size(72.dp.toPx(), 32.dp.toPx()), style = Stroke(sw))
        fish.forEach { f ->
            val ang = Math.toDegrees(kotlin.math.atan2(f.vy.toDouble(), f.vx.toDouble())).toFloat()
            val c = Offset(f.x, f.y)
            val L = 15.dp.toPx() * f.size
            val wig = sin(now / 180f + f.phase) * 0.25f
            rotate(ang, c) {
                drawOval(pal.accent.copy(alpha = 0.8f), Offset(c.x - L, c.y - L * 0.36f), Size(L * 1.6f, L * 0.72f))
                val tail = Path().apply {
                    moveTo(c.x - L * 0.9f, c.y)
                    lineTo(c.x - L * 1.5f, c.y - L * (0.4f + wig))
                    lineTo(c.x - L * 1.5f, c.y + L * (0.4f - wig))
                    close()
                }
                drawPath(tail, pal.accent.copy(alpha = 0.65f))
            }
        }
        ripples.forEach { r ->
            val age = (now - r.t0) / 1000f
            val rings = if (r.strong) 4 else 2
            for (i in 0 until rings) {
                val a = age - i * 0.28f
                if (a <= 0f) continue
                val rad = a * (if (r.strong) 70.dp.toPx() else 40.dp.toPx())
                val alpha = ((1f - a / 2.6f) * (if (r.strong) 0.85f else 0.45f)).coerceIn(0f, 1f)
                if (alpha > 0f) drawCircle(pal.ink.copy(alpha = alpha), rad, Offset(r.x, r.y), style = Stroke(sw))
            }
        }
    }
}
