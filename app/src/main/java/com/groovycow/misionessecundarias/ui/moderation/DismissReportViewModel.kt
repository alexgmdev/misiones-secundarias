package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.DismissModerationReportUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class DismissReportUiState(
    val isDismissing: Boolean = false,
    val isDismissed: Boolean = false,
    val message: String? = null,
    val hasError: Boolean = false,
)

class DismissReportViewModel(
    private val report: ModerationReport,
    private val dismissReportUseCase: DismissModerationReportUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DismissReportUiState(isDismissed = report.reportStatus == ReportStatus.DESESTIMADO))
    val uiState: StateFlow<DismissReportUiState> = _uiState.asStateFlow()

    fun dismiss() {
        if (_uiState.value.isDismissing || _uiState.value.isDismissed) return
        if (report.reportStatus !in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)) {
            _uiState.value = _uiState.value.copy(message = "El reporte ya fue cerrado.", hasError = true)
            return
        }

        _uiState.value = _uiState.value.copy(isDismissing = true, message = null, hasError = false)
        viewModelScope.launch {
            dismissReportUseCase(report).fold(
                onSuccess = {
                    _uiState.value =
                        DismissReportUiState(
                            isDismissed = true,
                            message = "Reporte desestimado. El caso se archivó sin aplicar sanciones.",
                        )
                },
                onFailure = { exception ->
                    _uiState.value = DismissReportUiState(message = resolveErrorMessage(exception), hasError = true)
                },
            )
        }
    }

    private fun resolveErrorMessage(error: Throwable): String {
        val denied = (error as? ModerationValidationException)?.error == ModerationError.AccessDenied
        return when {
            denied -> "No tienes permisos para desestimar este reporte."
            error is IllegalArgumentException -> error.message ?: "Revisa el estado del reporte."
            hasIOExceptionCause(error) -> "Sin conexión. Intenta de nuevo."
            else -> "No se pudo desestimar el reporte. Intenta nuevamente."
        }
    }

    private fun hasIOExceptionCause(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }
}
