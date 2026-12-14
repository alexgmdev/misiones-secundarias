package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.usecase.CancelMissionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** Estado de la acción "Cancelar Misión" (HU-038). */
data class CancelMissionUiState(
    /** Indica que la solicitud de cancelación está en curso. */
    val isCancelling: Boolean = false,
    /** Misión ya cancelada tras una cancelación exitosa. */
    val cancelledMission: Mission? = null,
    /** Motivo por el que no se pudo cancelar. */
    val error: MissionError? = null,
)

/** Ejecuta la cancelación de una misión y expone el resultado a la pantalla. */
class CancelMissionViewModel(
    private val cancelMissionUseCase: CancelMissionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CancelMissionUiState())
    val uiState: StateFlow<CancelMissionUiState> = _uiState.asStateFlow()

    /** Cancela la misión y bloquea solicitudes duplicadas mientras espera al backend. */
    fun cancel(missionId: String) {
        if (_uiState.value.isCancelling || _uiState.value.cancelledMission != null) return
        _uiState.value = CancelMissionUiState(isCancelling = true)

        viewModelScope.launch {
            cancelMissionUseCase(missionId).fold(
                onSuccess = { mission ->
                    _uiState.value = CancelMissionUiState(cancelledMission = mission)
                },
                onFailure = { exception ->
                    _uiState.value = CancelMissionUiState(error = exception.toMissionError())
                },
            )
        }
    }

    /** Cierra el aviso de error para permitir un nuevo intento. */
    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    /** Limpia el resultado después de navegar de vuelta. */
    fun consumeCancelledMission() {
        _uiState.value = CancelMissionUiState()
    }

    private fun Throwable.toMissionError(): MissionError =
        when {
            this is MissionValidationException -> error
            hasIOExceptionCause() -> MissionError.NoConnection
            else -> MissionError.ServerError
        }

    private fun Throwable.hasIOExceptionCause(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }
}
