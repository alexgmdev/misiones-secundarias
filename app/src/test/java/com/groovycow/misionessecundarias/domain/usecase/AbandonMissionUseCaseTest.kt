package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

/** Pruebas de HU-074: el solucionador abandona una misión en curso. */
class AbandonMissionUseCaseTest {
    private val repository = mockk<ApplicationRepository>()
    private val useCase = AbandonMissionUseCase(repository)

    @Test
    fun successDelegatesToRepositoryOnce() =
        runTest {
            coEvery { repository.abandonMission("app-1") } returns Unit

            val result = useCase("app-1")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { repository.abandonMission("app-1") }
        }

    @Test
    fun businessRuleFailuresArePassedThroughInResult() =
        runTest {
            listOf("Solo puedes abandonar una misión en progreso", "Esta postulación no te pertenece").forEach { text ->
                coEvery { repository.abandonMission("app-1") } throws IllegalStateException(text)

                val result = useCase("app-1")

                assertTrue(result.exceptionOrNull() is IllegalStateException)
                assertEquals(text, result.exceptionOrNull()?.message)
            }
        }

    @Test(expected = CancellationException::class)
    fun cancellationIsRethrown() =
        runTest {
            coEvery { repository.abandonMission("app-1") } throws CancellationException("cancelado")

            useCase("app-1")
        }
}
