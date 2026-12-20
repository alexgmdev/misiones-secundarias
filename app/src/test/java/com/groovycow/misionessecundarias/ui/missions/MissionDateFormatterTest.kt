package com.groovycow.misionessecundarias.ui.missions

import org.junit.Assert.assertEquals
import org.junit.Test

class MissionDateFormatterTest {
    @Test
    fun returnsConsensusLabelWhenDateIsNull() {
        assertEquals(CONSENSUS_DATE_LABEL, formatMissionDateTime(null))
    }

    @Test
    fun returnsConsensusLabelForConsensusDate() {
        assertEquals("Fecha por consensuar en foro", CONSENSUS_DATE_LABEL)
    }
}
