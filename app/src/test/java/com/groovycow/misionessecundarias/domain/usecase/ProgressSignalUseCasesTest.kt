package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de HU-058 y HU-059: señales de progreso del solucionador. */
class ProgressSignalUseCasesTest {
    private val repository = mockk<ProgressSignalRepository>()

    @Test
    fun kindsMapToDatabaseValuesAndBack() {
        assertEquals("positivo", ProgressSignalKind.POSITIVE.databaseValue)
        assertEquals("negativo", ProgressSignalKind.NEGATIVE.databaseValue)
        ProgressSignalKind.entries.forEach { assertEquals(it, ProgressSignalKind.fromDatabaseValue(it.databaseValue)) }
        assertNull(ProgressSignalKind.fromDatabaseValue("otro"))
    }

    @Test
    fun sendingASignalUsesTheRepository() =
        runTest {
            coEvery { repository.send("m1", ProgressSignalKind.POSITIVE) } returns Unit

            assertTrue(SendProgressSignalUseCase(repository)("m1", ProgressSignalKind.POSITIVE).isSuccess)
            coVerify(exactly = 1) { repository.send("m1", ProgressSignalKind.POSITIVE) }
        }

    @Test
    fun repositoryFailuresAreReturnedAsResult() =
        runTest {
            coEvery { repository.getSignals("m1") } throws IllegalStateException("sin red")

            assertTrue(GetProgressSignalsUseCase(repository)("m1").isFailure)
        }
}
