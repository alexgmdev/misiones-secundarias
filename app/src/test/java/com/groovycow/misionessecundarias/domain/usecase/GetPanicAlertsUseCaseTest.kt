package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.domain.repository.EmergencyRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GetPanicAlertsUseCaseTest {
    private val repository = mockk<EmergencyRepository>()
    private val useCase = GetPanicAlertsUseCase(repository)

    private fun alert(
        id: String,
        createdAt: String,
    ) = PanicAlert(id, "m", "Mudanza", "u", "Rayo", 3.45, -76.53, 10f, createdAt)

    @Test
    fun ordersMostRecentFirst() =
        runTest {
            coEvery { repository.getOpenPanicAlerts() } returns
                listOf(
                    alert("old", "2026-12-02T10:00:00Z"),
                    alert("new", "2026-12-02T12:00:00Z"),
                    alert("mid", "2026-12-02T11:00:00Z"),
                )

            assertEquals(listOf("new", "mid", "old"), useCase().getOrThrow().map { it.id })
        }

    @Test
    fun noAlertsReturnsEmptyList() =
        runTest {
            coEvery { repository.getOpenPanicAlerts() } returns emptyList()

            assertTrue(useCase().getOrThrow().isEmpty())
        }

    @Test
    fun repositoryErrorBecomesFailure() =
        runTest {
            val error = IllegalStateException("Solo moderación puede ver las alertas")
            coEvery { repository.getOpenPanicAlerts() } throws error

            assertEquals(error, useCase().exceptionOrNull())
        }

    @Test
    fun cancellationIsRethrown() =
        runTest {
            coEvery { repository.getOpenPanicAlerts() } throws CancellationException("x")

            try {
                useCase()
                fail("Debía relanzar CancellationException")
            } catch (expected: CancellationException) {
                assertEquals("x", expected.message)
            }
        }
}
