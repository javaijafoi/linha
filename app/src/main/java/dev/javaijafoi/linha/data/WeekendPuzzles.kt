package dev.javaijafoi.linha.data

import java.text.Normalizer
import kotlin.random.Random

/**
 * Regras dos jogos do modo fim de semana, sem nada de tela (testadas em WeekendPuzzlesTest).
 * Palavra (5 letras), Sudoku, Somar (números que se juntam) e Cores (ligar os pontos).
 */

// ---------------- Palavra ----------------

enum class LetterMark { CERTA, LUGAR, FORA }

object WordRules {
    /** Tira acentos e cedilha e põe em maiúsculas: "Limão" -> "LIMAO". */
    fun norm(w: String): String =
        Normalizer.normalize(w, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").uppercase()

    /** Marca cada letra do palpite como no jogo de sempre (letras repetidas contam certo). */
    fun score(guess: String, answer: String): List<LetterMark> {
        val g = norm(guess)
        val a = norm(answer)
        val marks = MutableList(g.length) { LetterMark.FORA }
        val left = IntArray(26)
        for (i in g.indices) {
            if (i < a.length && g[i] == a[i]) marks[i] = LetterMark.CERTA
            else if (i < a.length && a[i] in 'A'..'Z') left[a[i] - 'A']++
        }
        for (i in g.indices) {
            if (marks[i] == LetterMark.CERTA) continue
            val c = g[i]
            if (c in 'A'..'Z' && left[c - 'A'] > 0) {
                marks[i] = LetterMark.LUGAR
                left[c - 'A']--
            }
        }
        return marks
    }
}

// ---------------- Sudoku ----------------

object SudokuRules {
    /** Resolve contando soluções até [limit] (0 = vazio). Devolve quantas achou. */
    fun countSolutions(grid: IntArray, limit: Int = 2): Int {
        val g = grid.copyOf()
        var count = 0
        fun ok(i: Int, v: Int): Boolean {
            val r = i / 9
            val c = i % 9
            for (k in 0 until 9) {
                if (g[r * 9 + k] == v || g[k * 9 + c] == v) return false
            }
            val br = r / 3 * 3
            val bc = c / 3 * 3
            for (rr in br until br + 3) for (cc in bc until bc + 3) if (g[rr * 9 + cc] == v) return false
            return true
        }
        fun solve(): Boolean {
            // Escolhe a casa com menos opções (rápido o bastante para 9x9).
            var best = -1
            var bestOpts = 10
            for (i in 0 until 81) if (g[i] == 0) {
                var n = 0
                for (v in 1..9) if (ok(i, v)) n++
                if (n < bestOpts) { best = i; bestOpts = n }
                if (n == 0) return false
            }
            if (best < 0) { count++; return count >= limit }
            for (v in 1..9) if (ok(best, v)) {
                g[best] = v
                if (solve()) return true
                g[best] = 0
            }
            return false
        }
        solve()
        return count
    }

    /** Uma grade completa e válida, embaralhada a partir de um padrão. */
    fun solved(rnd: Random): IntArray {
        val digits = (1..9).shuffled(rnd)
        fun order(): List<Int> = (0..2).shuffled(rnd).flatMap { b -> (0..2).shuffled(rnd).map { b * 3 + it } }
        val rows = order()
        val cols = order()
        val out = IntArray(81)
        for (r in 0 until 9) for (c in 0 until 9) {
            val rr = rows[r]
            val cc = cols[c]
            out[r * 9 + c] = digits[(rr * 3 + rr / 3 + cc) % 9]
        }
        return out
    }

    /** Puzzle com solução única e [givens] números dados. Devolve (puzzle, solução). */
    fun generate(givens: Int, rnd: Random = Random.Default): Pair<IntArray, IntArray> {
        val sol = solved(rnd)
        val puzzle = sol.copyOf()
        var filled = 81
        for (i in (0 until 81).shuffled(rnd)) {
            if (filled <= givens) break
            val keep = puzzle[i]
            puzzle[i] = 0
            if (countSolutions(puzzle, 2) != 1) puzzle[i] = keep else filled--
        }
        return puzzle to sol
    }

    fun isSolved(cells: IntArray, solution: IntArray) = cells.indices.all { cells[it] == solution[it] }

    private fun peers(i: Int): List<Int> {
        val r = i / 9
        val c = i % 9
        val out = LinkedHashSet<Int>()
        for (k in 0 until 9) { out += r * 9 + k; out += k * 9 + c }
        for (k in 0 until 9) out += (r / 3 * 3 + k / 3) * 9 + (c / 3 * 3 + k % 3)
        out -= i
        return out.toList()
    }

    /** Casas cujo número repete outro igual na mesma linha, coluna ou quadrado (erro "óbvio"). */
    fun conflicts(cells: IntArray): BooleanArray = BooleanArray(81) { i ->
        cells[i] != 0 && peers(i).any { cells[it] == cells[i] }
    }

    /**
     * Números do jogador que já estão provados certos só por lógica, sem olhar a solução:
     * partindo dos números dados (e dos já provados), o número é o único possível naquela casa,
     * ou aquela é a única casa da linha/coluna/quadrado onde ele cabe. Nunca marca errado como certo.
     */
    fun confirmed(puzzle: IntArray, cells: IntArray): BooleanArray {
        val known = puzzle.copyOf()
        val ok = BooleanArray(81)
        fun fits(i: Int, v: Int) = known[i] == 0 && peers(i).none { known[it] == v }
        var changed = true
        while (changed) {
            changed = false
            for (i in 0 until 81) {
                val v = cells[i]
                if (puzzle[i] != 0 || v == 0 || ok[i] || !fits(i, v)) continue
                val onlyHere = (1..9).count { fits(i, it) } == 1
                val r = i / 9
                val c = i % 9
                val row = (0 until 9).map { r * 9 + it }
                val col = (0 until 9).map { it * 9 + c }
                val box = (0 until 9).map { (r / 3 * 3 + it / 3) * 9 + (c / 3 * 3 + it % 3) }
                val onlyPlace = listOf(row, col, box).any { g -> g.none { j -> j != i && fits(j, v) } }
                if (onlyHere || onlyPlace) {
                    known[i] = v
                    ok[i] = true
                    changed = true
                }
            }
        }
        return ok
    }
}

// ---------------- Somar (números que se juntam) ----------------

enum class Dir { CIMA, BAIXO, ESQ, DIR }

/** Resultado de um movimento: grade nova, pontos ganhos e se algo mexeu. */
data class MergeMove(val cells: IntArray, val gained: Int, val moved: Boolean, val merges: Int)

object MergeRules {
    const val N = 4

    private fun line(cells: IntArray, dir: Dir, k: Int): IntArray = IntArray(N) { j ->
        when (dir) {
            Dir.ESQ -> k * N + j
            Dir.DIR -> k * N + (N - 1 - j)
            Dir.CIMA -> j * N + k
            Dir.BAIXO -> (N - 1 - j) * N + k
        }
    }

    fun move(cells: IntArray, dir: Dir): MergeMove {
        val out = IntArray(N * N)
        var gained = 0
        var merges = 0
        for (k in 0 until N) {
            val idx = line(cells, dir, k)
            val vals = idx.map { cells[it] }.filter { it != 0 }
            val packed = ArrayList<Int>()
            var i = 0
            while (i < vals.size) {
                if (i + 1 < vals.size && vals[i] == vals[i + 1]) {
                    val v = vals[i] * 2
                    packed += v
                    gained += v
                    merges++
                    i += 2
                } else {
                    packed += vals[i]
                    i++
                }
            }
            packed.forEachIndexed { j, v -> out[idx[j]] = v }
        }
        return MergeMove(out, gained, !out.contentEquals(cells), merges)
    }

    fun spawn(cells: IntArray, rnd: Random = Random.Default): IntArray {
        val empty = cells.indices.filter { cells[it] == 0 }
        if (empty.isEmpty()) return cells
        val out = cells.copyOf()
        out[empty.random(rnd)] = if (rnd.nextInt(10) == 0) 4 else 2
        return out
    }

    fun canMove(cells: IntArray) = Dir.entries.any { move(cells, it).moved }

    fun newGame(rnd: Random = Random.Default) = spawn(spawn(IntArray(N * N), rnd), rnd)
}

// ---------------- Cores (ligar os pontos) ----------------

/** Um tabuleiro de Cores: [ends] tem os dois pontos de cada cor (índices de casa). */
data class FlowPuzzle(val size: Int, val ends: List<Pair<Int, Int>>, val solution: List<List<Int>>)

object FlowRules {
    /**
     * Gera um tabuleiro que sempre tem solução enchendo a grade inteira: um caminho que passa por
     * todas as casas, embaralhado com "backbite", cortado em [colors] pedaços de 3+ casas.
     */
    fun generate(size: Int, colors: Int, rnd: Random = Random.Default): FlowPuzzle {
        val n = size * size
        // Serpentina inicial.
        val path = ArrayList<Int>(n)
        for (r in 0 until size) {
            val row = (0 until size).map { r * size + it }
            path += if (r % 2 == 0) row else row.reversed()
        }
        fun neighbors(i: Int): List<Int> {
            val r = i / size
            val c = i % size
            return buildList {
                if (r > 0) add(i - size)
                if (r < size - 1) add(i + size)
                if (c > 0) add(i - 1)
                if (c < size - 1) add(i + 1)
            }
        }
        val pos = IntArray(n)
        fun reindex() { path.forEachIndexed { k, v -> pos[v] = k } }
        reindex()
        repeat(n * 40) {
            if (rnd.nextBoolean()) {
                // Ponta do começo.
                val head = path[0]
                val nb = neighbors(head).random(rnd)
                val k = pos[nb]
                if (k > 1) {
                    path.subList(0, k).reverse()
                    reindex()
                }
            } else {
                val tail = path[n - 1]
                val nb = neighbors(tail).random(rnd)
                val k = pos[nb]
                if (k < n - 2) {
                    path.subList(k + 1, n).reverse()
                    reindex()
                }
            }
        }
        // Corta em pedaços de tamanho >= 3.
        val k = colors.coerceIn(2, n / 3)
        val lengths = IntArray(k) { 3 }
        repeat(n - 3 * k) { lengths[rnd.nextInt(k)]++ }
        val segs = ArrayList<List<Int>>()
        var at = 0
        for (len in lengths) {
            segs += path.subList(at, at + len).toList()
            at += len
        }
        return FlowPuzzle(size, segs.map { it.first() to it.last() }, segs)
    }

    /** Vizinhas na grade (sem diagonal). */
    fun adjacent(size: Int, a: Int, b: Int): Boolean {
        val ra = a / size
        val ca = a % size
        val rb = b / size
        val cb = b % size
        return (ra == rb && kotlin.math.abs(ca - cb) == 1) || (ca == cb && kotlin.math.abs(ra - rb) == 1)
    }

    /** Um caminho liga a cor se vai de uma ponta à outra passando por casas vizinhas. */
    fun connects(size: Int, path: List<Int>, ends: Pair<Int, Int>): Boolean {
        if (path.size < 2) return false
        val okEnds = (path.first() == ends.first && path.last() == ends.second) ||
            (path.first() == ends.second && path.last() == ends.first)
        return okEnds && path.zipWithNext().all { (a, b) -> adjacent(size, a, b) }
    }
}
