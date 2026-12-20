package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.model.AppliedMission
import com.groovycow.misionessecundarias.domain.model.MyApplication
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationPresentationTest {
    private val mission = AppliedMission("m", "Título", null, "Publicada")
    private val application = MyApplication("a", "m", "Postulado", "2026", mission)

    @Test
    fun withdrawalRequiresActiveStatusAndMissionBeforeStart() {
        listOf("Aceptado", "Postulado", "Rechazado").forEach { status ->
            listOf("Publicada", "Asignada", "En progreso", "Completada", "Cancelada").forEach { phase ->
                val item = application.copy(status = status, mission = mission.copy(status = phase))
                val expected = status != "Rechazado" && phase in listOf("Publicada", "Asignada")
                assertEquals("$status / $phase", expected, isApplicationCancellable(item))
            }
        }
    }

    @Test
    fun withdrawalDistinguishesMissingInvalidPastAndFutureDates() {
        val dates =
            listOf(
                null to true,
                "invalid" to false,
                "2000-01-01T00:00:00Z" to false,
                "2999-01-01T00:00:00Z" to true,
            )
        dates.forEach { (date, expected) ->
            assertEquals(expected, isApplicationCancellable(application.copy(mission = mission.copy(dateTime = date))))
        }
    }

    @Test
    fun scheduleLabelsAndDurationsHandleIncompleteData() {
        assertEquals("Fecha por consensuar en foro", formatMissionDate(null))
        assertEquals("sin fecha", formatMissionDate("sin fecha"))
        assertEquals("1 de enero a las 10:30", formatMissionDate("2026-01-01T10:30:00-05:00"))
        assertEquals("Duración no disponible", formatMissionDuration(null))
        assertEquals("Duración no disponible", formatMissionDuration(-1))
        assertEquals("0 segundos", formatMissionDuration(0))
        assertEquals("1 segundo", formatMissionDuration(1))
        assertEquals("1 hora, 1 minuto y 1 segundo", formatMissionDuration(3661))
        assertEquals("2 horas y 15 minutos", formatMissionDuration(8100))
        assertEquals("26 horas, 2 minutos y 2 segundos", formatMissionDuration(93722))
    }
}
