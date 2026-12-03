package com.groovycow.misionessecundarias.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.usecase.SubmitReportUseCase
import com.groovycow.misionessecundarias.domain.validation.ReportFieldError
import com.groovycow.misionessecundarias.domain.validation.ReportValidator
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Estado de la hoja de reporte.
 *
 * @property reasons Motivos del catálogo para el destino.
 * @property selectedReason Motivo elegido, o `null`.
 * @property details Descripción digitada.
 * @property reasonError Error del campo motivo.
 * @property detailsError Error del campo descripción.
 * @property isSubmitting `true` mientras se envía (evita el doble envío).
 * @property error Error de negocio, de red o del servidor.
 */
data class ReportUiState(
    val reasons: List<ReportReason>,
    val selectedReason: ReportReason? = null,
    val details: String = "",
    val reasonError: String? = null,
    val detailsError: String? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

/** Eventos de una sola vez de la hoja de reporte. */
sealed interface ReportEvent {
    /** El reporte se registró; la UI cierra la hoja y muestra [message]. */
    data class Sent(val message: String) : ReportEvent
}

/** Gestiona el formulario de reporte de una misión o un usuario. */
class ReportViewModel(
    private val target: ReportTarget,
    private val submitReport: SubmitReportUseCase,
    private val validator: ReportValidator = ReportValidator(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportUiState(reasons = ReportReason.forTarget(target)))
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ReportEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<ReportEvent> = _events.asSharedFlow()

    /** Elige el motivo del reporte. */
    fun selectReason(reason: ReportReason) {
        _uiState.value = _uiState.value.copy(selectedReason = reason, reasonError = null, detailsError = null, error = null)
    }

    /** Actualiza la descripción. */
    fun updateDetails(text: String) {
        _uiState.value = _uiState.value.copy(details = text, detailsError = null, error = null)
    }

    /** Descarta el mensaje de error general. */
    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    /** Valida y envía el reporte; ignora la llamada si ya hay un envío en curso. */
    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val reason = state.selectedReason
        val fieldError = validator.validate(reason, state.details)
        if (fieldError != null || reason == null) {
            _uiState.value =
                state.copy(
                    reasonError = fieldError?.takeIf { it == ReportFieldError.ReasonRequired }?.message,
                    detailsError = fieldError?.takeIf { it != ReportFieldError.ReasonRequired }?.message,
                )
        } else {
            send(NewReport(target, reason, state.details))
        }
    }

    private fun send(report: NewReport) {
        _uiState.value = _uiState.value.copy(isSubmitting = true, error = null)
        viewModelScope.launch {
            submitReport(report).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isSubmitting = false)
                    _events.emit(ReportEvent.Sent(SENT_MESSAGE))
                },
                onFailure = { exception ->
                    val message = if (hasIOExceptionCause(exception)) NO_CONNECTION else exception.userMessage(FALLBACK)
                    _uiState.value = _uiState.value.copy(isSubmitting = false, error = message)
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
        const val SENT_MESSAGE = "Reporte enviado. Moderación lo revisará pronto."
        const val NO_CONNECTION = "Sin conexión. Intenta de nuevo"
        const val FALLBACK = "No fue posible enviar el reporte. Intenta de nuevo."
    }
}
