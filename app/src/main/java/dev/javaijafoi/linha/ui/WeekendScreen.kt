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
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.MobileOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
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
    BOLHAS("Bolhas", "estourar ou acertar"),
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
    // Botões de som e vibração dentro dos jogos (valem para todos e ficam guardados).
    val fdsPrefs = remember { context.getSharedPreferences("linha_fds", Context.MODE_PRIVATE) }
    var soundOn by remember { mutableStateOf(fdsPrefs.getBoolean("jogos_som", true)) }
    var vibraOn by remember { mutableStateOf(fdsPrefs.getBoolean("jogos_vibra", true)) }
    sound.muted = !soundOn
    val buzz = rememberBuzz(settings.hapticsEnabled && vibraOn)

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
                hasImage = settings.weekendBgStamp != 0L,
                nowMs = now,
                untilMs = untilMs,
                peek = peek,
                haptic = haptic,
                onPick = { gameKey = it.name },
                onExit = onExit,
                onOpenSettings = onOpenSettings
            )
        } else {
            GameFrame(
                g, pal, now,
                soundOn = soundOn,
                vibraOn = vibraOn,
                onToggleSound = {
                    soundOn = !soundOn
                    fdsPrefs.edit().putBoolean("jogos_som", soundOn).apply()
                },
                onToggleVibra = {
                    vibraOn = !vibraOn
                    fdsPrefs.edit().putBoolean("jogos_vibra", vibraOn).apply()
                },
                onBack = { gameKey = null }
            ) {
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
    /** Tem imagem de fundo: texto pequeno na tinta do tema, sombra atrás do relógio, cartões translúcidos. */
    hasImage: Boolean,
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
    // Com imagem de fundo o cinza não dá contraste: texto pequeno vai na tinta do tema.
    val small = if (hasImage) pal.ink else pal.muted
    val tiny = if (hasImage) pal.ink.copy(alpha = 0.9f) else pal.dim

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = SimpleDateFormat("EEEE, d 'de' MMMM", ptBrLocale).format(Date(nowMs)),
                color = small,
                fontFamily = pal.primaryFont,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Ajustes",
                tint = if (hasImage) pal.ink.copy(alpha = 0.9f) else pal.dim.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onOpenSettings() }
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (hasImage) Modifier.weekendClockShade(pal) else Modifier),
            contentAlignment = Alignment.Center
        ) {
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
                        fontWeight = when (pal.tema) {
                            dev.javaijafoi.linha.data.Tema.GRADE -> FontWeight.Black
                            dev.javaijafoi.linha.data.Tema.RECREIO -> FontWeight.Bold
                            dev.javaijafoi.linha.data.Tema.CABINE, dev.javaijafoi.linha.data.Tema.PAPEL -> FontWeight.Normal
                            else -> FontWeight.Light
                        },
                        fontSize = 92.sp,
                        letterSpacing = if (pal.tema == dev.javaijafoi.linha.data.Tema.GRADE) (-6).sp else (-2).sp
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
                        color = small,
                        fontFamily = pal.primaryFont,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (peek) "segure o relógio para voltar à semana"
                    else "segure o relógio para espiar a semana",
                    color = tiny,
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
                    GameCard(g, pal, statsLine(g, stats.getValue(g)), Modifier.weight(1f), hasImage) { haptic(HapticKind.TICK); onPick(g) }
                }
            }
        }
        val total = stats.values.sumOf { it.total }
        if (total > 0) {
            Text(
                text = "placar do modo: ${pts(total)} pontos",
                color = tiny,
                fontFamily = pal.primaryFont,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun GameCard(game: FdsGame, pal: Pal, stats: String?, modifier: Modifier, hasImage: Boolean, onClick: () -> Unit) {
    // Com imagem: cartão quase cheio (o Clássico usa um grafite translúcido no lugar do branco 7%).
    val cardBg = when {
        !hasImage -> pal.cardBg
        pal.tema == dev.javaijafoi.linha.data.Tema.CLASSICO -> Color(0xFF141519).copy(alpha = 0.78f)
        else -> pal.cardBg.copy(alpha = 0.88f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(gameSkin(pal).corner))
            .background(cardBg)
            .border(1.dp, pal.line.copy(alpha = if (pal.tema == dev.javaijafoi.linha.data.Tema.CABINE) 1f else 0.6f), RoundedCornerShape(gameSkin(pal).corner))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Canvas(Modifier.size(26.dp)) { drawGameIcon(game, pal.accent) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(pal.t(game.title), color = pal.ink, fontFamily = pal.primaryFont, fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
    soundOn: Boolean,
    vibraOn: Boolean,
    onToggleSound: () -> Unit,
    onToggleVibra: () -> Unit,
    onBack: () -> Unit,
    content: @Composable BoxScope.(GameAction) -> Unit
) {
    val action = remember(game) { GameAction() }
    val subtitle = when (game) {
        FdsGame.BOLHAS -> "Livre: estoure à vontade. Acender: estoure a que acende. Memória: repita a sequência."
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
            Text(pal.t(game.title), color = pal.ink, fontFamily = pal.primaryFont, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onToggleSound() }
            ) {
                Icon(
                    if (soundOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (soundOn) "Som ligado" else "Som desligado",
                    tint = if (soundOn) pal.ink else pal.dim,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onToggleVibra() }
            ) {
                Icon(
                    if (vibraOn) Icons.Rounded.Vibration else Icons.Rounded.MobileOff,
                    contentDescription = if (vibraOn) "Vibração ligada" else "Vibração desligada",
                    tint = if (vibraOn) pal.ink else pal.dim,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(hhmm(nowMs), color = pal.muted, fontFamily = pal.timeFont, fontSize = 14.sp)
        }
        Text(subtitle, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(gameSkin(pal).corner))
        ) { content(action) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
            Text(action.hint, color = pal.dim, fontFamily = pal.primaryFont, fontSize = 12.5.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (action.label.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(gameSkin(pal).smallCorner))
                        .border(1.dp, gameSkin(pal).button, RoundedCornerShape(gameSkin(pal).smallCorner))
                        .clickable { action.onClick() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) { Text(pal.t(action.label), color = pal.ink, fontFamily = pal.primaryFont, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}


// ---------- Jogo 1: Bolhas ----------

/** Bolhas: "Livre" (estourar à vontade), "Acender" (estourar a que acende) e "Memória". */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BubblesGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("linha_fds", Context.MODE_PRIVATE) }
    var mode by remember { mutableIntStateOf(prefs.getInt("bolhas_modo", 0).coerceIn(0, 2)) }
    var sizeIdx by remember { mutableIntStateOf(prefs.getInt("bolhas_tamanho", 1).coerceIn(0, 2)) }
    // Bolhas grandes, médias ou pequenas: muda quantas cabem na folha.
    val (cols, rows) = listOf(4 to 6, 5 to 8, 7 to 11)[2 - sizeIdx]
    Column(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Chips(listOf("Livre", "Acender", "Memória"), mode, pal) {
                if (it != mode) {
                    mode = it
                    prefs.edit().putInt("bolhas_modo", it).apply()
                    buzz(Buzz.TICK)
                }
            }
            Chips(listOf("P", "M", "G"), sizeIdx, pal) {
                if (it != sizeIdx) {
                    sizeIdx = it
                    prefs.edit().putInt("bolhas_tamanho", it).apply()
                    buzz(Buzz.TICK)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.runtime.key(mode, sizeIdx) {
                when (mode) {
                    0 -> FreeBubbles(pal, sound, buzz, action, cols, rows)
                    1 -> LightBubbles(pal, sound, buzz, action, cols, rows)
                    else -> MemoryBubbles(pal, sound, buzz, action, cols, rows)
                }
            }
        }
    }
}

/** Centro e raio de cada bolha da folha (a mesma grade nos dois jeitos). */
private class BubbleGrid(w: Float, h: Float, val cols: Int, val rows: Int) {
    val cellW = w / cols
    val cellH = h / rows
    val r = min(cellW, cellH) * 0.42f
    val offX = (w - cellW * cols) / 2f
    fun center(i: Int) = Offset(offX + (i % cols + 0.5f) * cellW, (i / cols + 0.5f) * cellH)
    fun at(p: Offset, slack: Float = 1.1f): Int {
        val c = ((p.x - offX) / cellW).toInt()
        val rr = (p.y / cellH).toInt()
        if (c !in 0 until cols || rr !in 0 until rows) return -1
        val i = rr * cols + c
        return if ((p - center(i)).getDistance() > r * slack) -1 else i
    }
}

private fun DrawScope.drawBubble(center: Offset, r: Float, sk: GameSkin, idx: Int) {
    when (sk.bubble) {
        BubbleLook.VIDRO -> {
            drawCircle(
                Brush.radialGradient(
                    listOf(sk.bubbleColors[0], sk.bubbleColors.getOrElse(1) { sk.bubbleColors[0] }),
                    center = center + Offset(-r * 0.3f, -r * 0.35f),
                    radius = r * 1.3f
                ),
                r, center
            )
            drawCircle(sk.bubbleRim, r, center, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.18f), r * 0.16f, center + Offset(-r * 0.38f, -r * 0.4f))
        }
        // Papel: círculo impresso, tinta por cima e uma sombra deslocada como gravura.
        BubbleLook.PAPEL -> {
            drawCircle(sk.bubbleRim.copy(alpha = 0.16f), r, center + Offset(r * 0.1f, r * 0.12f))
            drawCircle(sk.bubbleColors[0], r, center)
            drawCircle(sk.bubbleRim, r, center, style = Stroke(1.3.dp.toPx()))
            drawArc(
                sk.bubbleRim.copy(alpha = 0.55f), 200f, 70f, false,
                topLeft = center - Offset(r * 0.62f, r * 0.62f), size = Size(r * 1.24f, r * 1.24f),
                style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        // Cabine: anel de instrumento com mira no centro.
        BubbleLook.ANEL -> {
            drawCircle(sk.bubbleColors[0], r, center)
            drawCircle(sk.bubbleRim, r, center, style = Stroke(1.5.dp.toPx()))
            val t = r * 0.18f
            drawLine(sk.bubbleRim, center - Offset(t, 0f), center + Offset(t, 0f), 1.dp.toPx())
            drawLine(sk.bubbleRim, center - Offset(0f, t), center + Offset(0f, t), 1.dp.toPx())
        }
        // Recreio: bala colorida com brilho.
        BubbleLook.BALA -> {
            drawCircle(sk.bubbleColors[idx % sk.bubbleColors.size], r, center)
            drawCircle(Color.White.copy(alpha = 0.55f), r * 0.2f, center + Offset(-r * 0.36f, -r * 0.38f))
        }
        // Grade: disco chapado.
        BubbleLook.DISCO -> drawCircle(sk.bubbleColors[0], r * 0.92f, center)
    }
}

@Composable
private fun FreeBubbles(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction, cols: Int, rows: Int) {
    val sk = remember(pal) { gameSkin(pal) }
    val n = cols * rows
    val popped = remember { mutableStateListOf<Long>().apply { repeat(n) { add(0L) } } }
    var frame by remember { mutableLongStateOf(0L) }

    fun newSheet() {
        for (i in popped.indices) popped[i] = 0L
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
        val grid = BubbleGrid(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), cols, rows)
        fun hit(p: Offset) {
            val i = grid.at(p)
            if (i >= 0 && popped[i] == 0L) {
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
            for (i in 0 until n) {
                val center = grid.center(i)
                val t = popped[i]
                if (t == 0L) {
                    drawBubble(center, grid.r, sk, i)
                } else {
                    val k = ((nowT - t) / 160f).coerceIn(0f, 1f)
                    val rad = grid.r * (1f - 0.14f * k)
                    if (k < 1f) drawCircle(pal.accent.copy(alpha = 0.25f * (1 - k)), grid.r * (1 + 0.3f * k), center)
                    drawCircle(
                        sk.bubblePopped, rad, center,
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    )
                }
            }
        }
    }
}

/** Cartão de resultado sobre a folha (fim de nível ou de partida). */
@Composable
private fun BoxScope.ResultCard(pal: Pal, title: String, line: String, call: String, onTap: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .align(Alignment.Center)
            .clip(RoundedCornerShape(gameSkin(pal).corner))
            .background(gameSkin(pal).overlay)
            .border(1.dp, pal.line, RoundedCornerShape(gameSkin(pal).corner))
            .clickable { onTap() }
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        Text(title, color = pal.ink, fontFamily = pal.primaryFont, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        Text(line, color = pal.accent, fontFamily = pal.primaryFont, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Text(call, color = pal.muted, fontFamily = pal.primaryFont, fontSize = 12.sp)
    }
}

/**
 * "Acender": as bolhas acendem uma por vez; tocar estoura. Cada bolha acende uma vez só, e a
 * folha acaba quando todas foram estouradas ou escaparam. No fim vem o resultado: acertando
 * 70% ou mais, o próximo nível é mais rápido; abaixo disso, a partida acaba.
 */
@Composable
private fun LightBubbles(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction, cols: Int, rows: Int) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val n = cols * rows
    val hitAt = remember { mutableStateListOf<Long>().apply { repeat(n) { add(0L) } } }
    val missAt = remember { mutableStateListOf<Long>().apply { repeat(n) { add(0L) } } }
    var lit by remember { mutableIntStateOf(-1) }
    var litAt by remember { mutableLongStateOf(0L) }
    var litFor by remember { mutableLongStateOf(1300L) }
    var level by remember { mutableIntStateOf(1) }
    var combo by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var sheetScore by remember { mutableIntStateOf(0) }
    // 0 jogando, 1 nível passado, 2 fim de partida
    var phase by remember { mutableIntStateOf(0) }
    var run by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(FdsScore.get(context, FdsGame.BOLHAS).best) }
    var frame by remember { mutableLongStateOf(0L) }

    val hits = hitAt.count { it != 0L }
    val misses = missAt.count { it != 0L }
    val need = (n * 0.7f).let { kotlin.math.ceil(it.toDouble()).toInt() }

    fun newSheet(nextLevel: Int, keepScore: Boolean) {
        for (i in 0 until n) { hitAt[i] = 0L; missAt[i] = 0L }
        lit = -1; combo = 0; sheetScore = 0
        level = nextLevel
        if (!keepScore) score = 0
        phase = 0
        run++
    }
    action.label = "Recomeçar"
    action.hint = when (phase) {
        0 -> "nível $level · ${pts(score)} pts · $hits de $n (precisa $need)"
        1 -> "nível $level concluído · ${pts(score)} pts"
        else -> "fim · ${pts(score)} pts · recorde ${pts(best)}"
    }
    action.onClick = { buzz(Buzz.CLICK); newSheet(1, keepScore = false) }

    LaunchedEffect(run) {
        delay(700)
        // Cada nível 15% mais rápido; dentro da folha ainda acelera um pouco.
        val base = maxOf(380.0, 1300.0 * Math.pow(0.85, (level - 1).toDouble()))
        var last = -1
        while (phase == 0) {
            withFrameMillis { frame = it }
            val now = System.currentTimeMillis()
            if (lit < 0) {
                val free = (0 until n).filter { hitAt[it] == 0L && missAt[it] == 0L && it != last }
                if (free.isEmpty() && (0 until n).none { hitAt[it] == 0L && missAt[it] == 0L }) {
                    // Folha acabou: bate o ponto.
                    val passed = hitAt.count { it != 0L } >= need
                    if (passed) {
                        phase = 1
                        buzz(Buzz.HEAVY)
                        listOf(0, 2, 4).forEach { sound.note(it + 1, 0.35f) }
                    } else {
                        phase = 2
                        FdsScore.bumpBest(context, FdsGame.BOLHAS, score)
                        if (score > best) best = score
                        buzz(Buzz.ERRO)
                        sound.note(0, 0.35f)
                    }
                    break
                }
                val pick = (if (free.isEmpty()) (0 until n).filter { hitAt[it] == 0L && missAt[it] == 0L } else free).random()
                val done = (hitAt.count { it != 0L } + missAt.count { it != 0L }).toFloat() / n
                delay((Random.nextLong(180, 480) * (base / 1300.0)).toLong().coerceAtLeast(90))
                lit = pick
                last = pick
                litAt = System.currentTimeMillis()
                litFor = (base * (1.0 - 0.2 * done)).toLong()
            } else if (now - litAt > litFor) {
                missAt[lit] = now
                lit = -1
                combo = 0
                buzz(Buzz.TICK)
            }
        }
    }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val grid = BubbleGrid(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), cols, rows)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Bolhas que acendem" }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = { p ->
                        if (phase != 0) return@detectTapGestures
                        val i = grid.at(p, slack = 1.3f)
                        if (i >= 0 && i == lit) {
                            val fast = 1f - ((System.currentTimeMillis() - litAt).toFloat() / litFor).coerceIn(0f, 1f)
                            combo++
                            val got = (10 + (fast * 10).toInt() + minOf(combo, 10)) * level
                            score += got
                            sheetScore += got
                            hitAt[i] = System.currentTimeMillis()
                            lit = -1
                            sound.pop()
                            buzz(Buzz.CLICK)
                        }
                    })
                }
        ) {
            @Suppress("UNUSED_EXPRESSION") frame
            val nowT = System.currentTimeMillis()
            for (i in 0 until n) {
                val c = grid.center(i)
                val h = hitAt[i]
                val m = missAt[i]
                when {
                    h != 0L -> {
                        val k = ((nowT - h) / 200f).coerceIn(0f, 1f)
                        if (k < 1f) drawCircle(pal.accent.copy(alpha = 0.45f * (1 - k)), grid.r * (1 + 0.35f * k), c)
                        drawCircle(
                            sk.bubblePopped, grid.r * 0.86f, c,
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                        )
                    }
                    m != 0L -> {
                        drawBubble(c, grid.r, sk, i)
                        drawCircle(sk.board.copy(alpha = 0.6f), grid.r, c)
                        val k = ((nowT - m) / 420f).coerceIn(0f, 1f)
                        if (k < 1f) drawCircle(sk.bad.copy(alpha = 0.5f * (1 - k)), grid.r * (1 + 0.2f * k), c, style = Stroke(3.dp.toPx()))
                    }
                    else -> drawBubble(c, grid.r, sk, i)
                }
            }
            if (lit >= 0) {
                val c = grid.center(lit)
                val left = 1f - ((nowT - litAt).toFloat() / litFor).coerceIn(0f, 1f)
                drawCircle(pal.accent.copy(alpha = 0.25f + 0.6f * left), grid.r, c)
                drawCircle(pal.accent, grid.r * 1.08f, c, style = Stroke(2.dp.toPx()))
                drawArc(
                    color = sk.timer,
                    startAngle = -90f,
                    sweepAngle = 360f * left,
                    useCenter = false,
                    topLeft = c - Offset(grid.r * 1.22f, grid.r * 1.22f),
                    size = Size(grid.r * 2.44f, grid.r * 2.44f),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        when (phase) {
            1 -> ResultCard(pal, "Nível $level: passou!", "estourou $hits de $n · +${pts(sheetScore)} pts", "toque para o nível ${level + 1}, mais rápido") {
                buzz(Buzz.CLICK); newSheet(level + 1, keepScore = true)
            }
            2 -> ResultCard(
                pal,
                "${pts(score)} pontos",
                "estourou $hits de $n (precisava $need) · " + if (score >= best && score > 0) "recorde novo!" else "recorde ${pts(best)}",
                "toque para jogar de novo"
            ) { buzz(Buzz.CLICK); newSheet(1, keepScore = false) }
        }
    }
}

/**
 * "Memória": as bolhas acendem numa sequência; repita na mesma ordem. A cada acerto a
 * sequência ganha mais uma e passa mais rápido. Errou, acaba.
 */
@Composable
private fun MemoryBubbles(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction, cols: Int, rows: Int) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("linha_fds", Context.MODE_PRIVATE) }
    val n = cols * rows
    val seq = remember { mutableStateListOf<Int>() }
    var pos by remember { mutableIntStateOf(0) }
    // 0 mostrando, 1 sua vez, 2 errou
    var phase by remember { mutableIntStateOf(0) }
    var showing by remember { mutableIntStateOf(-1) }
    var run by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(prefs.getInt("bolhas_memoria_recorde", 0)) }
    val flash = remember { mutableStateListOf<Long>().apply { repeat(n) { add(0L) } } }
    var wrongIdx by remember { mutableIntStateOf(-1) }
    var frame by remember { mutableLongStateOf(0L) }

    fun restart() {
        seq.clear(); pos = 0; phase = 0; wrongIdx = -1; run++
    }
    val reached = if (phase == 2) seq.size - 1 else seq.size - 1
    action.label = "Recomeçar"
    action.hint = when (phase) {
        0 -> "olhe a sequência · ${seq.size} bolhas"
        1 -> "sua vez: ${pos} de ${seq.size}"
        else -> "chegou a ${reached.coerceAtLeast(0)} · recorde $best"
    }
    action.onClick = { buzz(Buzz.CLICK); restart() }

    LaunchedEffect(run, seq.size) {
        if (phase != 0) return@LaunchedEffect
        if (seq.isEmpty()) {
            seq.add(Random.nextInt(n))
            return@LaunchedEffect
        }
        delay(650)
        // Cada rodada um pouco mais rápida.
        val on = maxOf(230L, (620 * Math.pow(0.93, (seq.size - 1).toDouble())).toLong())
        for (i in seq) {
            showing = i
            sound.note(i % 7, 0.4f)
            buzz(Buzz.TICK)
            delay(on)
            showing = -1
            delay(on / 2)
        }
        pos = 0
        phase = 1
    }
    LaunchedEffect(Unit) { while (true) withFrameMillis { frame = it } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val grid = BubbleGrid(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), cols, rows)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Bolhas da memória" }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = { p ->
                        if (phase != 1) return@detectTapGestures
                        val i = grid.at(p, slack = 1.2f)
                        if (i < 0) return@detectTapGestures
                        flash[i] = System.currentTimeMillis()
                        if (i == seq[pos]) {
                            sound.note(i % 7, 0.4f)
                            pos++
                            if (pos == seq.size) {
                                buzz(Buzz.CLICK)
                                if (seq.size > best) {
                                    best = seq.size
                                    prefs.edit().putInt("bolhas_memoria_recorde", best).apply()
                                }
                                phase = 0
                                var next = Random.nextInt(n)
                                while (n > 1 && next == seq.last()) next = Random.nextInt(n)
                                seq.add(next)
                            } else buzz(Buzz.TICK)
                        } else {
                            wrongIdx = seq[pos]
                            phase = 2
                            buzz(Buzz.ERRO)
                            sound.note(0, 0.3f)
                        }
                    })
                }
        ) {
            @Suppress("UNUSED_EXPRESSION") frame
            val nowT = System.currentTimeMillis()
            for (i in 0 until n) {
                val c = grid.center(i)
                drawBubble(c, grid.r, sk, i)
                val f = flash[i]
                if (f != 0L) {
                    val k = ((nowT - f) / 260f).coerceIn(0f, 1f)
                    if (k < 1f) drawCircle(pal.accent.copy(alpha = 0.55f * (1 - k)), grid.r * (1 + 0.25f * k), c)
                }
            }
            if (showing >= 0) {
                val c = grid.center(showing)
                drawCircle(pal.accent.copy(alpha = 0.85f), grid.r, c)
                drawCircle(pal.accent, grid.r * 1.1f, c, style = Stroke(2.dp.toPx()))
            }
            if (phase == 2 && wrongIdx >= 0) {
                drawCircle(sk.bad, grid.r * 1.12f, grid.center(wrongIdx), style = Stroke(3.dp.toPx()))
            }
        }
        if (phase == 2) {
            val got = (seq.size - 1).coerceAtLeast(0)
            ResultCard(
                pal,
                "Chegou a $got",
                if (got >= best && got > 0) "recorde novo!" else "recorde $best",
                "a certa era a do círculo vermelho · toque para jogar de novo"
            ) { buzz(Buzz.CLICK); restart() }
        }
    }
}
