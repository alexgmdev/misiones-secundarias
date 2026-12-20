package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.usecase.GetProgressSignalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.SendProgressSignalUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado del envío de señales de un solucionador en una misión. */
data class SendSignalUiState(
    val isSending: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
)

/** Botones de señales del solucionador (HU-058 y HU-059), con un estado por misión. */
class SendSignalViewModel(
    private val sendSignal: SendProgressSignalUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(emptyMap<String, SendSignalUiState>())
    val uiState: StateFlow<Map<String, SendSignalUiState>> = _uiState.asStateFlow()

    /** Envía [kind]; se ignora mientras haya un envío en curso para la misma misión. */
    fun send(
        missionId: String,
        kind: ProgressSignalKind,
    ) {
        if (_uiState.value[missionId]?.isSending == true) return
        save(missionId, SendSignalUiState(isSending = true))
        viewModelScope.launch {
            sendSignal(missionId, kind).fold(
                onSuccess = { save(missionId, SendSignalUiState(message = confirmation(kind))) },
                onFailure = { save(missionId, SendSignalUiState(message = SEND_ERROR, isError = true)) },
            )
        }
    }

    private fun confirmation(kind: ProgressSignalKind) =
        when (kind) {
            ProgressSignalKind.POSITIVE -> "Avance enviado al publicador."
            ProgressSignalKind.NEGATIVE -> "Contratiempo enviado al publicador."
        }

    private fun save(
        missionId: String,
        state: SendSignalUiState,
    ) = _uiState.update { it + (missionId to state) }

    private companion object {
        const val SEND_ERROR = "No fue posible enviar la señal. Inténtalo nuevamente."
    }
}

/** Señales que recibe el publicador en el panel en vivo (HU-058). */
class ProgressSignalsViewModel(
    private val getSignals: GetProgressSignalsUseCase,
) : ViewModel() {
    private val _signals = MutableStateFlow<List<ProgressSignal>?>(null)

    /** Señales de la misión visible, o null mientras no se hayan podido consultar. */
    val signals: StateFlow<List<ProgressSignal>?> = _signals.asStateFlow()

    private var loadedMissionId: String? = null

    /** Actualiza las señales; si la consulta falla, conserva las que ya se mostraban de la misma misión. */
    fun load(missionId: String): Job {
        if (missionId != loadedMissionId) {
            loadedMissionId = missionId
            _signals.value = null
        }
        return viewModelScope.launch {
            val result = getSignals(missionId)
            ensureActive()
            result.onSuccess {
                if (missionId == loadedMissionId) _signals.value = it
            }
        }
    }
}
