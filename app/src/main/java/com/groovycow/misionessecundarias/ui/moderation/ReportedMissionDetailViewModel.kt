package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.usecase.GetReportedMissionContextUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface ReportedMissionDetailUiState {
    data object Loading : ReportedMissionDetailUiState

    data class Success(val mission: Mission?) : ReportedMissionDetailUiState

    data object AccessDenied : ReportedMissionDetailUiState

    data class Error(val error: ModerationError) : ReportedMissionDetailUiState
}

class ReportedMissionDetailViewModel(
    private val report: ModerationReport,
    private val getReportedMissionContext: GetReportedMissionContextUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReportedMissionDetailUiState>(ReportedMissionDetailUiState.Loading)
    val uiState: StateFlow<ReportedMissionDetailUiState> = _uiState.asStateFlow()

    fun load() {
        // Recargar tras una acción conserva el contenido: volver a "cargando" repetiría la recarga sin fin.
        if (_uiState.value !is ReportedMissionDetailUiState.Success) _uiState.value = ReportedMissionDetailUiState.Loading
        viewModelScope.launch {
            getReportedMissionContext(report).fold(
                onSuccess = { mission -> _uiState.value = ReportedMissionDetailUiState.Success(mission) },
                onFailure = { exception ->
                    val error =
                        when {
                            exception is ModerationValidationException -> exception.error
                            hasIOExceptionCause(exception) -> ModerationError.NoConnection
                            else -> ModerationError.ServerError
                        }
                    _uiState.value =
                        if (error == ModerationError.AccessDenied) {
                            ReportedMissionDetailUiState.AccessDenied
                        } else {
                            ReportedMissionDetailUiState.Error(error)
                        }
                },
            )
        }
    }

    fun markMissionSuspended() {
        val current = _uiState.value as? ReportedMissionDetailUiState.Success ?: return
        val mission = current.mission ?: return
        _uiState.value = ReportedMissionDetailUiState.Success(mission.copy(status = "Suspendida", moderationHidden = true))
    }

    private fun hasIOExceptionCause(exception: Throwable): Boolean {
        var current: Throwable? = exception
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }
}
