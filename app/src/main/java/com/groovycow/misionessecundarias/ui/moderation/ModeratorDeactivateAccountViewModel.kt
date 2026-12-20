package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.ModeratorDeactivateUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Estado de la acción "Desactivar cuenta" del moderador.
 *
 * @property isDeactivating `true` mientras hay una solicitud en curso.
 * @property isDeactivated `true` cuando la cuenta quedó desactivada.
 * @property message Mensaje de éxito o error para el usuario.
 * @property hasError `true` si [message] es un error.
 */
data class ModeratorDeactivateAccountUiState(
    val isDeactivating: Boolean = false,
    val isDeactivated: Boolean = false,
    val message: String? = null,
    val hasError: Boolean = false,
)

/**
 * ViewModel de la desactivación de cuenta por moderador (HU-012).
 *
 * @param reportId Reporte de usuario en revisión.
 * @param deactivateUser Caso de uso que valida el motivo y llama a `moderator_deactivate_account`.
 */
class ModeratorDeactivateAccountViewModel(
    private val reportId: String,
    private val deactivateUser: ModeratorDeactivateUserUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ModeratorDeactivateAccountUiState())

    /** Estado observable. */
    val uiState: StateFlow<ModeratorDeactivateAccountUiState> = _uiState.asStateFlow()

    /** Desactiva la cuenta con el [reason] dado; ignora toques repetidos y repeticiones tras el éxito. */
    fun deactivate(reason: String) {
        if (_uiState.value.isDeactivating || _uiState.value.isDeactivated) return
        _uiState.value = ModeratorDeactivateAccountUiState(isDeactivating = true)
        viewModelScope.launch {
            deactivateUser(reportId, reason).fold(
                onSuccess = {
                    _uiState.value = ModeratorDeactivateAccountUiState(isDeactivated = true, message = "Cuenta desactivada")
                },
                onFailure = { _uiState.value = ModeratorDeactivateAccountUiState(message = it.toMessage(), hasError = true) },
            )
        }
    }

    private fun Throwable.toMessage(): String =
        when {
            this is IllegalArgumentException || this is IllegalStateException -> message ?: GENERIC_ERROR
            hasIOExceptionCause() -> "Sin conexión. Intenta de nuevo"
            else -> GENERIC_ERROR
        }

    private fun Throwable.hasIOExceptionCause(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }

    private companion object {
        const val GENERIC_ERROR = "No fue posible desactivar la cuenta. Intenta de nuevo."
    }
}
