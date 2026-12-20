package com.groovycow.misionessecundarias.domain.validation

import com.groovycow.misionessecundarias.domain.model.ReportReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportValidatorTest {
    private val validator = ReportValidator()

    @Test
    fun missingReasonIsRejected() {
        val error = validator.validate(null, "")

        assertEquals(ReportFieldError.ReasonRequired, error)
        assertEquals("Selecciona un motivo", error?.message)
    }

    @Test
    fun otherWithNineTrimmedCharactersIsTooShort() {
        val error = validator.validate(ReportReason.MISSION_OTHER, "  123456789  ")

        assertEquals(ReportFieldError.DetailsTooShort, error)
        assertEquals("Describe el motivo (mínimo 10 caracteres)", error?.message)
    }

    @Test
    fun otherWithTenTrimmedCharactersIsValid() {
        assertNull(validator.validate(ReportReason.USER_OTHER, "  1234567890  "))
    }

    @Test
    fun otherWithoutDetailsIsTooShort() {
        assertEquals(ReportFieldError.DetailsTooShort, validator.validate(ReportReason.MISSION_OTHER, ""))
    }

    @Test
    fun fiveHundredAndOneCharactersAreTooLongForAnyReason() {
        val details = "a".repeat(501)

        ReportReason.entries.forEach { reason ->
            val error = validator.validate(reason, details)
            assertEquals(ReportFieldError.DetailsTooLong, error)
            assertEquals("La descripción no puede superar 500 caracteres", error?.message)
        }
    }

    @Test
    fun fiveHundredCharactersAreValid() {
        assertNull(validator.validate(ReportReason.MISSION_OTHER, "a".repeat(500)))
    }

    @Test
    fun nonOtherReasonWithoutDetailsIsValid() {
        assertNull(validator.validate(ReportReason.HARASSMENT, ""))
        assertNull(validator.validate(ReportReason.FALSE_INFORMATION, "   "))
    }
}
