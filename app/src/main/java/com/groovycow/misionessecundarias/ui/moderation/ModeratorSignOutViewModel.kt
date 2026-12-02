package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.SignOutUseCase
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estado del cierre de sesión de moderación (HU-123). */
data class ModeratorSignOutUiState(
    val showConfirm: Boolean = false,
    val isSigningOut: Boolean = false,
    val error: String? = null,
)

/** Eventos de una sola vez del cierre de sesión de moderación. */
sealed interface ModeratorSignOutEvent {
    /** La sesión se cerró; la UI debe volver al inicio de sesión. */
    data object SignedOut : ModeratorSignOutEvent
}

/** Gestiona la confirmación y el cierre de la sesión activa de moderación. */
class ModeratorSignOutViewModel(
    private val signOutUseCase: SignOutUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ModeratorSignOutUiState())
    val uiState: StateFlow<ModeratorSignOutUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ModeratorSignOutEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<ModeratorSignOutEvent> = _events.asSharedFlow()

    /** Muestra la ventana de confirmación. */
    fun requestSignOut() {
        _uiState.value = _uiState.value.copy(showConfirm = true, error = null)
    }

    /** Cancela la confirmación sin cerrar la sesión. */
    fun dismiss() {
        if (_uiState.value.isSigningOut) return
        _uiState.value = _uiState.value.copy(showConfirm = false)
    }

    /** Confirma la salida e invalida la sesión. */
    fun confirm() {
        if (_uiState.value.isSigningOut) return
        viewModelScope.launch {
            _uiState.value = ModeratorSignOutUiState(isSigningOut = true, showConfirm = true)
            signOutUseCase().fold(
                onSuccess = {
                    _uiState.value = ModeratorSignOutUiState()
                    _events.emit(ModeratorSignOutEvent.SignedOut)
                },
                onFailure = { exception ->
                    _uiState.value =
                        ModeratorSignOutUiState(
                            error = exception.userMessage("No fue posible cerrar sesión. Intenta de nuevo."),
                        )
                },
            )
        }
    }

    /** Descarta el mensaje de error. */
    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
