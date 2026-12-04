package com.groovycow.misionessecundarias.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AbandonMissionErrorMapperTest {
    private val cause = RuntimeException("detalle técnico https://x.supabase.co Bearer abc")

    @Test
    fun businessMessagesBecomeIllegalStateWithTheSameText() {
        listOf(
            "Solo puedes abandonar una misión en progreso",
            "Esta postulación no te pertenece",
            "Tu cuenta no está activa",
        ).forEach { text ->
            val mapped = AbandonMissionErrorMapper.map("{\"message\":\"$text\"}", cause)

            assertTrue(mapped is IllegalStateException)
            assertEquals(text, mapped.message)
        }
    }

    @Test
    fun unknownErrorBecomesGenericWithoutTechnicalDetails() {
        val mapped = AbandonMissionErrorMapper.map("relation does not exist", cause)

        assertTrue(mapped is IllegalStateException)
        assertEquals("No fue posible abandonar la misión. Intenta de nuevo.", mapped.message)
        assertSame(cause, mapped.cause)
    }

    @Test
    fun nullTextBecomesGeneric() {
        assertEquals("No fue posible abandonar la misión. Intenta de nuevo.", AbandonMissionErrorMapper.map(null, cause).message)
    }
}
