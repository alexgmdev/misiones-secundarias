package com.groovycow.misionessecundarias.ui.safety

import org.junit.Assert.assertEquals
import org.junit.Test

class PanicResultPresentationTest {
    @Test
    fun `exito usa titulo e icono de alerta enviada`() {
        val result = panicResultPresentation(isError = false)
        assertEquals("ALERTA ENVIADA", result.title)
        assertEquals("✓", result.icon)
        assertEquals(PanicTone.Success, result.tone)
    }

    @Test
    fun `fallo usa titulo e icono de error`() {
        val result = panicResultPresentation(isError = true)
        assertEquals("NO SE PUDO ENVIAR", result.title)
        assertEquals("!", result.icon)
        assertEquals(PanicTone.Failure, result.tone)
    }

    @Test
    fun `el titulo de confirmacion va en mayusculas`() {
        assertEquals("¿ENVIAR ALERTA DE EMERGENCIA?", panicConfirmTitle())
    }
}
