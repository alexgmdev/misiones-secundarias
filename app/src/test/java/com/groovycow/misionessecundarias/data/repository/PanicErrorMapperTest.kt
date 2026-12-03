package com.groovycow.misionessecundarias.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PanicErrorMapperTest {
    private val cause = RuntimeException("boom")

    @Test
    fun mapsBusinessMessages() {
        listOf(
            "Solo los participantes de la misión pueden enviar alertas",
            "La misión no está en progreso",
            "Tu cuenta no está activa",
            "Solo moderación puede ver las alertas",
        ).forEach { text ->
            val mapped = PanicErrorMapper.map("P0001 $text", cause)

            assertTrue(mapped is IllegalStateException)
            assertEquals(text, mapped.message)
        }
    }

    @Test
    fun unknownErrorKeepsOriginalSoItCanBeRetried() {
        assertSame(cause, PanicErrorMapper.map("500 Internal Server Error", cause))
        assertSame(cause, PanicErrorMapper.map(null, cause))
    }
}
