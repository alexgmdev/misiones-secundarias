package com.groovycow.misionessecundarias.ui.safety

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.SendPanicAlertUseCase
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Título del diálogo de confirmación del botón de pánico. */
const val PANIC_CONFIRM_TITLE = "¿Enviar alerta de emergencia?"

/** Mensaje del diálogo de confirmación del botón de pánico. */
const val PANIC_CONFIRM_MESSAGE = "Moderación recibirá tu ubicación y los datos de la misión."

/**
 * Estado del botón de pánico (HU-073).
 *
 * @property showConfirm `true` mientras el diálogo de confirmación está abierto.
 * @property isSending `true` mientras se envía (evita el doble toque).
 * @property message Resultado a mostrar (éxito o error), o `null`.
 * @property isError `true` si [message] es un error.
 * @property canRetry `true` si el error admite "Reintentar" (red o servidor, no reglas de negocio).
 */
data class PanicUiState(
    val showConfirm: Boolean = false,
    val isSending: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val canRetry: Boolean = false,
)

/** Gestiona la confirmación, el envío y el reintento de una alerta de pánico. */
class PanicViewModel(
    private val sendPanicAlert: SendPanicAlertUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PanicUiState())
    val uiState: StateFlow<PanicUiState> = _uiState.asStateFlow()

    private var pendingMissionId: String? = null

    /** Abre el diálogo de confirmación para la misión [missionId]. */
    fun request(missionId: String) {
        if (_uiState.value.isSending) return
        pendingMissionId = missionId
        _uiState.value = PanicUiState(showConfirm = true)
    }

    /** Cierra el diálogo sin enviar ni pedir la ubicación. */
    fun dismiss() {
        if (_uiState.value.isSending) return
        _uiState.value = _uiState.value.copy(showConfirm = false)
    }

    /** Descarta el mensaje de resultado. */
    fun dismissMessage() {
        if (_uiState.value.isSending) return
        _uiState.value = PanicUiState()
    }

    /** Envía la alerta tras la confirmación; se ignora si ya hay un envío en curso. */
    fun confirm() = send()

    /** Reenvía la misma alerta sin volver a pedir confirmación. */
    fun retry() = send()

    private fun send() {
        val missionId = pendingMissionId
        if (missionId == null || _uiState.value.isSending) return
        _uiState.value = PanicUiState(isSending = true)
        viewModelScope.launch {
            sendPanicAlert(missionId).fold(
                onSuccess = {
                    pendingMissionId = null
                    _uiState.value = PanicUiState(message = SENT)
                },
                onFailure = { exception ->
                    val business = exception is IllegalStateException
                    _uiState.value =
                        PanicUiState(message = exception.userMessage(FAILED), isError = true, canRetry = !business)
                },
            )
        }
    }

    private companion object {
        const val SENT = "Alerta enviada. Moderación fue notificada."
        const val FAILED = "No se pudo enviar la alerta"
    }
}
