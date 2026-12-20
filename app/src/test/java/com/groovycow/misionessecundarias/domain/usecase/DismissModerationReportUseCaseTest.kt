package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas unitarias para la desestimación de reportes infundados. */
class DismissModerationReportUseCaseTest {
    private val moderationRepository = mockk<ModerationRepository>()
    private val useCase = DismissModerationReportUseCase(moderationRepository)

    private val report =
        ModerationReport(
            id = "r1",
            reporterId = "u1",
            targetType = "Misión",
            targetId = "m1",
            reason = "Supuesto spam",
            status = "Pendiente",
        )

    @Test
    fun dismissesActiveReportSuccessfully() =
        runTest {
            coEvery { moderationRepository.getUserRole() } returns "moderator"
            coEvery { moderationRepository.dismissReport("r1") } returns ReportStatus.DESESTIMADO

            val result = useCase(report)

            assertEquals(ReportStatus.DESESTIMADO, result.getOrNull())
            coVerify(exactly = 1) { moderationRepository.dismissReport("r1") }
        }

    @Test
    fun deniesAccessToNonModeratorUsers() =
        runTest {
            coEvery { moderationRepository.getUserRole() } returns "user"

            val result = useCase(report)

            assertEquals(ModerationError.AccessDenied, (result.exceptionOrNull() as? ModerationValidationException)?.error)
            coVerify(exactly = 0) { moderationRepository.dismissReport(any()) }
        }

    @Test
    fun rejectsDismissingInactiveReports() =
        runTest {
            coEvery { moderationRepository.getUserRole() } returns "moderator"
            val resolvedReport = report.copy(status = "Resuelto")

            val result = useCase(resolvedReport)

            assertTrue(result.isFailure)
            coVerify(exactly = 0) { moderationRepository.dismissReport(any()) }
        }
}
