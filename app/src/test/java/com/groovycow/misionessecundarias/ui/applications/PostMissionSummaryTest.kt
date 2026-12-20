package com.groovycow.misionessecundarias.ui.applications

import org.junit.Assert.assertEquals
import org.junit.Test

class PostMissionSummaryTest {
    @Test
    fun formatsDifferentDurations() {
        assertEquals("2 horas y 15 minutos", formatMissionDuration(8_100L))
        assertEquals("37 minutos", formatMissionDuration(2_220L))
        assertEquals("1 minuto y 1 segundo", formatMissionDuration(61L))
        assertEquals("0 segundos", formatMissionDuration(0L))
    }

    @Test
    fun keepsTheFullDurationAcrossDays() {
        assertEquals("30 minutos", formatMissionDuration(1_800L))
        assertEquals("26 horas y 15 minutos", formatMissionDuration(94_500L))
    }

    @Test
    fun showsMissingDurationWithoutAnEstimate() {
        assertEquals("Duración no disponible", formatMissionDuration(null))
    }
}
