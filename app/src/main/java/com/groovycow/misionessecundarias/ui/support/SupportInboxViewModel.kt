package com.groovycow.misionessecundarias.ui.support

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.SubmitSupportTicketUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SupportInboxUiState(
    val category: String = "Consulta",
    val subject: String = "",
    val message: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val radicado: String? = null,
)

class SupportInboxViewModel(
    private val submitSupportTicket: SubmitSupportTicketUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SupportInboxUiState())
    val uiState: StateFlow<SupportInboxUiState> = _uiState.asStateFlow()

    fun updateCategory(value: String) {
        _uiState.value = _uiState.value.copy(category = value, error = null)
    }

    fun updateSubject(value: String) {
        _uiState.value =
            _uiState.value.copy(
                subject = value.take(120),
                error = null,
            )
    }

    fun updateMessage(value: String) {
        _uiState.value =
            _uiState.value.copy(
                message = value.take(2000),
                error = null,
            )
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting || current.radicado != null) return

        viewModelScope.launch {
            _uiState.value = current.copy(isSubmitting = true, error = null)

            submitSupportTicket(
                current.category,
                current.subject,
                current.message,
            ).onSuccess { radicado ->
                _uiState.value =
                    _uiState.value.copy(
                        isSubmitting = false,
                        radicado = radicado,
                    )
            }.onFailure { throwable ->
                _uiState.value =
                    _uiState.value.copy(
                        isSubmitting = false,
                        error = throwable.message ?: "No fue posible enviar la solicitud.",
                    )
            }
        }
    }

    fun newTicket() {
        _uiState.value = SupportInboxUiState()
    }
}
