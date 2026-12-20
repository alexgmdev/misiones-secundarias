package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportedUserAudit
import com.groovycow.misionessecundarias.domain.usecase.GetReportedUserAuditUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface ReportedUserDetailUiState {
    data object Loading : ReportedUserDetailUiState

    data class Success(val audit: ReportedUserAudit?) : ReportedUserDetailUiState

    data object AccessDenied : ReportedUserDetailUiState

    data class Error(val error: ModerationError) : ReportedUserDetailUiState
}

class ReportedUserDetailViewModel(
    private val report: ModerationReport,
    private val getReportedUserAudit: GetReportedUserAuditUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReportedUserDetailUiState>(ReportedUserDetailUiState.Loading)
    val uiState: StateFlow<ReportedUserDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        // Recargar tras una acción conserva el contenido: volver a "cargando" repetiría la recarga sin fin.
        if (_uiState.value !is ReportedUserDetailUiState.Success) _uiState.value = ReportedUserDetailUiState.Loading
        viewModelScope.launch {
            getReportedUserAudit(report).fold(
                onSuccess = { audit -> _uiState.value = ReportedUserDetailUiState.Success(audit) },
                onFailure = { exception ->
                    val error =
                        when {
                            exception is ModerationValidationException -> exception.error
                            hasIOExceptionCause(exception) -> ModerationError.NoConnection
                            else -> ModerationError.ServerError
                        }
                    _uiState.value =
                        if (error == ModerationError.AccessDenied) {
                            ReportedUserDetailUiState.AccessDenied
                        } else {
                            ReportedUserDetailUiState.Error(error)
                        }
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
}
