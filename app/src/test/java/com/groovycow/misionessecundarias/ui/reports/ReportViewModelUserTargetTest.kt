package com.groovycow.misionessecundarias.ui.reports

import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.usecase.SubmitReportUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReportViewModelUserTargetTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val submitReport = mockk<SubmitReportUseCase>()
    private val target = ReportTarget.User("user-2")

    private fun viewModel() = ReportViewModel(target, submitReport)

    @Test
    fun initialStateListsUserReasons() {
        val reasons = viewModel().uiState.value.reasons

        assertEquals(
            listOf("Conducta irrespetuosa", "Acoso", "Suplantación", "Comportamiento peligroso", "Otro"),
            reasons.map { it.label },
        )
    }

    @Test
    fun submitSendsUserTargetWithProfileId() =
        runTest {
            val slot = mutableListOf<NewReport>()
            coEvery { submitReport(capture(slot)) } returns Result.success(Unit)
            val vm = viewModel()
            vm.selectReason(ReportReason.HARASSMENT)

            vm.submit()

            coVerify(exactly = 1) { submitReport(any()) }
            assertEquals("Usuario", slot.single().target.dbType)
            assertEquals("user-2", slot.single().target.id)
            assertEquals(ReportReason.HARASSMENT, slot.single().reason)
        }

    @Test
    fun successEmitsSentMessage() =
        runTest {
            coEvery { submitReport(any()) } returns Result.success(Unit)
            val vm = viewModel()
            val event = async(start = CoroutineStart.UNDISPATCHED) { vm.events.first() }
            vm.selectReason(ReportReason.DISRESPECTFUL)

            vm.submit()

            assertEquals(ReportEvent.Sent("Reporte enviado. Moderación lo revisará pronto."), event.await())
        }
}
