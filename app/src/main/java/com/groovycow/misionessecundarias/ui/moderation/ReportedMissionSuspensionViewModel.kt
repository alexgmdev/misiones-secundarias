package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.usecase.SuspendReportedMissionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class ReportedMissionSuspensionUiState(
    val isSuspending: Boolean = false,
    val isSuspended: Boolean = false,
    val message: String? = null,
    val hasError: Boolean = false,
)

class ReportedMissionSuspensionViewModel(
    private val report: ModerationReport,
    private val suspendMission: SuspendReportedMissionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportedMissionSuspensionUiState())
    val uiState: StateFlow<ReportedMissionSuspensionUiState> = _uiState.asStateFlow()

    fun suspend(reason: String) {
        if (_uiState.value.isSuspending || _uiState.value.isSuspended) return
        if (report.reportStatus !in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)) {
            _uiState.value = _uiState.value.copy(message = "El reporte ya fue cerrado.", hasError = true)
            return
        }
        _uiState.value = _uiState.value.copy(isSuspending = true, message = null, hasError = false)
        viewModelScope.launch {
            suspendMission(report, reason).fold(
                onSuccess = {
                    _uiState.value =
                        ReportedMissionSuspensionUiState(
                            isSuspended = true,
                            message =
                                "La misión quedó suspendida. Se cancelaron las postulaciones " +
                                    "activas y se notificó a las personas involucradas.",
                        )
                },
                onFailure = { exception ->
                    val denied = (exception as? ModerationValidationException)?.error == ModerationError.AccessDenied
                    val message =
                        when {
                            denied -> "No tienes permisos para suspender esta misión."
                            exception is IllegalArgumentException -> exception.message ?: "Revisa los datos ingresados."
                            hasIOExceptionCause(exception) -> "Sin conexión. Intenta de nuevo."
                            else -> "No se pudo suspender la misión. Intenta nuevamente."
                        }
                    _uiState.value = _uiState.value.copy(isSuspending = false, message = message, hasError = true)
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
