package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class GetMyReportsUseCaseTest {
    private val repository = mockk<ModerationRepository>()
    private val useCase = GetMyReportsUseCase(repository)

    private fun report(
        id: String,
        createdAt: String,
    ) = MyReport(id, "Misión", "Paseo", "Estafa o fraude", PublicReportStatus.RECEIVED, createdAt)

    @Test
    fun ordenaPorFechaDescendente() =
        runTest {
            coEvery { repository.getMyReports() } returns
                listOf(
                    report("a", "2026-12-01T10:00:00+00:00"),
                    report("c", "2026-12-03T10:00:00.123456+00:00"),
                    report("b", "2026-12-02T10:00:00Z"),
                )

            assertEquals(listOf("c", "b", "a"), useCase().getOrThrow().map { it.id })
        }

    @Test
    fun listaVaciaEsExito() =
        runTest {
            coEvery { repository.getMyReports() } returns emptyList()

            assertTrue(useCase().getOrThrow().isEmpty())
        }

    @Test
    fun errorDelRepositorioSeConvierteEnFailure() =
        runTest {
            coEvery { repository.getMyReports() } throws IOException("sin red")

            assertTrue(useCase().exceptionOrNull() is IOException)
        }

    @Test(expected = CancellationException::class)
    fun cancellationSePropaga() =
        runTest {
            coEvery { repository.getMyReports() } throws CancellationException("cancelado")

            useCase()
            Unit
        }
}
