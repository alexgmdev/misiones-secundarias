package com.groovycow.misionessecundarias.ui.reports

import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportProgressTest {
    @Test
    fun `recibido es el paso 1`() = assertEquals(1, reportStep(PublicReportStatus.RECEIVED))

    @Test
    fun `en revision es el paso 2`() = assertEquals(2, reportStep(PublicReportStatus.IN_REVIEW))

    @Test
    fun `resuelto es el paso 3`() = assertEquals(3, reportStep(PublicReportStatus.RESOLVED))

    @Test
    fun `todo estado publico mapea a un paso entre 1 y el total`() {
        PublicReportStatus.entries.forEach {
            assert(reportStep(it) in 1..REPORT_STEPS)
        }
    }

    @Test
    fun `la etiqueta del chip va en mayusculas`() {
        assertEquals("EN REVISIÓN POR MODERACIÓN", reportChipLabel(PublicReportStatus.IN_REVIEW))
        assertEquals("RECIBIDO", reportChipLabel(PublicReportStatus.RECEIVED))
    }
}
