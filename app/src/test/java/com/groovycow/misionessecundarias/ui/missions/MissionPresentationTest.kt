package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.RatingError
import com.groovycow.misionessecundarias.domain.model.toMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionPresentationTest {
    @Test
    fun missionTimeUsesBogotaAndDistinguishesMissingFromMalformed() {
        assertEquals("Fecha por consensuar en foro", formatMissionDateTime(null))
        assertEquals("invalid", formatMissionDateTime("invalid"))
        assertTrue(formatMissionDateTime("2026-01-02T04:00:00Z").endsWith("1 de enero a las 23:00"))
    }

    @Test
    fun applicantErrorsDoNotExposeRequestMetadata() {
        val fallback = "No fue posible guardar la decisión. Inténtalo nuevamente."
        listOf("Headers: private", "Authorization=Bearer example", "URL: internal", " ").forEach {
            assertEquals(fallback, IllegalStateException(it).toApplicantsErrorMessage(true))
        }
        val denied = IllegalStateException("permission denied for table applications")
        assertTrue(denied.toApplicantsErrorMessage(true).contains("permisos"))
        assertTrue(IllegalStateException().toApplicantsErrorMessage(false).contains("consultar"))
        assertEquals("Cupo lleno", IllegalStateException("Cupo lleno").toApplicantsErrorMessage(false))
    }

    @Test
    fun ratingErrorsExplainTheAppropriateAction() {
        assertTrue(RatingError.OutOfRange.toMessage().contains("1 y 5"))
        assertTrue(RatingError.MissionNotCompleted.toMessage().contains("completada"))
        assertTrue(RatingError.NotAcceptedParticipant.toMessage().contains("aceptados"))
        assertTrue(RatingError.AlreadyRated.toMessage().contains("Ya calificaste"))
        assertTrue(RatingError.SessionRequired.toMessage().contains("iniciar sesión"))
        assertTrue(RatingError.NoConnection.toMessage().contains("Sin conexión"))
        assertTrue(RatingError.ServerError.toMessage().contains("Intenta de nuevo"))
        assertTrue(RatingError.MissionNotFound.toMessage().contains("No encontramos"))
    }
}
