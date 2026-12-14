package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportedUserAudit
import com.groovycow.misionessecundarias.domain.usecase.GetReportedMissionContextUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetReportedUserAuditUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Recargar un expediente tras una acción no puede borrar el contenido: si vuelve a "cargando",
 * las acciones se recomponen y piden otra recarga sin fin.
 */
class ReportedDetailReloadTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val report = mockk<ModerationReport>(relaxed = true)

    @Test
    fun reloadingTheUserRecordKeepsTheContent() {
        val getAudit = mockk<GetReportedUserAuditUseCase>()
        coEvery { getAudit(report) } returns Result.success(mockk<ReportedUserAudit>())
        val viewModel = ReportedUserDetailViewModel(report, getAudit)
        coEvery { getAudit(report) } coAnswers { awaitCancellation() }

        viewModel.load()

        assertTrue(viewModel.uiState.value is ReportedUserDetailUiState.Success)
    }

    @Test
    fun reloadingTheMissionRecordKeepsTheContent() {
        val getContext = mockk<GetReportedMissionContextUseCase>()
        coEvery { getContext(report) } returns Result.success(null)
        val viewModel = ReportedMissionDetailViewModel(report, getContext)
        viewModel.load()
        coEvery { getContext(report) } coAnswers { awaitCancellation() }

        viewModel.load()

        assertTrue(viewModel.uiState.value is ReportedMissionDetailUiState.Success)
    }
}
