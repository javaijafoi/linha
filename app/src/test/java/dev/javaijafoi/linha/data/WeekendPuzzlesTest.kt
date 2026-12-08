package dev.javaijafoi.linha.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WeekendPuzzlesTest {
    @Test
    fun palavraMarcaLetrasRepetidasCerto() {
        val m = WordRules.score("ARARA", "CARTA")
        // CARTA: o A do fim acerta; sobra um A e um R para marcar "lugar"; o resto fica fora.
        assertEquals(listOf(LetterMark.LUGAR, LetterMark.LUGAR, LetterMark.FORA, LetterMark.FORA, LetterMark.CERTA), m)
        assertEquals(List(5) { LetterMark.CERTA }, WordRules.score("limao", "limão"))
        assertEquals("ACUCA", WordRules.norm("açúca"))
    }

    @Test
    fun sudokuTemSolucaoUnicaEBate() {
        val (p, s) = SudokuRules.generate(36, Random(7))
        assertEquals(1, SudokuRules.countSolutions(p, 2))
        assertTrue(p.count { it != 0 } >= 36)
        for (i in 0 until 81) if (p[i] != 0) assertEquals(s[i], p[i])
        // Solução válida: cada linha tem 1..9.
        for (r in 0 until 9) assertEquals((1..9).toSet(), (0 until 9).map { s[r * 9 + it] }.toSet())
    }

    @Test
    fun somarJuntaUmaVezPorMovimento() {
        val cells = intArrayOf(
            2, 2, 2, 2,
            4, 0, 4, 8,
            0, 0, 0, 0,
            2, 0, 0, 2
        )
        val m = MergeRules.move(cells, Dir.ESQ)
        assertArrayEquals(intArrayOf(4, 4, 0, 0, 8, 8, 0, 0, 0, 0, 0, 0, 4, 0, 0, 0), m.cells)
        assertEquals(4 + 4 + 8 + 4, m.gained)
        assertTrue(m.moved)
        assertFalse(MergeRules.move(intArrayOf(2, 4, 8, 16, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), Dir.ESQ).moved)
    }

    @Test
    fun coresCobreTudoComCaminhosValidos() {
        repeat(20) { seed ->
            val p = FlowRules.generate(6, 6, Random(seed))
            assertEquals(36, p.solution.sumOf { it.size })
            assertEquals(36, p.solution.flatten().toSet().size)
            p.solution.forEachIndexed { i, path ->
                assertTrue(path.size >= 3)
                assertTrue(FlowRules.connects(6, path, p.ends[i]))
            }
        }
    }
}
