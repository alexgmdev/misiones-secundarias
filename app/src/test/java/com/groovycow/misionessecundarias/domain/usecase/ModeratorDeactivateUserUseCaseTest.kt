package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class ModeratorDeactivateUserUseCaseTest {
    private val repository = mockk<ModerationRepository>()
    private val useCase = ModeratorDeactivateUserUseCase(repository)

    @Test
    fun blankReasonFailsWithoutCallingTheBackend() =
        runTest {
            val result = useCase("r1", "   ")

            assertEquals("El motivo es obligatorio", result.exceptionOrNull()?.message)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            coVerify(exactly = 0) { repository.deactivateReportedUser(any(), any()) }
        }

    @Test
    fun tooLongReasonFailsWithoutCallingTheBackend() =
        runTest {
            val result = useCase("r1", "a".repeat(501))

            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            coVerify(exactly = 0) { repository.deactivateReportedUser(any(), any()) }
        }

    @Test
    fun successSendsTheTrimmedReason() =
        runTest {
            coEvery { repository.deactivateReportedUser("r1", "Acoso reiterado") } returns true

            val result = useCase("r1", "  Acoso reiterado ")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { repository.deactivateReportedUser("r1", "Acoso reiterado") }
        }

    @Test
    fun serverFailureIsPropagated() =
        runTest {
            coEvery { repository.deactivateReportedUser(any(), any()) } throws
                IllegalStateException("Solo moderación puede desactivar cuentas")

            assertEquals("Solo moderación puede desactivar cuentas", useCase("r1", "motivo").exceptionOrNull()?.message)
        }

    @Test
    fun networkFailureIsPropagated() =
        runTest {
            coEvery { repository.deactivateReportedUser(any(), any()) } throws IOException("sin red")

            assertTrue(useCase("r1", "motivo").exceptionOrNull() is IOException)
        }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellation() =
        runTest {
            coEvery { repository.deactivateReportedUser(any(), any()) } throws CancellationException("cancelado")

            useCase("r1", "motivo")
        }
}
