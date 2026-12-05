package dev.javaijafoi.linha.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ---------- Desenho comum: pedras com forma de pedra ----------

/** Contorno irregular e liso, como um seixo. */
internal fun blobPath(c: Offset, rx: Float, ry: Float, seed: Int, wobble: Float = 0.09f): Path {
    val rnd = Random(seed)
    val n = 10
    val pts = (0 until n).map { i ->
        val a = 2 * PI * i / n
        val k = 1f + (rnd.nextFloat() * 2f - 1f) * wobble
        Offset(c.x + cos(a).toFloat() * rx * k, c.y + sin(a).toFloat() * ry * k)
    }
    fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    return Path().apply {
        val start = mid(pts[n - 1], pts[0])
        moveTo(start.x, start.y)
        for (i in 0 until n) {
            val p = pts[i]
            val m = mid(p, pts[(i + 1) % n])
            quadraticBezierTo(p.x, p.y, m.x, m.y)
        }
        close()
    }
}

/** Pedra sólida: sombra, volume (luz de cima à esquerda), borda e brilho. */
internal fun DrawScope.drawRock(
    c: Offset, rx: Float, ry: Float, seed: Int,
    rim: Color = Color(0xFF5E5E66), alpha: Float = 1f, shadow: Boolean = true
) {
    if (shadow) {
        translate(left = 2.dp.toPx(), top = 3.dp.toPx()) {
            drawPath(blobPath(c, rx, ry, seed), Color.Black.copy(alpha = 0.5f * alpha))
        }
    }
    val body = blobPath(c, rx, ry, seed)
    drawPath(
        body,
        Brush.radialGradient(
            listOf(Color(0xFF55555C).copy(alpha = alpha), Color(0xFF2A2A2F).copy(alpha = alpha), Color(0xFF1C1C20).copy(alpha = alpha)),
            center = c + Offset(-rx * 0.35f, -ry * 0.45f),
            radius = max(rx, ry) * 1.5f
        )
    )
    drawPath(body, rim.copy(alpha = alpha), style = Stroke(1.dp.toPx()))
    drawOval(
        Color.White.copy(alpha = 0.10f * alpha),
        Offset(c.x - rx * 0.55f, c.y - ry * 0.62f), Size(rx * 0.55f, ry * 0.32f)
    )
}

// ---------- Jogo 2: Areia (jardim zen) ----------

private data class SandRock(val fx: Float, val fy: Float, val rxDp: Float, val ryDp: Float, val seed: Int)

private val sandRocks = listOf(
    SandRock(0.70f, 0.24f, 30f, 22f, 7),
    SandRock(0.27f, 0.62f, 20f, 15f, 11),
    SandRock(0.76f, 0.80f, 14f, 11f, 3)
)

@Composable
internal fun SandGame(pal: Pal, sound: WeekendSound, action: GameAction) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    val fade = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val grain = remember { val r = Random(42); List(900) { Offset(r.nextFloat(), r.nextFloat()) } }

    fun smooth() {
        if (fade.isRunning || (strokes.isEmpty() && current.isEmpty())) return
        sound.sand(0.35f)
        scope.launch {
            fade.animateTo(0f, tween(900))
            strokes.clear(); current.clear()
            fade.snapTo(1f)
        }
    }
    action.label = "Alisar"
    action.hint = "o ancinho contorna as pedras"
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

    val sandColor = Color(0xFF17171A)
    val grooveDark = Color(0xFF0B0B0D)
    val grooveLight = Color(0xFF34343A)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(sandColor)
            .semantics { contentDescription = "Jardim de areia" }
            .pointerInput(Unit) {
                val minStep = 3.dp.toPx()
                val soundStep = 26.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    current.clear(); current.add(down.position)
                    var smoothP = down.position
                    var travelled = 0f
                    var lastT = down.uptimeMillis
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
                        if (!ch.pressed) break
                        smoothP += (ch.position - smoothP) * 0.4f
                        val lastP = current.lastOrNull()
                        if (lastP == null || (smoothP - lastP).getDistance() > minStep) {
                            travelled += if (lastP == null) 0f else (smoothP - lastP).getDistance()
                            current.add(smoothP)
                        }
                        if (travelled > soundStep) {
                            val dt = (ch.uptimeMillis - lastT).coerceAtLeast(1)
                            sound.sand(travelled / dt * 0.25f)
                            travelled = 0f
                            lastT = ch.uptimeMillis
                        }
                        ch.consume()
                    }
                    if (current.size > 1) strokes.add(current.toList())
                    current.clear()
                }
            }
    ) {
        val spacing = 8.dp.toPx()
        val grooveW = 2.dp.toPx()
        val lightW = 1.dp.toPx()
        val tines = 4

        // Grãos.
        drawPoints(
            grain.map { Offset(it.x * size.width, it.y * size.height) },
            PointMode.Points, Color.White.copy(alpha = 0.05f), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round
        )

        fun groove(p: Path, alpha: Float = 1f) {
            drawPath(p, grooveDark.copy(alpha = alpha), style = Stroke(grooveW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            translate(top = 1.4.dp.toPx()) {
                drawPath(p, grooveLight.copy(alpha = alpha), style = Stroke(lightW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // Fundo já penteado: linhas retas, e anéis em volta das pedras.
        var y = spacing
        while (y < size.height) {
            groove(Path().apply { moveTo(0f, y); lineTo(size.width, y) })
            y += spacing
        }
        val rocks = sandRocks.map { r -> Triple(Offset(size.width * r.fx, size.height * r.fy), Size(r.rxDp.dp.toPx(), r.ryDp.dp.toPx()), r.seed) }
        rocks.forEach { (c, s, _) ->
            val rings = 4
            val outer = Size(s.width + spacing * (rings + 0.6f), s.height + spacing * (rings + 0.6f))
            drawOval(sandColor, c - Offset(outer.width, outer.height), Size(outer.width * 2, outer.height * 2))
            for (k in 1..rings) {
                val rr = Size(s.width + spacing * k, s.height + spacing * k)
                groove(Path().apply { addOval(Rect(c - Offset(rr.width, rr.height), Size(rr.width * 2, rr.height * 2))) })
            }
        }

        // Riscos do ancinho: alisa embaixo e abre 4 sulcos paralelos.
        fun rake(pts: List<Offset>, alpha: Float) {
            if (pts.size < 2) return
            val center = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(center, sandColor.copy(alpha = alpha), style = Stroke(spacing * tines + 2.dp.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Round))
            for (t in 0 until tines) {
                val k = (t - (tines - 1) / 2f) * spacing
                val path = Path()
                pts.forEachIndexed { i, p ->
                    val a = pts[(i - 1).coerceAtLeast(0)]
                    val b = pts[(i + 1).coerceAtMost(pts.size - 1)]
                    val d = b - a
                    val len = d.getDistance().coerceAtLeast(0.001f)
                    val n = Offset(-d.y / len, d.x / len)
                    val q = p + n * k
                    if (i == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y)
                }
                groove(path, alpha)
            }
        }
        strokes.forEach { rake(it, fade.value) }
        rake(current.toList(), fade.value)

        // Pedras por cima, com uma borda de areia lisa: o ancinho contorna.
        rocks.forEach { (c, s, seed) ->
            drawPath(blobPath(c, s.width + 5.dp.toPx(), s.height + 5.dp.toPx(), seed), sandColor)
            drawRock(c, s.width, s.height, seed)
        }
    }
}

// ---------- Jogo 3: Pedrinhas (equilíbrio) ----------

private data class Stone(val x: Float, val w: Float, val h: Float, val seed: Int)

private class Topple(val stones: List<Pair<Stone, Float>>, val pivot: Offset, val dir: Float)

/** Índice da pedra que não aguenta o peso de cima (centro de massa fora da base) e para que lado tomba. */
private fun findTopple(stones: List<Stone>): Pair<Int, Float>? {
    for (i in stones.size - 2 downTo 0) {
        val above = stones.subList(i + 1, stones.size)
        val mass = above.sumOf { (it.w * it.h).toDouble() }
        val com = (above.sumOf { (it.x * it.w * it.h).toDouble() } / mass).toFloat()
        val off = com - stones[i].x
        if (abs(off) > stones[i].w * 0.46f) return i to sign(off)
    }
    return null
}

/** 0 = bem no centro, 1 = no limite de tombar. */
private fun riskOf(stones: List<Stone>): Pair<Float, Float> {
    var worst = 0f
    var dir = 1f
    for (i in 0 until stones.size - 1) {
        val above = stones.subList(i + 1, stones.size)
        val mass = above.sumOf { (it.w * it.h).toDouble() }
        val com = (above.sumOf { (it.x * it.w * it.h).toDouble() } / mass).toFloat()
        val r = abs(com - stones[i].x) / (stones[i].w * 0.46f)
        if (r > worst) { worst = r; dir = sign(com - stones[i].x).takeIf { it != 0f } ?: 1f }
    }
    return worst.coerceIn(0f, 1f) to dir
}

private const val STACK_OVERLAP = 0.86f

@Composable
internal fun StonesGame(pal: Pal, sound: WeekendSound, haptic: (HapticKind) -> Unit, action: GameAction) {
    val density = LocalDensity.current
    val stones = remember { mutableStateListOf<Stone>() }
    val scope = rememberCoroutineScope()
    val dropY = remember { Animatable(0f) }
    val wobble = remember { Animatable(0f) }
    val toppleK = remember { Animatable(0f) }
    var topple by remember { mutableStateOf<Topple?>(null) }
    var dropping by remember { mutableStateOf(false) }
    var hangX by remember { mutableFloatStateOf(-1f) }
    var next by remember { mutableStateOf(randomStone(density.density, 0)) }
    var best by remember { mutableFloatStateOf(0f) }
    var queued by remember { mutableStateOf(false) }
    var fallX by remember { mutableFloatStateOf(0f) }

    action.label = "Recomeçar"
    action.hint = when (stones.size) {
        0 -> "solte perto do centro de quem está embaixo"
        1 -> "1 pedra"
        else -> "${stones.size} pedras"
    }
    action.onClick = { if (!dropping) { stones.clear(); hangX = -1f } }

    BoxWithConstraints(Modifier.fillMaxSize().background(pal.cardBg)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val ground = h - with(density) { 26.dp.toPx() }
        val hangY = with(density) { 56.dp.toPx() }
        if (hangX < 0f) hangX = w / 2f
        val stackH = stones.sumOf { (it.h * STACK_OVERLAP).toDouble() }.toFloat()
        val cam by animateFloatAsState((stackH - (ground - hangY) * 0.5f).coerceAtLeast(0f), tween(500), label = "cam")

        fun drop() {
            if (dropping) { queued = true; return }
            dropping = true
            val stone = next.copy(x = hangX.coerceIn(next.w / 2, w - next.w / 2))
            fallX = stone.x
            scope.launch {
                val restY = ground + cam - stackH - stone.h / 2
                dropY.snapTo(hangY)
                dropY.animateTo(restY, tween(360, easing = FastOutLinearInEasing))
                stones.add(stone)
                val falls = findTopple(stones)
                if (falls != null) {
                    val (i, dir) = falls
                    // As pedras de cima giram pela borda da pedra i e caem.
                    var base = stones.take(i + 1).sumOf { (it.h * STACK_OVERLAP).toDouble() }.toFloat()
                    val moving = stones.drop(i + 1).map { s ->
                        val heightAbove = base + s.h / 2
                        base += s.h * STACK_OVERLAP
                        s to heightAbove
                    }
                    val support = stones[i]
                    val supportTop = stones.take(i).sumOf { (it.h * STACK_OVERLAP).toDouble() }.toFloat() + support.h
                    topple = Topple(moving, Offset(support.x + dir * support.w / 2, supportTop), dir)
                    repeat(stones.size - i - 1) { stones.removeAt(stones.size - 1) }
                    sound.knock()
                    toppleK.snapTo(0f)
                    launch {
                        kotlinx.coroutines.delay(260)
                        sound.tumble()
                        haptic(HapticKind.LONG_PRESS)
                    }
                    toppleK.animateTo(1f, tween(1100, easing = LinearEasing))
                    topple = null
                } else {
                    sound.knock()
                    haptic(HapticKind.CONFIRM)
                    best = max(best, stones.size.toFloat())
                    val (risk, dir) = riskOf(stones)
                    val amp = 1.5f + 9f * risk.pow(2)
                    wobble.snapTo(0f)
                    wobble.animateTo(0f, spring(dampingRatio = 0.16f, stiffness = 60f), initialVelocity = amp * 9f * dir)
                }
                next = randomStone(density.density, stones.size)
                dropping = false
                if (queued) { queued = false; drop() } else hangX = w / 2f
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Pedrinhas para empilhar" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        hangX = down.position.x
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            hangX = ch.position.x
                            ch.consume()
                        }
                        drop()
                    }
                }
        ) {
            val g = ground + cam
            drawLine(Color(0xFF2C2C30), Offset(16f, g + 2f), Offset(size.width - 16f, g + 2f), strokeWidth = 2.dp.toPx())
            val base = stones.firstOrNull()
            val pivot = Offset(base?.x ?: (size.width / 2), g)
            var top = g
            rotate(wobble.value, pivot) {
                stones.forEach { s ->
                    drawRock(Offset(s.x, top - s.h / 2), s.w / 2, s.h / 2, s.seed, shadow = false)
                    top -= s.h * STACK_OVERLAP
                }
            }
            topple?.let { tp ->
                val k = toppleK.value
                val ang = tp.dir * 100f * k.pow(1.7f)
                val pv = Offset(tp.pivot.x, g - tp.pivot.y)
                val drop = (k - 0.45f).coerceAtLeast(0f).pow(2) * size.height * 1.6f
                val a = (1f - (k - 0.7f).coerceAtLeast(0f) / 0.3f).coerceIn(0f, 1f)
                translate(left = tp.dir * drop * 0.25f, top = drop) {
                    rotate(ang, pv) {
                        tp.stones.forEach { (s, above) -> drawRock(Offset(s.x, g - above), s.w / 2, s.h / 2, s.seed, alpha = a, shadow = false) }
                    }
                }
            }
            val sw = 1.5.dp.toPx()
            if (!dropping) {
                val x = hangX.coerceIn(next.w / 2, size.width - next.w / 2)
                drawLine(
                    pal.accent.copy(alpha = 0.55f), Offset(x, hangY + next.h / 2 + 4f), Offset(x, top - 6f),
                    strokeWidth = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f))
                )
                drawRock(Offset(x, hangY), next.w / 2, next.h / 2, next.seed, rim = Color(0xFFF2F2F2))
            } else if (topple == null && dropY.isRunning) {
                drawRock(Offset(fallX, dropY.value), next.w / 2, next.h / 2, next.seed, rim = Color(0xFFF2F2F2))
            }
        }
    }
}

private fun randomStone(density: Float, level: Int): Stone {
    val shrink = (1f - level * 0.035f).coerceAtLeast(0.55f)
    val w = (Random.nextInt(78, 138) * shrink) * density
    return Stone(x = 0f, w = w, h = w * Random.nextDouble(0.34, 0.48).toFloat(), seed = Random.nextInt())
}

// ---------- Jogo 4: Lago ----------

private data class Ripple(val x: Float, val y: Float, val t0: Long, val strength: Float, val r0: Float = 0f, val echo: Boolean = false) {
    val echoed = mutableSetOf<Int>()
}

private class Fish(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float, val phase: Float)

private data class PondRock(val fx: Float, val fy: Float, val rxDp: Float, val ryDp: Float, val seed: Int)

private val pondRocks = listOf(
    PondRock(0.22f, 0.66f, 32f, 23f, 5),
    PondRock(0.80f, 0.46f, 23f, 17f, 9),
    PondRock(0.56f, 0.14f, 15f, 11f, 2)
)

@Composable
internal fun PondGame(pal: Pal, sound: WeekendSound, haptic: (HapticKind) -> Unit, action: GameAction) {
    val density = LocalDensity.current
    val ripples = remember { mutableStateListOf<Ripple>() }
    var frame by remember { mutableLongStateOf(0L) }
    var rain by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<Offset?>(null) }
    var fleeFrom by remember { mutableStateOf<Offset?>(null) }
    var fleeUntil by remember { mutableLongStateOf(0L) }
    var area by remember { mutableStateOf(Size.Zero) }
    val rockHit = remember { mutableStateListOf(0L, 0L, 0L) }
    val fish = remember { mutableListOf<Fish>() }
    val speed = with(density) { 70.dp.toPx() } // px por segundo
    val margin = with(density) { 30.dp.toPx() }

    fun rockGeom(i: Int): Pair<Offset, Size> {
        val r = pondRocks[i]
        return Offset(area.width * r.fx, area.height * r.fy) to with(density) { Size(r.rxDp.dp.toPx(), r.ryDp.dp.toPx()) }
    }

    action.label = if (rain) "Parar a chuva" else "Chuva"
    action.hint = "peixes vêm na onda e fogem da pedra"
    action.onClick = { rain = !rain }

    LaunchedEffect(Unit) {
        var last = 0L
        var nextDrop = 0L
        while (true) {
            withFrameMillis { t ->
                val dt = if (last == 0L) 16f else (t - last).coerceAtMost(50).toFloat()
                last = t
                frame = t
                if (area.width <= 0f) return@withFrameMillis
                if (fish.isEmpty()) {
                    repeat(3) { i ->
                        fish += Fish(area.width * (0.3f + 0.2f * i), area.height * (0.35f + 0.15f * i), 0.02f, 0.01f, if (i == 0) 1.2f else 0.9f, i * 2f)
                    }
                }
                val now = System.currentTimeMillis()
                val tgt = target
                val flee = fleeFrom.takeIf { now < fleeUntil }
                fish.forEachIndexed { i, f ->
                    val goal = when {
                        flee != null -> {
                            val d = Offset(f.x - flee.x, f.y - flee.y)
                            val len = d.getDistance().coerceAtLeast(1f)
                            Offset(f.x + d.x / len * 300f, f.y + d.y / len * 300f)
                        }
                        tgt != null -> tgt + Offset((i - 1) * 40f, (i % 2) * 30f)
                        else -> Offset(area.width * (0.5f + 0.35f * sin(t / 6000f + f.phase)), area.height * (0.5f + 0.3f * sin(t / 8000f + f.phase * 1.7f)))
                    }
                    val dx = goal.x - f.x
                    val dy = goal.y - f.y
                    val d = hypot(dx, dy).coerceAtLeast(1f)
                    val sp = when { flee != null -> 0.22f; tgt != null -> 0.11f; else -> 0.035f }
                    f.vx += (dx / d * sp - f.vx) * 0.03f * dt / 16f
                    f.vy += (dy / d * sp - f.vy) * 0.03f * dt / 16f
                    f.x = (f.x + f.vx * dt).coerceIn(margin, area.width - margin)
                    f.y = (f.y + f.vy * dt).coerceIn(margin, area.height - margin)
                }
                // Onda que chega numa pedra bate e volta: nasce uma onda menor em volta da pedra.
                val born = mutableListOf<Ripple>()
                ripples.forEach { r ->
                    val rad = r.r0 + (now - r.t0) / 1000f * speed
                    for (k in pondRocks.indices) {
                        if (k in r.echoed || r.echo || r.strength < 0.3f) continue
                        val (c, s) = rockGeom(k)
                        val dist = hypot(c.x - r.x, c.y - r.y)
                        if (dist < 1f) { r.echoed += k; continue }
                        if (rad >= dist - (s.width + s.height) / 2f) {
                            r.echoed += k
                            born += Ripple(c.x, c.y, now, r.strength * 0.4f, r0 = (s.width + s.height) / 2f, echo = true).also { it.echoed += k }
                            rockHit[k] = now
                        }
                    }
                }
                ripples.addAll(born)
                ripples.removeAll { now - it.t0 > 3200 }
            }
            val now = System.currentTimeMillis()
            if (rain && now > nextDrop && area.width > 0) {
                ripples.add(Ripple(Random.nextFloat() * area.width, Random.nextFloat() * area.height, now, 0.3f))
                if (Random.nextInt(4) == 0) sound.note(Random.nextInt(7), 0.12f)
                nextDrop = now + Random.nextLong(450, 1300)
            }
            if (target != null && ripples.none { it.strength >= 1f && now - it.t0 < 4000 }) target = null
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E10))
            .semantics { contentDescription = "Lago. Toque na água ou nas pedras" }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val now = System.currentTimeMillis()
                    val hitRock = pondRocks.indices.firstOrNull { k ->
                        val (c, s) = rockGeom(k)
                        val nx = (p.x - c.x) / s.width
                        val ny = (p.y - c.y) / s.height
                        nx * nx + ny * ny <= 1.15f
                    }
                    if (hitRock != null) {
                        val (c, s) = rockGeom(hitRock)
                        rockHit[hitRock] = now
                        ripples.add(Ripple(c.x, c.y, now, 0.6f, r0 = (s.width + s.height) / 2f).also { it.echoed += hitRock })
                        fleeFrom = c
                        fleeUntil = now + 1800
                        target = null
                        sound.plip()
                        haptic(HapticKind.CONFIRM)
                    } else {
                        ripples.add(Ripple(p.x, p.y, now, 1f))
                        target = p
                        fleeUntil = 0L
                        val idx = ((p.x / size.width.toFloat()) * 7).toInt().coerceIn(0, 6)
                        sound.note(idx, 0.55f)
                        haptic(HapticKind.TICK)
                    }
                }
            }
    ) {
        @Suppress("UNUSED_EXPRESSION") frame
        if (area != size) area = size
        val now = System.currentTimeMillis()
        val sw = 1.5.dp.toPx()

        // Ondas (por baixo das pedras e da folha).
        ripples.forEach { r ->
            val age = (now - r.t0) / 1000f
            val rings = when { r.echo -> 1; r.strength >= 0.9f -> 3; else -> 2 }
            // Eco da pedra e chuva somem mais rápido (onda menor).
            val life = when { r.echo -> 1.1f; r.strength < 0.5f -> 1.6f; else -> 2.8f }
            for (i in 0 until rings) {
                val a = age - i * 0.28f
                if (a <= 0f) continue
                val rad = r.r0 + a * speed * (if (r.echo) 0.6f else 1f)
                val alpha = ((1f - a / life) * 0.85f * r.strength).coerceIn(0f, 1f)
                if (alpha > 0.01f) drawCircle(pal.ink.copy(alpha = alpha), rad, Offset(r.x, r.y), style = Stroke(sw))
            }
        }

        // Peixes.
        fish.forEach { f ->
            val ang = Math.toDegrees(kotlin.math.atan2(f.vy.toDouble(), f.vx.toDouble())).toFloat()
            val c = Offset(f.x, f.y)
            val l = 15.dp.toPx() * f.size
            val wig = sin(now / 180f + f.phase) * 0.25f
            rotate(ang, c) {
                drawOval(pal.accent.copy(alpha = 0.8f), Offset(c.x - l, c.y - l * 0.36f), Size(l * 1.6f, l * 0.72f))
                val tail = Path().apply {
                    moveTo(c.x - l * 0.9f, c.y)
                    lineTo(c.x - l * 1.5f, c.y - l * (0.4f + wig))
                    lineTo(c.x - l * 1.5f, c.y + l * (0.4f - wig))
                    close()
                }
                drawPath(tail, pal.accent.copy(alpha = 0.65f))
            }
        }

        // Folha de vitória-régia (com o corte).
        val pad = Offset(size.width * 0.72f, size.height * 0.84f)
        val pr = 30.dp.toPx()
        val leaf = Path().apply {
            moveTo(pad.x, pad.y)
            arcTo(Rect(pad - Offset(pr, pr * 0.8f), Size(pr * 2, pr * 1.6f)), 20f, 320f, false)
            close()
        }
        drawPath(leaf, Color(0xFF1C211F))
        drawPath(leaf, Color(0xFF46504B), style = Stroke(sw))
        for (k in 0 until 5) {
            val a = Math.toRadians((60 + k * 60).toDouble())
            drawLine(Color(0xFF2E3633), pad, pad + Offset(cos(a).toFloat() * pr * 0.8f, sin(a).toFloat() * pr * 0.65f), strokeWidth = 1.dp.toPx())
        }

        // Pedras: sólidas, por cima das ondas. Quando uma onda bate, a borda molhada brilha.
        pondRocks.forEachIndexed { k, r ->
            val c = Offset(size.width * r.fx, size.height * r.fy)
            val rx = r.rxDp.dp.toPx()
            val ry = r.ryDp.dp.toPx()
            val hit = ((1f - (now - rockHit[k]) / 900f)).coerceIn(0f, 1f)
            drawPath(
                blobPath(c, rx + 4.dp.toPx(), ry + 4.dp.toPx(), r.seed),
                pal.ink.copy(alpha = 0.12f + 0.7f * hit),
                style = Stroke((1f + 1.5f * hit).dp.toPx())
            )
            drawRock(c, rx, ry, r.seed)
        }
    }
}
