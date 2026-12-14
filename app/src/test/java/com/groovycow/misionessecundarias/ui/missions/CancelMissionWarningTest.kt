package com.groovycow.misionessecundarias.ui.missions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de la confirmación de cancelación de HU-038. */
class CancelMissionWarningTest {
    @Test
    fun allowsCancellationOnlyForPublishedOrAssignedMissions() {
        assertTrue("Publicada" in CANCELLABLE_MISSION_STATUSES)
        assertTrue("Asignada" in CANCELLABLE_MISSION_STATUSES)
        assertFalse("Borrador" in CANCELLABLE_MISSION_STATUSES)
        assertFalse("En progreso" in CANCELLABLE_MISSION_STATUSES)
        assertFalse("Completada" in CANCELLABLE_MISSION_STATUSES)
        assertFalse("Cancelada" in CANCELLABLE_MISSION_STATUSES)
    }

    @Test
    fun withoutAcceptedParticipantsWarnsThatSearchWillHideIt() {
        val message = cancelMissionWarning(acceptedCount = 0)

        assertTrue(message.contains("cancelar esta misión"))
        assertTrue(message.contains("búsqueda"))
    }

    @Test
    fun withAcceptedParticipantsReportsHowManyWillSeeTheCancellation() {
        val message = cancelMissionWarning(acceptedCount = 3)

        assertTrue(message.contains("3 participantes aceptados"))
        assertTrue(message.contains("Cancelada"))
    }

    @Test
    fun singularParticipantUsesSingularLabel() {
        val message = cancelMissionWarning(acceptedCount = 1)

        assertTrue(message.contains("1 participante aceptado"))
        assertEquals(false, message.contains("1 participantes aceptados"))
    }
}
