package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.AbandonMissionUseCase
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
 * Estado del abandono de una misión (HU-074).
 *
 * @property pendingApplicationId Postulación cuyo diálogo de confirmación está abierto, o `null`.
 * @property isAbandoning `true` mientras se envía (evita el doble toque).
 * @property error Error de negocio, de red o del servidor.
 */
data class AbandonMissionUiState(
    val pendingApplicationId: String? = null,
    val isAbandoning: Boolean = false,
    val error: String? = null,
)

/** Eventos de una sola vez del abandono. */
sealed interface AbandonMissionEvent {
    /** El solucionador quedó fuera de la misión; la UI vuelve al menú principal y muestra [message]. */
    data class Left(val message: String) : AbandonMissionEvent
}

/** Gestiona la confirmación y el envío del abandono de una misión en curso. */
class AbandonMissionViewModel(
    private val abandonMission: AbandonMissionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AbandonMissionUiState())
    val uiState: StateFlow<AbandonMissionUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AbandonMissionEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<AbandonMissionEvent> = _events.asSharedFlow()

    /** Abre el diálogo de advertencia para [applicationId]. */
    fun request(applicationId: String) {
        if (_uiState.value.isAbandoning) return
        _uiState.value = _uiState.value.copy(pendingApplicationId = applicationId, error = null)
    }

    /** Cierra el diálogo sin abandonar. */
    fun dismiss() {
        if (_uiState.value.isAbandoning) return
        _uiState.value = _uiState.value.copy(pendingApplicationId = null)
    }

    /** Descarta el mensaje de error. */
    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    /** Envía el abandono; se ignora si no hay confirmación pendiente o ya hay un envío en curso. */
    fun confirm() {
        val state = _uiState.value
        val applicationId = state.pendingApplicationId
        if (applicationId == null || state.isAbandoning) return
        _uiState.value = state.copy(isAbandoning = true, error = null)
        viewModelScope.launch {
            abandonMission(applicationId).fold(
                onSuccess = {
                    _uiState.value = AbandonMissionUiState()
                    _events.emit(AbandonMissionEvent.Left(LEFT_MESSAGE))
                },
                onFailure = { exception ->
                    val message = if (hasIOExceptionCause(exception)) NO_CONNECTION else exception.userMessage(FALLBACK)
                    _uiState.value = AbandonMissionUiState(error = message)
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
        const val LEFT_MESSAGE = "Abandonaste la misión"
        const val NO_CONNECTION = "Sin conexión. Intenta de nuevo"
        const val FALLBACK = "No fue posible abandonar la misión. Intenta de nuevo."
    }
}
