package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.SetReportedMissionVisibilityUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class ReportedMissionVisibilityUiState(
    val isHidden: Boolean,
    val isUpdating: Boolean = false,
    val message: String? = null,
    val hasError: Boolean = false,
)

class ReportedMissionVisibilityViewModel(
    private val report: ModerationReport,
    initialHidden: Boolean,
    private val setVisibility: SetReportedMissionVisibilityUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportedMissionVisibilityUiState(initialHidden))
    val uiState: StateFlow<ReportedMissionVisibilityUiState> = _uiState.asStateFlow()

    fun syncVisibility(hidden: Boolean) {
        if (!_uiState.value.isUpdating && _uiState.value.isHidden != hidden) {
            _uiState.value = _uiState.value.copy(isHidden = hidden, message = null, hasError = false)
        }
    }

    fun setHidden(hidden: Boolean) {
        if (_uiState.value.isUpdating || _uiState.value.isHidden == hidden) return
        if (hidden && report.reportStatus !in ACTIVE_REPORT_STATUSES) return

        _uiState.value = _uiState.value.copy(isUpdating = true, message = null, hasError = false)
        viewModelScope.launch {
            setVisibility(report, hidden).fold(
                onSuccess = { isHidden ->
                    _uiState.value =
                        ReportedMissionVisibilityUiState(
                            isHidden = isHidden,
                            message =
                                if (isHidden) {
                                    "La misión se ocultó de las listas públicas mientras se revisa el reporte."
                                } else {
                                    "La misión volvió a estar visible en las listas públicas."
                                },
                        )
                },
                onFailure = { exception ->
                    val isAccessDenied = (exception as? ModerationValidationException)?.error == ModerationError.AccessDenied
                    val message =
                        when {
                            isAccessDenied ->
                                "No tienes permisos para cambiar la visibilidad de esta misión."
                            hasIOExceptionCause(exception) -> "Sin conexión. Intenta de nuevo."
                            else -> "No se pudo actualizar la visibilidad de la misión."
                        }
                    _uiState.value = _uiState.value.copy(isUpdating = false, message = message, hasError = true)
                },
            )
        }
    }

    private fun hasIOExceptionCause(exception: Throwable): Boolean {
        var current: Throwable? = exception
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }

    private companion object {
        val ACTIVE_REPORT_STATUSES = setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)
    }
}
