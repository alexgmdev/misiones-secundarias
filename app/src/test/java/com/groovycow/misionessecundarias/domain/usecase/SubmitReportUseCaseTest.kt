package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportTarget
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

class SubmitReportUseCaseTest {
    private val repository = mockk<ModerationRepository>()
    private val useCase = SubmitReportUseCase(repository)
    private val target = ReportTarget.Mission("mission-1")

    @Test
    fun invalidReportDoesNotCallRepository() =
        runTest {
            val result = useCase(NewReport(target, ReportReason.MISSION_OTHER, "feo"))

            assertTrue(result.isFailure)
            assertEquals("Describe el motivo (mínimo 10 caracteres)", result.exceptionOrNull()?.message)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            coVerify(exactly = 0) { repository.submitReport(any()) }
        }

    @Test
    fun successDelegatesWithTrimmedDetails() =
        runTest {
            coEvery { repository.submitReport(any()) } returns Unit

            val result = useCase(NewReport(target, ReportReason.FALSE_INFORMATION, "  Precio engañoso  "))

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) {
                repository.submitReport(NewReport(target, ReportReason.FALSE_INFORMATION, "Precio engañoso"))
            }
        }

    @Test
    fun businessErrorsPropagateAsFailure() =
        runTest {
            listOf(
                "Ya tienes un reporte abierto sobre esto",
                "No puedes reportarte a ti mismo",
                "No puedes reportar tu propia misión",
                "Lo que intentas reportar ya no está disponible",
            ).forEach { message ->
                coEvery { repository.submitReport(any()) } throws IllegalStateException(message)

                val result = useCase(NewReport(target, ReportReason.SCAM, ""))

                assertEquals(message, result.exceptionOrNull()?.message)
            }
        }

    @Test
    fun networkErrorPropagatesAsFailure() =
        runTest {
            coEvery { repository.submitReport(any()) } throws IOException("red")

            val result = useCase(NewReport(target, ReportReason.SCAM, ""))

            assertTrue(result.exceptionOrNull() is IOException)
        }

    @Test(expected = CancellationException::class)
    fun cancellationIsRethrown() =
        runTest {
            coEvery { repository.submitReport(any()) } throws CancellationException("cancelado")

            useCase(NewReport(target, ReportReason.SCAM, ""))
        }
}
