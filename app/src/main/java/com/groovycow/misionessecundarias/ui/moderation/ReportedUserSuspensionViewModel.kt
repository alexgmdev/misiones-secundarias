package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

data class ReportedUserSuspensionUiState(
    val isSuspending: Boolean = false,
    val isSuspended: Boolean = false,
    val message: String? = null,
    val hasError: Boolean = false,
)

class ReportedUserSuspensionViewModel(
    private val report: ModerationReport,
    private val moderationRepository: ModerationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportedUserSuspensionUiState())
    val uiState: StateFlow<ReportedUserSuspensionUiState> = _uiState.asStateFlow()

    fun suspend(reason: String) {
        if (_uiState.value.isSuspending || _uiState.value.isSuspended) return
        val normalized = reason.trim()

        val validationError = validateSuspensionReason(normalized)
        if (validationError != null) {
            _uiState.value = _uiState.value.copy(message = validationError, hasError = true)
            return
        }

        _uiState.value = ReportedUserSuspensionUiState(isSuspending = true)
        viewModelScope.launch {
            try {
                moderationRepository.suspendReportedUser(report.id, normalized)
                _uiState.value =
                    ReportedUserSuspensionUiState(
                        isSuspended = true,
                        message = "Cuenta suspendida. El acceso a la app quedó bloqueado y el antecedente se registró.",
                    )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.value = ReportedUserSuspensionUiState(message = resolveErrorMessage(error), hasError = true)
            }
        }
    }

    private fun validateSuspensionReason(reason: String): String? =
        when {
            reason.isEmpty() || reason.length > 500 -> "El motivo es obligatorio (máximo 500 caracteres)."
            report.reportStatus !in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION) -> "El reporte ya fue cerrado."
            else -> null
        }

    private fun resolveErrorMessage(error: Throwable): String {
        val denied = (error as? ModerationValidationException)?.error == ModerationError.AccessDenied
        return when {
            denied -> "No tienes permisos para suspender esta cuenta."
            error is IllegalArgumentException -> error.message ?: "Revisa el motivo."
            hasIOExceptionCause(error) -> "Sin conexión. Intenta de nuevo."
            else -> "No se pudo suspender la cuenta. Intenta nuevamente."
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
