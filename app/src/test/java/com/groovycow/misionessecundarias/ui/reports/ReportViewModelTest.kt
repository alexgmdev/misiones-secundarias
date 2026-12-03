package com.groovycow.misionessecundarias.ui.reports

import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.usecase.SubmitReportUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ReportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val submitReport = mockk<SubmitReportUseCase>()
    private val target = ReportTarget.Mission("mission-1")

    private fun viewModel() = ReportViewModel(target, submitReport)

    @Test
    fun initialStateListsMissionReasonsWithoutSelection() {
        val state = viewModel().uiState.value

        assertEquals(ReportReason.forTarget(target), state.reasons)
        assertNull(state.selectedReason)
        assertEquals("", state.details)
        assertFalse(state.isSubmitting)
    }

    @Test
    fun selectReasonStoresItAndClearsReasonError() {
        val vm = viewModel()
        vm.submit()
        assertEquals("Selecciona un motivo", vm.uiState.value.reasonError)

        vm.selectReason(ReportReason.SCAM)

        assertEquals(ReportReason.SCAM, vm.uiState.value.selectedReason)
        assertNull(vm.uiState.value.reasonError)
    }

    @Test
    fun submitWithoutReasonShowsFieldErrorWithoutCallingUseCase() {
        val vm = viewModel()

        vm.submit()

        assertEquals("Selecciona un motivo", vm.uiState.value.reasonError)
        coVerify(exactly = 0) { submitReport(any()) }
    }

    @Test
    fun submitOtherWithShortDetailsShowsDetailsError() {
        val vm = viewModel()
        vm.selectReason(ReportReason.MISSION_OTHER)
        vm.updateDetails("feo")

        vm.submit()

        assertEquals("Describe el motivo (mínimo 10 caracteres)", vm.uiState.value.detailsError)
        coVerify(exactly = 0) { submitReport(any()) }
    }

    @Test
    fun submitWithTooLongDetailsShowsDetailsError() {
        val vm = viewModel()
        vm.selectReason(ReportReason.SCAM)
        vm.updateDetails("a".repeat(501))

        vm.submit()

        assertEquals("La descripción no puede superar 500 caracteres", vm.uiState.value.detailsError)
        coVerify(exactly = 0) { submitReport(any()) }
    }

    @Test
    fun successEmitsSentWithMessage() =
        runTest {
            coEvery { submitReport(any()) } returns Result.success(Unit)
            val vm = viewModel()
            val event = async(start = CoroutineStart.UNDISPATCHED) { vm.events.first() }
            vm.selectReason(ReportReason.FALSE_INFORMATION)

            vm.submit()

            assertEquals(ReportEvent.Sent("Reporte enviado. Moderación lo revisará pronto."), event.await())
            assertFalse(vm.uiState.value.isSubmitting)
            coVerify(exactly = 1) { submitReport(NewReport(target, ReportReason.FALSE_INFORMATION, "")) }
        }

    @Test
    fun secondSubmitWhileInFlightIsIgnored() =
        runTest {
            val gate = CompletableDeferred<Result<Unit>>()
            coEvery { submitReport(any()) } coAnswers { gate.await() }
            val vm = viewModel()
            vm.selectReason(ReportReason.SCAM)

            vm.submit()
            assertTrue(vm.uiState.value.isSubmitting)
            vm.submit()
            gate.complete(Result.success(Unit))

            coVerify(exactly = 1) { submitReport(any()) }
        }

    @Test
    fun businessErrorKeepsInputAndShowsMessage() {
        coEvery { submitReport(any()) } returns Result.failure(IllegalStateException("Ya tienes un reporte abierto sobre esto"))
        val vm = viewModel()
        vm.selectReason(ReportReason.MISSION_OTHER)
        vm.updateDetails("Detalle suficiente")

        vm.submit()

        val state = vm.uiState.value
        assertEquals("Ya tienes un reporte abierto sobre esto", state.error)
        assertEquals(ReportReason.MISSION_OTHER, state.selectedReason)
        assertEquals("Detalle suficiente", state.details)
        assertFalse(state.isSubmitting)
    }

    @Test
    fun networkErrorShowsNoConnectionAndKeepsInput() {
        coEvery { submitReport(any()) } returns Result.failure(IOException("red"))
        val vm = viewModel()
        vm.selectReason(ReportReason.SCAM)
        vm.updateDetails("texto")

        vm.submit()

        assertEquals("Sin conexión. Intenta de nuevo", vm.uiState.value.error)
        assertEquals(ReportReason.SCAM, vm.uiState.value.selectedReason)
        assertEquals("texto", vm.uiState.value.details)
    }

    @Test
    fun unexpectedErrorShowsFallback() {
        coEvery { submitReport(any()) } returns Result.failure(RuntimeException("boom https://x"))
        val vm = viewModel()
        vm.selectReason(ReportReason.SCAM)

        vm.submit()

        assertEquals("No fue posible enviar el reporte. Intenta de nuevo.", vm.uiState.value.error)
    }

    @Test
    fun dismissErrorClearsIt() {
        coEvery { submitReport(any()) } returns Result.failure(RuntimeException("x"))
        val vm = viewModel()
        vm.selectReason(ReportReason.SCAM)
        vm.submit()

        vm.dismissError()

        assertNull(vm.uiState.value.error)
    }
}
