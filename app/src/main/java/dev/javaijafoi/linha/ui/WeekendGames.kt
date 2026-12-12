package dev.javaijafoi.linha.ui

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.os.Vibrator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.javaijafoi.linha.data.Dir
import dev.javaijafoi.linha.data.FlowPuzzle
import dev.javaijafoi.linha.data.FlowRules
import dev.javaijafoi.linha.data.LetterMark
import dev.javaijafoi.linha.data.MergeRules
import dev.javaijafoi.linha.data.SudokuRules
import dev.javaijafoi.linha.data.WordRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min
import kotlin.random.Random

// ---------- Vibração dos jogos ----------

/** Tipos de vibração dos jogos (mais fortes e claros que o toque do sistema). */
enum class Buzz { TICK, CLICK, HEAVY, ERRO }

/**
 * Vibração direta pelo motor do celular, com duração e força próprias e marcada como vibração
 * de mídia/jogo. Assim não depende da "vibração ao tocar" do sistema, que o HyperOS desliga ou
 * corta (efeitos prontos do Android também somem em alguns Xiaomi).
 */
@Composable
fun rememberBuzz(enabled: Boolean): (Buzz) -> Unit {
    val context = LocalContext.current
    val vib = remember(context) { gameVibrator(context) }
    // Lido na hora: desligar no meio do jogo vale já (os jogos guardam a mesma função).
    val on by androidx.compose.runtime.rememberUpdatedState(enabled)
    return remember(vib) {
        { b -> if (on && vib != null && vib.hasVibrator()) runCatching { gameVibrate(vib, b) } }
    }
}

private fun gameVibrator(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }

private fun gameVibrate(vib: Vibrator, b: Buzz) {
    val amp = vib.hasAmplitudeControl()
    fun a(v: Int) = if (amp) v else VibrationEffect.DEFAULT_AMPLITUDE
    val effect = when (b) {
        Buzz.TICK -> VibrationEffect.createOneShot(20, a(120))
        Buzz.CLICK -> VibrationEffect.createOneShot(32, a(200))
        Buzz.HEAVY -> VibrationEffect.createOneShot(55, a(255))
        Buzz.ERRO -> VibrationEffect.createWaveform(longArrayOf(0, 28, 70, 28), intArrayOf(0, a(200), 0, a(200)), -1)
    }
    if (Build.VERSION.SDK_INT >= 33) {
        vib.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
    } else {
        @Suppress("DEPRECATION")
        vib.vibrate(
            effect,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
    }
}

private fun fdsPrefs(context: Context) = context.getSharedPreferences("linha_fds", Context.MODE_PRIVATE)

/** Placar histórico de um jogo (fica só no celular). */
data class FdsStats(
    val total: Int = 0,
    val best: Int = 0,
    val wins: Int = 0,
    val plays: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0
)

/** Pontuação local dos jogos do modo fim de semana, em SharedPreferences "linha_fds". */
object FdsScore {
    private fun k(g: FdsGame, f: String) = "placar_${g.name.lowercase()}_$f"

    fun get(context: Context, g: FdsGame): FdsStats {
        val p = fdsPrefs(context)
        return FdsStats(
            total = p.getInt(k(g, "total"), 0),
            best = p.getInt(k(g, "recorde"), if (g == FdsGame.SOMAR) p.getInt("somar_recorde", 0) else 0),
            wins = p.getInt(k(g, "vitorias"), 0),
            plays = p.getInt(k(g, "partidas"), 0),
            streak = p.getInt(k(g, "sequencia"), 0),
            bestStreak = p.getInt(k(g, "melhor_sequencia"), 0)
        )
    }

    /** Fecha uma partida: soma os pontos, conta vitória/derrota e atualiza recorde e sequência. */
    fun finish(context: Context, g: FdsGame, points: Int, win: Boolean): FdsStats {
        val s = get(context, g)
        val streak = if (win) s.streak + 1 else 0
        val n = FdsStats(
            total = s.total + points,
            best = maxOf(s.best, points),
            wins = s.wins + if (win) 1 else 0,
            plays = s.plays + 1,
            streak = streak,
            bestStreak = maxOf(s.bestStreak, streak)
        )
        save(context, g, n)
        return n
    }

    /** Pontos soltos (bolhas): só soma no total. */
    fun addPoints(context: Context, g: FdsGame, points: Int) {
        val s = get(context, g)
        save(context, g, s.copy(total = s.total + points))
    }

    fun bumpBest(context: Context, g: FdsGame, value: Int) {
        val s = get(context, g)
        if (value > s.best) save(context, g, s.copy(best = value))
    }

    private fun save(context: Context, g: FdsGame, s: FdsStats) {
        fdsPrefs(context).edit()
            .putInt(k(g, "total"), s.total)
            .putInt(k(g, "recorde"), s.best)
            .putInt(k(g, "vitorias"), s.wins)
            .putInt(k(g, "partidas"), s.plays)
            .putInt(k(g, "sequencia"), s.streak)
            .putInt(k(g, "melhor_sequencia"), s.bestStreak)
            .apply()
    }

    fun grandTotal(context: Context) = FdsGame.entries.sumOf { get(context, it).total }
}

private fun pl(n: Int, one: String, many: String) = "${pts(n)} " + if (n == 1) one else many

internal fun pts(n: Int): String = String.format(java.util.Locale("pt", "BR"), "%,d", n)

/** Linha curta do placar histórico para o cartão do jogo (null se nunca jogou). */
internal fun statsLine(g: FdsGame, s: FdsStats): String? = when (g) {
    FdsGame.BOLHAS -> if (s.total == 0) null else pl(s.total, "estourada", "estouradas") + if (s.best > 0) " · rec. ${pts(s.best)}" else ""
    FdsGame.PALAVRA -> if (s.plays == 0) null else pl(s.wins, "acerto", "acertos") + " · seq. ${s.streak}"
    FdsGame.SUDOKU -> if (s.wins == 0) null else pl(s.wins, "resolvido", "resolvidos") + " · ${pts(s.total)} pts"
    FdsGame.SOMAR -> if (s.best == 0) null else "recorde ${pts(s.best)}"
    FdsGame.CORES -> if (s.wins == 0) null else pl(s.wins, "ligado", "ligados") + " · ${pts(s.total)} pts"
}

@Composable
internal fun Chips(options: List<String>, selected: Int, pal: Pal, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(gameSkin(pal).smallCorner))
                    .background(if (sel) pal.ink else pal.cardBg)
                    .border(1.dp, if (sel) pal.ink else pal.line, RoundedCornerShape(gameSkin(pal).smallCorner))
                    .clickable { onPick(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(pal.t(label), color = if (sel) pal.bgTop else pal.ink, fontFamily = pal.primaryFont, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private fun DrawScope.centerText(tm: TextMeasurer, text: String, center: Offset, style: TextStyle) {
    val r = tm.measure(text, style)
    drawText(r, topLeft = Offset(center.x - r.size.width / 2f, center.y - r.size.height / 2f))
}

// ---------- Jogo 2: Palavra (5 letras) ----------


/**
 * Palavras de 5 letras: assets/palavras5.txt (para aceitar palpites; tirada das listas br.ispell
 * e pythonprobr/palavras, via o pacote MIT @andsfonseca/palavras-pt-br) e
 * assets/palavras5-respostas.txt (respostas comuns, escolhidas à mão).
 */
private object WordBank {
    @Volatile var all: Map<String, String>? = null
    @Volatile var answers: List<String> = emptyList()

    fun load(context: Context) {
        if (all != null) return
        val words = context.assets.open("palavras5.txt").bufferedReader().readLines().filter { it.isNotBlank() }
        answers = context.assets.open("palavras5-respostas.txt").bufferedReader().readLines().filter { it.isNotBlank() }
        val map = HashMap<String, String>(words.size * 2)
        for (w in words) map.putIfAbsent(WordRules.norm(w), w)
        for (w in answers) map[WordRules.norm(w)] = w
        all = map
    }
}

@Composable
internal fun WordGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val prefs = remember { fdsPrefs(context) }
    var ready by remember { mutableStateOf(WordBank.all != null) }
    var answer by remember { mutableStateOf("") }
    val rows = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var shake by remember { mutableIntStateOf(0) }
    var stats by remember { mutableStateOf(FdsScore.get(context, FdsGame.PALAVRA)) }
    val shakeX = remember { Animatable(0f) }

    fun save() {
        prefs.edit().putString("pal_resposta", answer).putString("pal_linhas", rows.joinToString(",")).apply()
    }
    fun newRound() {
        val pool = WordBank.answers
        var next = pool.random()
        if (pool.size > 1) while (next == answer) next = pool.random()
        answer = next
        rows.clear()
        input = ""
        message = ""
        save()
    }
    val won = rows.isNotEmpty() && rows.last() == WordRules.norm(answer)
    val over = won || rows.size >= 6

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { WordBank.load(context.applicationContext) }
        val saved = prefs.getString("pal_resposta", null)
        if (saved != null && WordBank.answers.contains(saved)) {
            answer = saved
            rows.clear()
            rows.addAll((prefs.getString("pal_linhas", "") ?: "").split(',').filter { it.length == 5 })
        } else newRound()
        ready = true
    }
    LaunchedEffect(shake) {
        if (shake > 0) {
            for (x in listOf(10f, -10f, 7f, -7f, 3f, 0f)) shakeX.animateTo(x, tween(40))
        }
    }

    action.label = "Outra palavra"
    action.hint = if (over) "era ${answer.uppercase()} · ${pts(stats.total)} pts no total"
    else pl(stats.wins, "acerto", "acertos") + " · sequência ${stats.streak} (recorde ${stats.bestStreak})"
    action.onClick = { buzz(Buzz.CLICK); newRound() }

    fun type(c: Char) {
        if (over || input.length >= 5) return
        input += c
        message = ""
        buzz(Buzz.TICK)
    }
    fun erase() {
        if (input.isEmpty()) return
        input = input.dropLast(1)
        message = ""
        buzz(Buzz.TICK)
    }
    fun submit() {
        if (over) return
        if (input.length < 5) {
            message = "faltam letras"; buzz(Buzz.ERRO); shake++; return
        }
        if (WordBank.all?.containsKey(input) != true) {
            message = "não conheço essa palavra"; buzz(Buzz.ERRO); shake++; return
        }
        rows.add(input)
        input = ""
        save()
        val marks = WordRules.score(rows.last(), answer)
        if (marks.all { it == LetterMark.CERTA }) {
            val got = (7 - rows.size) * 10
            stats = FdsScore.finish(context, FdsGame.PALAVRA, got, win = true)
            message = listOf("na mosca!", "isso aí!", "boa!", "acertou!", "uau!", "ufa!")[rows.size - 1] + " +$got pontos"
            buzz(Buzz.HEAVY)
            listOf(0, 2, 4).forEachIndexed { i, n -> sound.note(n + i, 0.4f) }
        } else {
            buzz(Buzz.CLICK)
            if (rows.size >= 6) {
                stats = FdsScore.finish(context, FdsGame.PALAVRA, 0, win = false)
                message = "fica para a próxima"
            }
        }
    }

    // Melhor marca de cada letra para o teclado.
    val keyMarks = HashMap<Char, LetterMark>()
    for (r in rows) {
        WordRules.score(r, answer).forEachIndexed { i, m ->
            val c = r[i]
            val prev = keyMarks[c]
            if (prev == null || m.ordinal < prev.ordinal) keyMarks[c] = m
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(top = 4.dp)
    ) {
        if (!ready) {
            Text("abrindo o dicionário…", color = pal.dim, fontFamily = pal.primaryFont, fontSize = 13.sp)
            return@Column
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f).widthIn(max = 300.dp).fillMaxWidth()
        ) {
            for (r in 0 until 6) {
                val submitted = rows.getOrNull(r)
                val text = submitted ?: if (r == rows.size) input else ""
                val marks = submitted?.let { WordRules.score(it, answer) }
                // Mostra com acento quando a palavra existe ("LIMÃO").
                val shown = submitted?.let { WordBank.all?.get(it)?.uppercase() } ?: text
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .offset(x = if (r == rows.size) shakeX.value.dp else 0.dp)
                ) {
                    for (i in 0 until 5) {
                        val mark = marks?.get(i)
                        val target = when (mark) {
                            LetterMark.CERTA -> sk.good
                            LetterMark.LUGAR -> sk.maybe
                            LetterMark.FORA -> sk.out
                            null -> sk.cell
                        }
                        val bg by animateColorAsState(target, tween(260, delayMillis = if (mark != null) i * 110 else 0), label = "pal")
                        val ch = shown.getOrNull(i)?.toString() ?: ""
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(sk.smallCorner))
                                .background(bg)
                                .border(
                                    if (ch.isNotEmpty() && mark == null) 2.dp else 1.dp,
                                    when {
                                        mark != null -> Color.Transparent
                                        ch.isNotEmpty() -> pal.muted
                                        else -> sk.gridThin
                                    },
                                    RoundedCornerShape(sk.smallCorner)
                                )
                        ) {
                            Text(ch, color = when (mark) { null -> pal.ink; LetterMark.FORA -> sk.onOut; else -> sk.onMark }, fontFamily = pal.primaryFont, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Text(
            message,
            color = pal.muted,
            fontFamily = pal.primaryFont,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 6.dp).height(18.dp)
        )
        val keyRows = listOf("QWERTYUIOP", "ASDFGHJKL", "<ZXCVBNM>")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            keyRows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    if (row.length == 9) Spacer(Modifier.weight(0.5f))
                    row.forEach { k ->
                        val wide = k == '<' || k == '>'
                        val mark = keyMarks[k]
                        val bg = when (mark) {
                            LetterMark.CERTA -> sk.good
                            LetterMark.LUGAR -> sk.maybe
                            LetterMark.FORA -> sk.keyOut
                            null -> sk.key
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(if (wide) 1.5f else 1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(sk.smallCorner))
                                .background(bg)
                                .then(if (pal.tema == dev.javaijafoi.linha.data.Tema.CABINE && mark == null) Modifier.border(1.dp, sk.gridThin, RoundedCornerShape(0.dp)) else Modifier)
                                .clickable {
                                    when (k) {
                                        '<' -> erase()
                                        '>' -> submit()
                                        else -> type(k)
                                    }
                                }
                        ) {
                            Text(
                                when (k) { '<' -> "⌫"; '>' -> "ok"; else -> k.toString() },
                                color = when (mark) { LetterMark.FORA -> sk.onKeyOut; null -> sk.onKey; else -> sk.onMark },
                                fontFamily = pal.primaryFont,
                                fontSize = if (wide) 15.sp else 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (row.length == 9) Spacer(Modifier.weight(0.5f))
                }
            }
        }
    }
}

// ---------- Jogo 3: Sudoku ----------


@Composable
internal fun SudokuGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val prefs = remember { fdsPrefs(context) }
    val scope = rememberCoroutineScope()
    var level by remember { mutableIntStateOf(prefs.getInt("sdk_nivel", 0)) }
    var puzzle by remember { mutableStateOf(IntArray(0)) }
    var solution by remember { mutableStateOf(IntArray(0)) }
    val cells = remember { mutableStateListOf<Int>() }
    var selected by remember { mutableIntStateOf(-1) }
    var busy by remember { mutableStateOf(false) }
    var errors by remember { mutableIntStateOf(prefs.getInt("sdk_erros", 0)) }
    var stats by remember { mutableStateOf(FdsScore.get(context, FdsGame.SUDOKU)) }
    val tm = rememberTextMeasurer()
    fun worth() = ((if (level == 0) 100 else 200) - errors * 10).coerceAtLeast(20)

    fun encode(a: List<Int>) = a.joinToString("")
    fun save() {
        prefs.edit()
            .putInt("sdk_nivel", level)
            .putString("sdk_p", encode(puzzle.toList()))
            .putString("sdk_s", encode(solution.toList()))
            .putString("sdk_c", encode(cells))
            .apply()
    }
    fun newGame() {
        if (busy) return
        busy = true
        scope.launch {
            val (p, s) = withContext(Dispatchers.Default) { SudokuRules.generate(if (level == 0) 40 else 32) }
            puzzle = p
            solution = s
            cells.clear()
            cells.addAll(p.toList())
            selected = -1
            busy = false
            errors = 0
            prefs.edit().putInt("sdk_erros", 0).apply()
            save()
        }
    }
    LaunchedEffect(Unit) {
        val p = prefs.getString("sdk_p", null)
        val s = prefs.getString("sdk_s", null)
        val c = prefs.getString("sdk_c", null)
        if (p?.length == 81 && s?.length == 81 && c?.length == 81) {
            puzzle = IntArray(81) { p[it] - '0' }
            solution = IntArray(81) { s[it] - '0' }
            cells.clear()
            cells.addAll(c.map { it - '0' })
        } else newGame()
    }
    val solved = cells.size == 81 && solution.size == 81 && SudokuRules.isSolved(cells.toIntArray(), solution)

    action.label = "Novo jogo"
    action.hint = when {
        busy -> "montando…"
        solved -> "resolvido! " + pl(stats.wins, "resolvido", "resolvidos") + " · ${pts(stats.total)} pts"
        // A legenda segue as cores do tema (no Grade "certo" é azul e "talvez" é cinza).
        else -> "vale ${worth()} pts · " + when (pal.tema) {
            dev.javaijafoi.linha.data.Tema.GRADE -> "cinza: talvez · azul: certo"
            dev.javaijafoi.linha.data.Tema.PAPEL -> "ocre: talvez · verde: certo"
            else -> "amarelo: talvez · verde: certo"
        }
    }
    action.onClick = { buzz(Buzz.CLICK); newGame() }

    // Só mostra o que dá para saber pela lógica: vermelho = repetido, verde = provado certo.
    val board = cells.toIntArray()
    val conflict = if (cells.size == 81) SudokuRules.conflicts(board) else BooleanArray(81)
    val proven = if (cells.size == 81 && puzzle.size == 81) SudokuRules.confirmed(puzzle, board) else BooleanArray(81)
    fun groupDone(idx: List<Int>, ok: BooleanArray) = idx.all { puzzle[it] != 0 || ok[it] }
    fun put(v: Int) {
        if (selected !in 0 until 81 || puzzle.size != 81 || puzzle[selected] != 0 || solved) return
        val i = selected
        cells[i] = v
        save()
        if (v == 0) { buzz(Buzz.TICK); return }
        val now = cells.toIntArray()
        if (SudokuRules.conflicts(now)[i]) {
            errors++
            prefs.edit().putInt("sdk_erros", errors).apply()
            buzz(Buzz.ERRO)
            return
        }
        val ok = SudokuRules.confirmed(puzzle, now)
        val r = i / 9
        val c = i % 9
        val row = (0 until 9).map { r * 9 + it }
        val col = (0 until 9).map { it * 9 + c }
        val box = (0 until 9).map { (r / 3 * 3 + it / 3) * 9 + (c / 3 * 3 + it % 3) }
        when {
            SudokuRules.isSolved(cells.toIntArray(), solution) -> {
                stats = FdsScore.finish(context, FdsGame.SUDOKU, worth(), win = true)
                buzz(Buzz.HEAVY); listOf(0, 2, 4, 6).forEach { sound.note(it, 0.35f) }
            }
            ok[i] && (groupDone(row, ok) || groupDone(col, ok) || groupDone(box, ok)) -> { buzz(Buzz.CLICK); sound.note(v % 7, 0.35f) }
            else -> buzz(Buzz.TICK)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Chips(listOf("Fácil", "Médio"), level, pal) {
            if (it != level) { level = it; buzz(Buzz.TICK); newGame() }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (cells.size == 81 && solution.size == 81) {
                Canvas(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { p ->
                                val side = min(size.width, size.height).toFloat()
                                val c = (p.x / (side / 9)).toInt()
                                val r = (p.y / (side / 9)).toInt()
                                if (r in 0..8 && c in 0..8) {
                                    selected = r * 9 + c
                                    buzz(Buzz.TICK)
                                }
                            }
                        }
                ) {
                    val side = min(size.width, size.height)
                    val cell = side / 9f
                    val selVal = if (selected >= 0) cells[selected] else 0
                    for (i in 0 until 81) {
                        val r = i / 9
                        val c = i % 9
                        val tl = Offset(c * cell, r * cell)
                        val sr = selected / 9
                        val sc = selected % 9
                        val related = selected >= 0 && (r == sr || c == sc || (r / 3 == sr / 3 && c / 3 == sc / 3))
                        val bg = when {
                            i == selected -> pal.accent.copy(alpha = 0.28f)
                            selVal != 0 && cells[i] == selVal -> pal.accent.copy(alpha = 0.13f)
                            related -> sk.related
                            else -> Color.Transparent
                        }
                        if (bg != Color.Transparent) drawRect(bg, tl, Size(cell, cell))
                        val v = cells[i]
                        if (v != 0) {
                            val given = puzzle[i] != 0
                            val color = when {
                                given -> pal.ink
                                conflict[i] -> sk.bad
                                proven[i] || solved -> sk.ok
                                else -> sk.unsure
                            }
                            centerText(
                                tm, v.toString(), tl + Offset(cell / 2, cell / 2),
                                TextStyle(color = color, fontSize = (cell * 0.5f / density).sp, fontFamily = pal.primaryFont, fontWeight = if (given) FontWeight.Medium else FontWeight.Normal)
                            )
                        }
                    }
                    for (k in 0..9) {
                        val thick = k % 3 == 0
                        val w = if (thick) 2.dp.toPx() else 1.dp.toPx()
                        val col = if (thick) sk.gridThick else sk.gridThin
                        drawLine(col, Offset(k * cell, 0f), Offset(k * cell, side), w)
                        drawLine(col, Offset(0f, k * cell), Offset(side, k * cell), w)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            for (v in 1..9) {
                val done = cells.size == 81 && (0 until 81).count { cells[it] == v && !conflict[it] } == 9
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(sk.smallCorner))
                        .background(if (done) Color.Transparent else sk.key)
                        .border(1.dp, sk.gridThin, RoundedCornerShape(sk.smallCorner))
                        .clickable(enabled = !done) { put(v) }
                ) {
                    Text(v.toString(), color = if (done) sk.onKeyOut else sk.onKey, fontFamily = pal.primaryFont, fontSize = 20.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { put(0) }
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) { Text("apagar", color = pal.muted, fontFamily = pal.primaryFont, fontSize = 13.sp) }
    }
}

// ---------- Jogo 4: Somar (números que se juntam) ----------

@Composable
internal fun MergeGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val prefs = remember { fdsPrefs(context) }
    var cells by remember {
        mutableStateOf(
            prefs.getString("somar_grade", null)?.split(',')?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.size == 16 }?.toIntArray() ?: MergeRules.newGame()
        )
    }
    var score by remember { mutableIntStateOf(prefs.getInt("somar_pontos", 0)) }
    var best by remember { mutableIntStateOf(FdsScore.get(context, FdsGame.SOMAR).best) }
    var counted by remember { mutableStateOf(prefs.getBoolean("somar_contado", false)) }
    var bump by remember { mutableIntStateOf(0) }
    val tm = rememberTextMeasurer()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(bump) {
        if (bump > 0) {
            pulse.snapTo(0.97f)
            pulse.animateTo(1f, tween(140))
        }
    }

    fun save() {
        prefs.edit()
            .putString("somar_grade", cells.joinToString(","))
            .putInt("somar_pontos", score)
            .putBoolean("somar_contado", counted)
            .apply()
    }
    val over = !MergeRules.canMove(cells)
    action.label = "Recomeçar"
    action.hint = if (over) "fim · ${pts(score)} pontos · recorde ${pts(best)}" else "${pts(score)} pontos · recorde ${pts(best)}"
    action.onClick = {
        buzz(Buzz.CLICK)
        if (!counted && score > 0) FdsScore.finish(context, FdsGame.SOMAR, score, win = false)
        cells = MergeRules.newGame()
        score = 0
        counted = false
        save()
    }

    fun swipe(d: Dir) {
        val before = cells.max()
        val m = MergeRules.move(cells, d)
        if (!m.moved) { buzz(Buzz.TICK); return }
        cells = MergeRules.spawn(m.cells)
        score += m.gained
        if (score > best) {
            best = score
            FdsScore.bumpBest(context, FdsGame.SOMAR, best)
        }
        bump++
        save()
        val top = cells.max()
        when {
            top > before && top >= 64 -> { buzz(Buzz.HEAVY); sound.note((ln(top.toDouble()) / ln(2.0)).toInt(), 0.45f) }
            m.merges > 0 -> { buzz(Buzz.CLICK); sound.note((ln(m.gained.toDouble() / m.merges) / ln(2.0)).toInt(), 0.25f) }
            else -> buzz(Buzz.TICK)
        }
        if (!MergeRules.canMove(cells)) {
            buzz(Buzz.ERRO)
            if (!counted) {
                FdsScore.finish(context, FdsGame.SOMAR, score, win = false)
                counted = true
                save()
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .aspectRatio(1f)
                .fillMaxSize()
                .scale(pulse.value)
                .pointerInput(Unit) {
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero },
                        onDragEnd = {
                            val t = total
                            val min = 40.dp.toPx()
                            if (abs(t.x) > abs(t.y) && abs(t.x) > min) swipe(if (t.x > 0) Dir.DIR else Dir.ESQ)
                            else if (abs(t.y) > min) swipe(if (t.y > 0) Dir.BAIXO else Dir.CIMA)
                        }
                    ) { ch, d -> ch.consume(); total += d }
                }
        ) {
            val side = min(size.width, size.height)
            val gap = side * 0.025f
            val cell = (side - gap * 5) / 4f
            drawRoundRect(sk.board, size = Size(side, side), cornerRadius = CornerRadius(sk.corner.toPx()))
            for (i in 0 until 16) {
                val r = i / 4
                val c = i % 4
                val tl = Offset(gap + c * (cell + gap), gap + r * (cell + gap))
                val v = cells[i]
                val step = if (v == 0) 0f else ((ln(v.toDouble()) / ln(2.0)).toFloat() / 11f).coerceIn(0f, 1f)
                val bg = if (v == 0) sk.tileEmpty else lerp(sk.tileLow, sk.tileHot, step)
                drawRoundRect(bg, tl, Size(cell, cell), CornerRadius((sk.corner * 0.7f).toPx()))
                if (v != 0 && (pal.tema == dev.javaijafoi.linha.data.Tema.CABINE || pal.tema == dev.javaijafoi.linha.data.Tema.PAPEL)) {
                    drawRoundRect(sk.gridThick, tl, Size(cell, cell), CornerRadius((sk.corner * 0.7f).toPx()), style = Stroke(1.dp.toPx()))
                }
                if (v != 0) {
                    val txt = v.toString()
                    val fs = cell * (if (txt.length <= 2) 0.42f else if (txt.length == 3) 0.34f else 0.27f)
                    centerText(
                        tm, txt, tl + Offset(cell / 2, cell / 2),
                        TextStyle(color = inkOn(bg, sk.onTileHot, sk.onTileLow), fontSize = (fs / density).sp, fontFamily = pal.primaryFont, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

// ---------- Jogo 5: Cores (ligar os pontos) ----------

@Composable
internal fun FlowGame(pal: Pal, sound: WeekendSound, buzz: (Buzz) -> Unit, action: GameAction) {
    val sk = remember(pal) { gameSkin(pal) }
    val context = LocalContext.current
    val prefs = remember { fdsPrefs(context) }
    var level by remember { mutableIntStateOf(prefs.getInt("cores_nivel", 0)) }
    fun make(l: Int): FlowPuzzle = FlowRules.generate(5 + l, 5 + l, Random(System.nanoTime()))
    var puzzle by remember { mutableStateOf(make(level)) }
    val paths = remember { mutableStateListOf<List<Int>>().apply { repeat(puzzle.ends.size) { add(emptyList()) } } }
    var celebrated by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(FdsScore.get(context, FdsGame.CORES)) }
    var lastGain by remember { mutableIntStateOf(0) }

    fun reset(newPuzzle: Boolean) {
        if (newPuzzle) puzzle = make(level)
        paths.clear()
        repeat(puzzle.ends.size) { paths.add(emptyList()) }
        celebrated = false
    }
    val n = puzzle.size
    val connected = paths.indices.count { FlowRules.connects(n, paths[it], puzzle.ends[it]) }
    val filled = paths.sumOf { it.size }
    val allDone = connected == puzzle.ends.size

    action.label = "Outro"
    action.hint = when {
        allDone && filled == n * n -> "perfeito! +$lastGain · ${pts(stats.total)} pts no total"
        allDone -> "ligado! +$lastGain · encha tudo para o perfeito"
        else -> "$connected de ${puzzle.ends.size} cores · ${pts(stats.total)} pts no total"
    }
    action.onClick = { buzz(Buzz.CLICK); reset(true) }

    LaunchedEffect(allDone) {
        if (allDone && !celebrated) {
            celebrated = true
            // Ligar tudo vale 10 por casa de lado; encher a grade inteira dá metade a mais.
            lastGain = n * 10 + if (filled == n * n) n * 5 else 0
            stats = FdsScore.finish(context, FdsGame.CORES, lastGain, win = true)
            buzz(Buzz.HEAVY)
            listOf(0, 2, 4).forEach { sound.note(it + 2, 0.35f); delay(90) }
        }
    }

    fun endColor(cell: Int): Int = puzzle.ends.indexOfFirst { it.first == cell || it.second == cell }
    fun pathColor(cell: Int): Int = paths.indexOfFirst { cell in it }

    var drawing by remember { mutableIntStateOf(-1) }

    fun start(cell: Int) {
        val e = endColor(cell)
        if (e >= 0) {
            paths[e] = listOf(cell)
            drawing = e
            buzz(Buzz.TICK)
            return
        }
        val p = pathColor(cell)
        if (p >= 0) {
            val path = paths[p]
            paths[p] = path.subList(0, path.indexOf(cell) + 1).toList()
            drawing = p
            buzz(Buzz.TICK)
        } else drawing = -1
    }
    fun extend(cell: Int) {
        val k = drawing
        if (k < 0) return
        val path = paths[k]
        if (path.isEmpty() || path.last() == cell) return
        val at = path.indexOf(cell)
        if (at >= 0) {
            // Voltando pelo próprio caminho.
            paths[k] = path.subList(0, at + 1).toList()
            buzz(Buzz.TICK)
            return
        }
        if (!FlowRules.adjacent(n, path.last(), cell)) return
        if (FlowRules.connects(n, path, puzzle.ends[k])) return
        val e = endColor(cell)
        if (e >= 0 && e != k) return
        val start = path.first()
        val target = if (puzzle.ends[k].first == start) puzzle.ends[k].second else puzzle.ends[k].first
        if (e == k && cell != target) return
        // Corta outra cor que estava no caminho.
        val other = pathColor(cell)
        if (other >= 0 && other != k) {
            val op = paths[other]
            paths[other] = op.subList(0, op.indexOf(cell)).toList()
        }
        paths[k] = path + cell
        if (cell == target) {
            buzz(Buzz.CLICK)
            sound.note(k, 0.35f)
        } else buzz(Buzz.TICK)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Chips(listOf("5×5", "6×6", "7×7"), level, pal) {
            if (it != level) {
                level = it
                prefs.edit().putInt("cores_nivel", it).apply()
                buzz(Buzz.TICK)
                reset(true)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .aspectRatio(1f)
                    .fillMaxSize()
                    .pointerInput(puzzle) {
                        awaitEachGesture {
                            val side = min(size.width, size.height).toFloat()
                            val cs = side / n
                            fun cellAt(p: Offset): Int {
                                val c = (p.x / cs).toInt()
                                val r = (p.y / cs).toInt()
                                return if (r in 0 until n && c in 0 until n && p.x >= 0 && p.y >= 0) r * n + c else -1
                            }
                            val down = awaitFirstDown()
                            val c0 = cellAt(down.position)
                            if (c0 >= 0) start(c0)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull() ?: break
                                if (!ch.pressed) break
                                ch.consume()
                                val c = cellAt(ch.position)
                                if (c >= 0) extend(c)
                            }
                            drawing = -1
                        }
                    }
            ) {
                val side = min(size.width, size.height)
                val cs = side / n
                fun center(i: Int) = Offset((i % n + 0.5f) * cs, (i / n + 0.5f) * cs)
                drawRoundRect(sk.board, size = Size(side, side), cornerRadius = CornerRadius(sk.corner.toPx()))
                paths.forEachIndexed { k, path ->
                    val col = sk.flow[k % sk.flow.size]
                    path.forEach { i -> drawRect(col.copy(alpha = 0.16f), Offset((i % n) * cs, (i / n) * cs), Size(cs, cs)) }
                }
                for (k in 1 until n) {
                    drawLine(sk.gridThin, Offset(k * cs, 0f), Offset(k * cs, side), 1.dp.toPx())
                    drawLine(sk.gridThin, Offset(0f, k * cs), Offset(side, k * cs), 1.dp.toPx())
                }
                paths.forEachIndexed { k, path ->
                    if (path.size < 2) return@forEachIndexed
                    val col = sk.flow[k % sk.flow.size]
                    val p = Path().apply {
                        val s = center(path[0]); moveTo(s.x, s.y)
                        path.drop(1).forEach { val c = center(it); lineTo(c.x, c.y) }
                    }
                    drawPath(p, col, style = Stroke(cs * 0.32f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                puzzle.ends.forEachIndexed { k, (a, b) ->
                    val col = sk.flow[k % sk.flow.size]
                    val ok = FlowRules.connects(n, paths[k], puzzle.ends[k])
                    listOf(a, b).forEach { i ->
                        drawCircle(col, cs * 0.34f, center(i))
                        if (ok) drawCircle(sk.flowDone, cs * 0.1f, center(i))
                    }
                }
            }
        }
    }
}
