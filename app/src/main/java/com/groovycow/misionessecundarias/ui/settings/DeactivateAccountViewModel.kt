package com.groovycow.misionessecundarias.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.model.AuthException
import com.groovycow.misionessecundarias.domain.usecase.DeactivateAccountUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeactivateAccountValidationException
import com.groovycow.misionessecundarias.ui.auth.toMessage
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Estado del diálogo de desactivación de cuenta.
 *
 * @property isDialogVisible `true` mientras se muestra el diálogo.
 * @property password Contraseña actual digitada.
 * @property passwordError Error mostrado bajo el campo (vacía o incorrecta), o null.
 * @property isLoading `true` mientras hay una solicitud en curso.
 * @property error Error general (red, regla de negocio o servidor), o null.
 */
data class DeactivateAccountUiState(
    val isDialogVisible: Boolean = false,
    val password: String = "",
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    /** El botón de confirmar solo se habilita con una contraseña digitada y sin solicitud en curso. */
    val canConfirm: Boolean get() = password.isNotEmpty() && !isLoading
}

/** Eventos de una sola vez de la desactivación. */
sealed interface DeactivateAccountEvent {
    /** La cuenta quedó desactivada y la sesión cerrada: ir a Welcome. */
    data object Deactivated : DeactivateAccountEvent
}

/**
 * ViewModel de la desactivación de cuenta propia (HU-012).
 *
 * @param deactivateAccount Caso de uso que reautentica, desactiva y cierra la sesión.
 */
class DeactivateAccountViewModel(
    private val deactivateAccount: DeactivateAccountUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DeactivateAccountUiState())

    /** Estado observable del diálogo. */
    val uiState: StateFlow<DeactivateAccountUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DeactivateAccountEvent>(extraBufferCapacity = 1)

    /** Eventos de una sola vez. */
    val events: SharedFlow<DeactivateAccountEvent> = _events.asSharedFlow()

    /** Muestra el diálogo de advertencia. */
    fun open() {
        _uiState.value = DeactivateAccountUiState(isDialogVisible = true)
    }

    /** Cierra el diálogo sin llamar al backend. */
    fun dismiss() {
        if (_uiState.value.isLoading) return
        _uiState.value = DeactivateAccountUiState()
    }

    /** Actualiza la contraseña digitada y limpia los errores previos. @param value Texto digitado. */
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, passwordError = null, error = null) }

    /** Solicita la desactivación; ignora toques repetidos mientras hay una solicitud en curso. */
    fun confirm() {
        val current = _uiState.value
        if (current.isLoading) return
        _uiState.update { it.copy(isLoading = true, passwordError = null, error = null) }
        viewModelScope.launch {
            deactivateAccount(current.password).fold(
                onSuccess = {
                    _uiState.value = DeactivateAccountUiState()
                    _events.emit(DeactivateAccountEvent.Deactivated)
                },
                onFailure = { failure -> _uiState.update { it.withFailure(failure) } },
            )
        }
    }

    private fun DeactivateAccountUiState.withFailure(failure: Throwable): DeactivateAccountUiState {
        val authError = (failure as? AuthException)?.error
        return when {
            failure is DeactivateAccountValidationException -> copy(isLoading = false, passwordError = failure.error.toMessage())
            authError == AuthError.IncorrectCurrentPassword -> copy(isLoading = false, passwordError = authError.toMessage())
            authError == AuthError.NoConnection || failure.hasIOExceptionCause() -> copy(isLoading = false, error = NO_CONNECTION)
            else -> copy(isLoading = false, error = failure.userMessage(GENERIC_ERROR))
        }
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
        const val NO_CONNECTION = "Sin conexión. Intenta de nuevo"
        const val GENERIC_ERROR = "No fue posible desactivar la cuenta. Intenta de nuevo."
    }
}
