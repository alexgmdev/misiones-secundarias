package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.MarkReportInReviewUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class ReportStatusActionUiState(
    val status: ReportStatus,
    val isUpdating: Boolean = false,
    val feedback: String? = null,
    val hasError: Boolean = false,
    val refreshReports: Boolean = false,
)

class ReportStatusActionViewModel(
    private val report: ModerationReport,
    private val markReportInReview: MarkReportInReviewUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportStatusActionUiState(report.reportStatus))
    val uiState: StateFlow<ReportStatusActionUiState> = _uiState.asStateFlow()

    fun markInReview() {
        if (_uiState.value.isUpdating || _uiState.value.status != ReportStatus.PENDIENTE) return
        _uiState.value = _uiState.value.copy(isUpdating = true, feedback = null, hasError = false)
        viewModelScope.launch {
            markReportInReview(report).fold(
                onSuccess = { status ->
                    _uiState.value =
                        ReportStatusActionUiState(
                            status = status,
                            feedback = "El reporte está en revisión. Se notificó al denunciante.",
                            refreshReports = true,
                        )
                },
                onFailure = { exception ->
                    val message =
                        when {
                            exception is ModerationValidationException && exception.error == ModerationError.AccessDenied ->
                                "No tienes permisos para actualizar este reporte."
                            exception is IOException -> "Sin conexión. Intenta de nuevo."
                            else -> "No se pudo actualizar el reporte. Puede que otro moderador ya lo haya tomado."
                        }
                    _uiState.value = _uiState.value.copy(isUpdating = false, feedback = message, hasError = true)
                },
            )
        }
    }
}
