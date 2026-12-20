package com.groovycow.misionessecundarias.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Los errores técnicos nunca llegan a la pantalla: pueden incluir URL, cabeceras y el token de sesión. */
class UserMessageTest {
    private val fallback = "No fue posible completar la acción."

    @Test
    fun keepsBusinessRuleMessages() {
        val error = IllegalStateException("Ya tienes una postulación registrada para esta misión.")

        assertEquals("Ya tienes una postulación registrada para esta misión.", error.userMessage(fallback))
    }

    @Test
    fun hidesServerErrorDetails() {
        val error =
            Exception(
                "infinite recursion detected in policy for relation \"missions\"\n" +
                    "URL: https://proyecto.supabase.co/rest/v1/applications\n" +
                    "Headers: [Authorization=[Bearer token-secreto]]",
            )

        assertEquals(fallback, error.userMessage(fallback))
    }

    @Test
    fun hidesTechnicalTextEvenInsideStateErrors() {
        val error = IllegalStateException("Fallo en URL: https://proyecto.supabase.co Headers: [Bearer x]")

        assertEquals(fallback, error.userMessage(fallback))
    }

    @Test
    fun usesFallbackWhenThereIsNoMessage() {
        assertEquals(fallback, IllegalStateException().userMessage(fallback))
        assertEquals(fallback, IllegalStateException("  ").userMessage(fallback))
    }
}
