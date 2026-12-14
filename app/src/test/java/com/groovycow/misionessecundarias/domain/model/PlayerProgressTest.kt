package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerProgressTest {
    private fun atLevel(level: Int) = PlayerProgress(LevelCalculator.xpToReachLevel(level), null, null)

    @Test
    fun isUnlockedByLevel() {
        assertFalse(atLevel(2).isUnlocked(CollectibleFrame.WOOD))
        assertTrue(atLevel(3).isUnlocked(CollectibleFrame.WOOD))
        assertTrue(atLevel(5).isUnlocked(CollectibleFrame.BRONZE))
        assertFalse(atLevel(5).isUnlocked(CollectibleFrame.SILVER))
        assertTrue(atLevel(20).isUnlocked(CollectibleFrame.DIAMOND))
    }

    @Test
    fun emptyIsLevelOneWithoutFrame() {
        assertEquals(1, PlayerProgress.EMPTY.level.level)
        assertEquals(0, PlayerProgress.EMPTY.xpTotal)
        assertNull(PlayerProgress.EMPTY.equippedFrame)
        assertNull(PlayerProgress.EMPTY.unseenXpBefore)
        CollectibleFrame.entries.forEach { assertFalse(PlayerProgress.EMPTY.isUnlocked(it)) }
    }
}
