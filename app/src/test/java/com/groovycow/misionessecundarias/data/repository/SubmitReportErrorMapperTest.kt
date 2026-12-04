package com.groovycow.misionessecundarias.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmitReportErrorMapperTest {
    private val cause = RuntimeException("detalle técnico https://x.supabase.co Bearer abc")

    @Test
    fun businessMessagesBecomeIllegalStateWithTheSameText() {
        listOf(
            "Ya tienes un reporte abierto sobre esto",
            "No puedes reportarte a ti mismo",
            "No puedes reportar tu propia misión",
            "Lo que intentas reportar ya no está disponible",
            "Selecciona un motivo",
            "Describe el motivo (mínimo 10 caracteres)",
            "La descripción no puede superar 500 caracteres",
        ).forEach { text ->
            val mapped = SubmitReportErrorMapper.map("{\"message\":\"$text\"}", cause)

            assertTrue(mapped is IllegalStateException)
            assertEquals(text, mapped.message)
        }
    }

    @Test
    fun uniqueViolationBecomesDuplicateMessage() {
        val byCode = SubmitReportErrorMapper.map("23505", cause)
        val byText = SubmitReportErrorMapper.map("duplicate key value violates unique constraint \"moderation_reports_open_unique\"", cause)

        assertEquals("Ya tienes un reporte abierto sobre esto", byCode.message)
        assertEquals("Ya tienes un reporte abierto sobre esto", byText.message)
    }

    @Test
    fun unknownErrorBecomesGenericWithoutTechnicalDetails() {
        val mapped = SubmitReportErrorMapper.map("relation does not exist", cause)

        assertTrue(mapped is IllegalStateException)
        assertEquals("No fue posible enviar el reporte. Intenta de nuevo.", mapped.message)
        assertSame(cause, mapped.cause)
    }

    @Test
    fun nullTextBecomesGeneric() {
        assertEquals("No fue posible enviar el reporte. Intenta de nuevo.", SubmitReportErrorMapper.map(null, cause).message)
    }
}
