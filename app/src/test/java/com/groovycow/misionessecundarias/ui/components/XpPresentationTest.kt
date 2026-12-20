package com.groovycow.misionessecundarias.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XpPresentationTest {
    @Test
    fun displayForXpBuildsLevelLabels() {
        val display = XpDisplay.from(1250)

        assertEquals(4, display.level)
        assertEquals("Nivel 4 - 350 / 500 XP", display.fullLabel)
        assertEquals("NIVEL 4", display.levelTitle)
        assertEquals("350 / 500 XP", display.xpLabel)
        assertEquals("Te faltan 150 XP para el nivel 5", display.remainingLabel)
    }

    @Test
    fun displayForZeroXpIsLevelOne() {
        val display = XpDisplay.from(0)

        assertEquals("Nivel 1 - 0 / 200 XP", display.fullLabel)
        assertEquals(0, display.filledBlocks)
    }

    @Test
    fun filledBlocksIsFloorOfTenths() {
        assertEquals(7, XpDisplay.from(780).filledBlocks)
        assertEquals(7, XpDisplay.from(1250).filledBlocks)
        assertEquals(9, XpDisplay.from(199).filledBlocks)
    }

    @Test
    fun menuExampleIsLevelTwo() {
        val display = XpDisplay.from(340)

        assertEquals("NIVEL 2", display.levelTitle)
        assertEquals("140 / 300 XP", display.xpLabel)
    }

    @Test
    fun animationStartsOnlyWhenUnseenXpIsLowerThanTotal() {
        assertEquals(100, XpAnimationPlan.startXp(xpTotal = 230, unseenXpBefore = 100))
        assertNull(XpAnimationPlan.startXp(xpTotal = 230, unseenXpBefore = null))
        assertNull(XpAnimationPlan.startXp(xpTotal = 230, unseenXpBefore = 230))
        assertNull(XpAnimationPlan.startXp(xpTotal = 230, unseenXpBefore = 400))
        assertEquals(0, XpAnimationPlan.startXp(xpTotal = 230, unseenXpBefore = -5))
    }

    @Test
    fun frameInterpolatesLinearlyAndClamps() {
        assertEquals(100, XpAnimationPlan.xpAt(100, 230, 0f))
        assertEquals(165, XpAnimationPlan.xpAt(100, 230, 0.5f))
        assertEquals(230, XpAnimationPlan.xpAt(100, 230, 1f))
        assertEquals(230, XpAnimationPlan.xpAt(100, 230, 3f))
        assertEquals(100, XpAnimationPlan.xpAt(100, 230, -1f))
    }

    @Test
    fun thresholdCrossingRefillsBarAndRaisesLevel() {
        val start = XpDisplay.from(XpAnimationPlan.xpAt(150, 250, 0f))
        val end = XpDisplay.from(XpAnimationPlan.xpAt(150, 250, 1f))

        assertEquals(1, start.level)
        assertEquals(2, end.level)
        assertEquals("Nivel 2 - 50 / 300 XP", end.fullLabel)
        assertTrue(XpAnimationPlan.levelsGained(150, 250) == 1)
        assertFalse(XpAnimationPlan.levelsGained(100, 190) > 0)
    }
}
