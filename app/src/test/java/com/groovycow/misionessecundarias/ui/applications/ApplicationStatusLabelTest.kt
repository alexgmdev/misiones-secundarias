package com.groovycow.misionessecundarias.ui.applications

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationStatusLabelTest {
    @Test
    fun knownStatusesHaveTheirLabel() {
        assertEquals("¡Aceptado!", applicationStatusLabel("Aceptado"))
        assertEquals("No seleccionado", applicationStatusLabel("Rechazado"))
        assertEquals("Misión suspendida", applicationStatusLabel("Cancelada por moderación"))
        assertEquals("Esperando respuesta", applicationStatusLabel("Postulado"))
    }

    @Test
    fun abandonedStatusReadsAsVoluntaryExit() {
        assertEquals("Abandonaste esta misión", applicationStatusLabel("Abandonado"))
    }

    @Test
    fun unknownStatusFallsBackWithoutBreaking() {
        assertEquals("Esperando respuesta", applicationStatusLabel("EstadoNuevo"))
    }
}
