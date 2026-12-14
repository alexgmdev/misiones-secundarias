package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.MissionStatusCount
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas unitarias para GetAdminMetricsUseCase con filtros de período y categoría. */
class GetAdminMetricsUseCaseTest {
    private val adminRepository = mockk<AdminRepository>()
    private val useCase = GetAdminMetricsUseCase(adminRepository)

    @Test
    fun returnsMetricsWhenUserIsModerator() =
        runTest {
            val expected =
                AdminMetrics(
                    totalUsers = 120,
                    publishedMissions = 45,
                    activeMissions = 12,
                    completedMissions = 30,
                    pendingReports = 4,
                    suspendedMissions = 2,
                    statusDistribution = listOf(MissionStatusCount("Publicada", 45)),
                )
            coEvery { adminRepository.getUserRole() } returns "moderator"
            coEvery { adminRepository.getOperationalMetrics(AdminTimePeriod.MONTH, "Ecológica") } returns expected

            val result = useCase(AdminTimePeriod.MONTH, "Ecológica")

            assertEquals(expected, result.getOrNull())
            coVerify(exactly = 1) { adminRepository.getOperationalMetrics(AdminTimePeriod.MONTH, "Ecológica") }
        }

    @Test
    fun deniesAccessToNonModeratorUsers() =
        runTest {
            coEvery { adminRepository.getUserRole() } returns "user"

            val result = useCase()

            assertTrue(result.isFailure)
            assertEquals(
                AdminError.AccessDenied,
                (result.exceptionOrNull() as? AdminValidationException)?.error,
            )
            coVerify(exactly = 0) { adminRepository.getOperationalMetrics(any(), any()) }
        }
}
