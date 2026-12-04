package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PublicReportStatusTest {
    @Test
    fun pendienteSeMuestraComoRecibido() {
        assertEquals("Recibido", PublicReportStatus.fromDb("Pendiente").label)
    }

    @Test
    fun enRevisionSeMuestraComoEnRevisionPorModeracion() {
        assertEquals("En revisión por moderación", PublicReportStatus.fromDb("En revisión").label)
    }

    @Test
    fun resueltoYDesestimadoSeMuestranComoResuelto() {
        assertEquals("Resuelto", PublicReportStatus.fromDb("Resuelto").label)
        assertEquals("Resuelto", PublicReportStatus.fromDb("Desestimado").label)
    }

    @Test
    fun valorDesconocidoONuloSeMuestraComoRecibido() {
        assertEquals("Recibido", PublicReportStatus.fromDb("Otro").label)
        assertEquals("Recibido", PublicReportStatus.fromDb(null).label)
    }

    @Test
    fun aceptaLasEtiquetasPublicasQueDevuelveElRpc() {
        assertEquals(PublicReportStatus.RECEIVED, PublicReportStatus.fromDb("Recibido"))
        assertEquals(PublicReportStatus.IN_REVIEW, PublicReportStatus.fromDb("En revisión por moderación"))
        assertEquals(PublicReportStatus.RESOLVED, PublicReportStatus.fromDb("Resuelto"))
    }
}
