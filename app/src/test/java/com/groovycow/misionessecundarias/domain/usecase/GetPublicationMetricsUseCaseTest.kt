package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class GetPublicationMetricsUseCaseTest {
    private val repository = mockk<AdminRepository>()
    private val useCase = GetPublicationMetricsUseCase(repository)

    @Test
    fun moderatorReceivesAllFourAggregates() =
        runTest {
            val metrics = PublicationMetrics(1_400L, 340L, 1_500L, 180L)
            coEvery { repository.getUserRole() } returns "moderator"
            coEvery { repository.getPublicationMetrics() } returns metrics

            assertEquals(metrics, useCase().getOrThrow())
            coVerify(exactly = 1) { repository.getPublicationMetrics() }
        }

    @Test
    fun deniesRolesWithoutModeratorPermissionsBeforeReadingTotals() =
        runTest {
            listOf("user", "admin", "", "Moderator", "moderator ").forEach { role ->
                coEvery { repository.getUserRole() } returns role

                val error = useCase().exceptionOrNull() as AdminValidationException

                assertEquals(role, AdminError.AccessDenied, error.error)
            }
            coVerify(exactly = 0) { repository.getPublicationMetrics() }
        }

    @Test
    fun preservesMissingSessionFailureWithoutReadingTotals() =
        runTest {
            val failure = AdminValidationException(AdminError.SessionRequired)
            coEvery { repository.getUserRole() } throws failure

            assertSame(failure, useCase().exceptionOrNull())
            coVerify(exactly = 0) { repository.getPublicationMetrics() }
        }

    @Test
    fun returnsRepositoryFailureInsteadOfZeroCounts() =
        runTest {
            val failure = IOException("offline")
            coEvery { repository.getUserRole() } returns "moderator"
            coEvery { repository.getPublicationMetrics() } throws failure

            assertSame(failure, useCase().exceptionOrNull())
        }

    @Test
    fun cancellationPropagatesInsteadOfBecomingAFailedResult() =
        runTest {
            val cancellation = CancellationException("screen left")
            coEvery { repository.getUserRole() } returns "moderator"
            coEvery { repository.getPublicationMetrics() } throws cancellation

            assertSame(cancellation, runCatching { useCase() }.exceptionOrNull())
        }
}
