package com.groovycow.misionessecundarias.ui.components

import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.ui.reports.statusColor
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationRulesTest {
    @Test
    fun datesDiscardInvalidValuesAndRespectDatePortion() {
        assertEquals("", formatShortDate(null))
        assertEquals("", formatShortDate("unknown"))
        assertTrue(formatShortDate("2026-02-03T23:00:00Z").endsWith("2026"))
        assertEquals("", formatAppealDate(null))
        assertEquals("", formatAppealDate("invalid"))
        assertTrue(formatAppealDate("2026-01-15T15:00:00Z").contains("enero"))
    }

    @Test
    fun reportSeverityAndPublicStatusHaveDistinctSignals() {
        assertEquals(PixelColors.Redstone, priorityColor(ReportPriority.ALTA))
        assertEquals(PixelColors.Gold, priorityColor(ReportPriority.MEDIA))
        assertEquals(PixelColors.Grass, priorityColor(ReportPriority.BAJA))
        assertEquals(PixelColors.Diamond, statusColor(PublicReportStatus.RECEIVED))
        assertEquals(PixelColors.Gold, statusColor(PublicReportStatus.IN_REVIEW))
        assertEquals(PixelColors.Grass, statusColor(PublicReportStatus.RESOLVED))
    }

    @Test
    fun framesReserveRoomAndUseDistinctPalettes() {
        val size = 64.dp
        assertEquals(size, framedContentSize(null, size))
        val frames = CollectibleFrame.entries
        assertEquals(frames.size, frames.map { it.palette() }.distinct().size)
        frames.forEach {
            val content = framedContentSize(it, size)
            assertTrue(content > 0.dp && content < size)
        }
    }
}
