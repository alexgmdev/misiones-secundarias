package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollectibleFrameTest {
    @Test
    fun fromCodeValid() {
        assertEquals(CollectibleFrame.BRONZE, CollectibleFrame.fromCode("bronce"))
        assertEquals(CollectibleFrame.DIAMOND, CollectibleFrame.fromCode("diamante"))
    }

    @Test
    fun fromCodeNullOrUnknownIsNull() {
        assertNull(CollectibleFrame.fromCode(null))
        assertNull(CollectibleFrame.fromCode("titanio"))
    }

    @Test
    fun requiredLevels() {
        assertEquals(
            listOf(3, 5, 10, 15, 20),
            listOf(
                CollectibleFrame.WOOD,
                CollectibleFrame.BRONZE,
                CollectibleFrame.SILVER,
                CollectibleFrame.GOLD,
                CollectibleFrame.DIAMOND,
            ).map { it.requiredLevel },
        )
    }
}
