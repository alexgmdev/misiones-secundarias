package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelCalculatorTest {
    // xp_total, nivel, XP en el nivel, XP para el siguiente (tabla compartida con SQL 03)
    private data class Case(val xp: Int, val level: Int, val into: Int, val next: Int)

    private val cases =
        listOf(
            Case(0, 1, 0, 200),
            Case(199, 1, 199, 200),
            Case(200, 2, 0, 300),
            Case(499, 2, 299, 300),
            Case(500, 3, 0, 400),
            Case(1250, 4, 350, 500),
            Case(1399, 4, 499, 500),
            Case(1400, 5, 0, 600),
            Case(5400, 10, 0, 1100),
            Case(11900, 15, 0, 1600),
            Case(20900, 20, 0, 2100),
        )

    @Test
    fun sharedCaseTable() {
        cases.forEach { case ->
            val progress = LevelCalculator.progressFor(case.xp)
            assertEquals("nivel xp=${case.xp}", case.level, progress.level)
            assertEquals("en nivel xp=${case.xp}", case.into, progress.xpIntoLevel)
            assertEquals("siguiente xp=${case.xp}", case.next, progress.xpForNextLevel)
        }
    }

    @Test
    fun negativeXpBehavesAsZero() {
        assertEquals(LevelCalculator.progressFor(0), LevelCalculator.progressFor(-50))
    }

    @Test
    fun xpToReachLevelMatchesFormula() {
        assertEquals(0, LevelCalculator.xpToReachLevel(1))
        assertEquals(200, LevelCalculator.xpToReachLevel(2))
        assertEquals(1400, LevelCalculator.xpToReachLevel(5))
        assertEquals(20900, LevelCalculator.xpToReachLevel(20))
    }

    @Test
    fun fractionIsXpIntoLevelOverNext() {
        assertEquals(0.7f, LevelCalculator.progressFor(1250).fraction, 0.0001f)
        assertEquals(0f, LevelCalculator.progressFor(0).fraction, 0.0001f)
    }
}
