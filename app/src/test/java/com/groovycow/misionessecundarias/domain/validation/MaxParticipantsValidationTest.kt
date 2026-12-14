package com.groovycow.misionessecundarias.domain.validation

import com.groovycow.misionessecundarias.domain.model.CreateMissionDraft
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionField
import com.groovycow.misionessecundarias.domain.model.MissionModality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Pruebas de HU-036: definir el cupo máximo de participantes de una misión. */
class MaxParticipantsValidationTest {
    private lateinit var validator: MissionDraftValidator

    @Before
    fun setUp() {
        validator = MissionDraftValidator(Clock.fixed(NOW, BOGOTA))
    }

    @Test
    fun keepsTheEnteredMaximumOfFiveParticipants() {
        val result = validator.validate(draft(maxParticipants = 5))

        assertTrue(result.isValid)
        assertNull(result.fieldErrors[MissionField.MAX_PARTICIPANTS])
    }

    @Test
    fun acceptsTheMinimumOfTwoParticipants() {
        val result = validator.validate(draft(maxParticipants = 2))

        assertTrue(result.isValid)
        assertNull(result.fieldErrors[MissionField.MAX_PARTICIPANTS])
    }

    @Test
    fun rejectsOneParticipant() {
        val result = validator.validate(draft(maxParticipants = 1))

        assertEquals(MissionError.MinimumParticipants, result.fieldErrors[MissionField.MAX_PARTICIPANTS])
    }

    @Test
    fun rejectsZeroParticipants() {
        val result = validator.validate(draft(maxParticipants = 0))

        assertEquals(MissionError.MinimumParticipants, result.fieldErrors[MissionField.MAX_PARTICIPANTS])
    }

    private fun draft(maxParticipants: Int): CreateMissionDraft = validDraft.copy(maxParticipants = maxParticipants)

    private companion object {
        val BOGOTA: ZoneId = ZoneId.of("America/Bogota")
        val NOW: Instant = Instant.parse("2026-11-05T17:00:00Z")
        val validDraft =
            CreateMissionDraft(
                title = "Siembra en Parque Dog",
                description = "Jornada de siembra comunitaria",
                requirements = "Guantes",
                category = null,
                modality = MissionModality.CAMPO,
                date = LocalDate.of(2026, 11, 15),
                time = LocalTime.of(10, 0),
                meetingPoint = "Parque Dog Cali",
                latitude = 3.45,
                longitude = -76.53,
                maxParticipants = 5,
            )
    }
}
