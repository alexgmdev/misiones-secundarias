package com.groovycow.misionessecundarias.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeactivationErrorMapperTest {
    private val cause = RuntimeException("original")

    @Test
    fun activeMissionsMessageIsKept() {
        val result =
            AccountDeactivationErrorMapper.map(
                "P0001 No puedes desactivar tu cuenta mientras tengas misiones en progreso",
                cause,
            )

        assertTrue(result is IllegalStateException)
        assertEquals("No puedes desactivar tu cuenta mientras tengas misiones en progreso", result.message)
        assertSame(cause, result.cause)
    }

    @Test
    fun moderatorOnlyMessageIsKept() {
        val result = AccountDeactivationErrorMapper.map("Solo moderación puede desactivar cuentas", cause)

        assertEquals("Solo moderación puede desactivar cuentas", result.message)
    }

    @Test
    fun alreadyDeactivatedMessageIsKept() {
        assertEquals("La cuenta ya está desactivada.", AccountDeactivationErrorMapper.map("La cuenta ya está desactivada.", cause).message)
    }

    @Test
    fun unknownErrorsBecomeGenericWithoutTechnicalDetails() {
        val result = AccountDeactivationErrorMapper.map("https://x.supabase.co/rest/v1/rpc Bearer abc", cause)

        assertEquals("No fue posible desactivar la cuenta. Intenta de nuevo.", result.message)
    }

    @Test
    fun nullTextBecomesGeneric() {
        assertEquals("No fue posible desactivar la cuenta. Intenta de nuevo.", AccountDeactivationErrorMapper.map(null, cause).message)
    }
}
