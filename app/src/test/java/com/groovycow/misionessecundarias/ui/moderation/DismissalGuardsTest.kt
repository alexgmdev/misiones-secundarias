package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.DismissModerationReportUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class DismissalGuardsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dismiss = mockk<DismissModerationReportUseCase>()
    private val report = ModerationReport("r", "a", "Usuario", "b", "Motivo")

    @Test
    fun closedReportsDoNotSendDecisions() {
        val resolved = DismissReportViewModel(report.copy(status = "Resuelto"), dismiss)
        val dismissed = DismissReportViewModel(report.copy(status = "Desestimado"), dismiss)
        resolved.dismiss()
        dismissed.dismiss()
        assertTrue(resolved.uiState.value.hasError)
        assertTrue(dismissed.uiState.value.isDismissed)
        coVerify(exactly = 0) { dismiss(any()) }
    }

    @Test
    fun duplicateDecisionIsIgnored() {
        val gate = CompletableDeferred<Result<ReportStatus>>()
        coEvery { dismiss(report) } coAnswers { gate.await() }
        val vm = DismissReportViewModel(report, dismiss)
        vm.dismiss()
        vm.dismiss()
        assertTrue(vm.uiState.value.isDismissing)
        gate.complete(Result.success(ReportStatus.DESESTIMADO))
        assertTrue(vm.uiState.value.isDismissed)
        coVerify(exactly = 1) { dismiss(report) }
    }

    @Test
    fun failuresShowRecoverableMessages() {
        val vm = DismissReportViewModel(report, dismiss)
        val errors =
            listOf(
                IllegalArgumentException() to "Revisa",
                IllegalArgumentException("Estado inválido") to "Estado inválido",
                IllegalStateException(IOException()) to "Sin conexión",
                IllegalStateException() to "No se pudo",
            )
        errors.forEach { (failure, text) ->
            coEvery { dismiss(report) } returns Result.failure(failure)
            vm.dismiss()
            assertTrue(vm.uiState.value.hasError)
            assertFalse(vm.uiState.value.isDismissing)
            assertTrue(vm.uiState.value.message.orEmpty().contains(text))
        }
    }
}
