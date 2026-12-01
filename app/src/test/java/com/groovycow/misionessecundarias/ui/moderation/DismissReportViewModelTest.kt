package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.DismissModerationReportUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** Pruebas unitarias para el ViewModel de desestimar reporte. */
class DismissReportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dismissReportUseCase = mockk<DismissModerationReportUseCase>()
    private val report =
        ModerationReport(
            id = "r1",
            reporterId = "u1",
            targetType = "Misión",
            targetId = "m1",
            reason = "Spam",
            status = "Pendiente",
        )

    @Before
    fun setUp() {
        clearMocks(dismissReportUseCase)
    }

    @Test
    fun dismissSuccessExposesDismissedState() {
        coEvery { dismissReportUseCase(report) } returns Result.success(ReportStatus.DESESTIMADO)
        val viewModel = DismissReportViewModel(report, dismissReportUseCase)

        viewModel.dismiss()

        assertTrue(viewModel.uiState.value.isDismissed)
        assertFalse(viewModel.uiState.value.isDismissing)
        assertFalse(viewModel.uiState.value.hasError)
    }

    @Test
    fun accessDeniedFailureExposesErrorMessage() {
        coEvery { dismissReportUseCase(report) } returns
            Result.failure(ModerationValidationException(ModerationError.AccessDenied))
        val viewModel = DismissReportViewModel(report, dismissReportUseCase)

        viewModel.dismiss()

        assertTrue(viewModel.uiState.value.hasError)
        assertEquals("No tienes permisos para desestimar este reporte.", viewModel.uiState.value.message)
    }

    @Test
    fun networkFailureExposesNoConnectionMessage() {
        coEvery { dismissReportUseCase(report) } returns Result.failure(IllegalStateException("x", IOException()))
        val viewModel = DismissReportViewModel(report, dismissReportUseCase)

        viewModel.dismiss()

        assertTrue(viewModel.uiState.value.hasError)
        assertEquals("Sin conexión. Intenta de nuevo.", viewModel.uiState.value.message)
    }
}
