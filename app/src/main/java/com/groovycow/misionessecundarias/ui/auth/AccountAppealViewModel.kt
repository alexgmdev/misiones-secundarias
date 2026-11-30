package com.groovycow.misionessecundarias.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.SubmitAccountAppealUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AccountAppealUiState(
    val isSubmitting: Boolean = false,
    val submitted: Boolean = false,
    val message: String? = null,
)

class AccountAppealViewModel(private val submitAppeal: SubmitAccountAppealUseCase) : ViewModel() {
    private val _uiState = MutableStateFlow(AccountAppealUiState())
    val uiState: StateFlow<AccountAppealUiState> = _uiState.asStateFlow()

    fun submit(reason: String) {
        if (_uiState.value.isSubmitting || _uiState.value.submitted) return
        _uiState.value = AccountAppealUiState(isSubmitting = true)
        viewModelScope.launch {
            submitAppeal(reason).fold(
                onSuccess = {
                    _uiState.value =
                        AccountAppealUiState(
                            submitted = true,
                            message = "Recibimos tu apelación. El equipo de moderación revisará el caso.",
                        )
                },
                onFailure = { error ->
                    _uiState.value =
                        AccountAppealUiState(
                            message = error.message ?: "No se pudo enviar la apelación. Intenta nuevamente.",
                        )
                },
            )
        }
    }
}
