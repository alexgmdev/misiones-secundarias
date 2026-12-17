package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.usecase.GetSurrenderRequestUseCase
import com.groovycow.misionessecundarias.domain.usecase.RequestSurrenderUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Rendición anticipada de la misión visible en el panel. */
data class SurrenderUiState(
    /** Indica que ya se consultó si existe una solicitud. */
    val isLoaded: Boolean = false,
    val request: SurrenderRequest? = null,
    val isSending: Boolean = false,
    val error: String? = null,
)

/** Solicitud de rendición anticipada del publicador (HU-062). */
class SurrenderViewModel(
    private val getRequest: GetSurrenderRequestUseCase,
    private val requestSurrender: RequestSurrenderUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SurrenderUiState())
    val uiState: StateFlow<SurrenderUiState> = _uiState.asStateFlow()

    private var loadedMissionId: String? = null

    /** Actualiza la solicitud; si la consulta falla, conserva lo que ya se mostraba de la misma misión. */
    fun load(missionId: String): Job {
        if (missionId != loadedMissionId) {
            loadedMissionId = missionId
            _uiState.value = SurrenderUiState()
        }
        return viewModelScope.launch {
            if (!_uiState.value.isSending) refresh(missionId)
        }
    }

    /** Abre la votación; se ignora mientras haya un envío en curso. */
    fun request(missionId: String) {
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            val error = if (requestSurrender(missionId).isSuccess) null else REQUEST_ERROR
            refresh(missionId)
            if (missionId == loadedMissionId) _uiState.update { it.copy(isSending = false, error = error) }
        }
    }

    private suspend fun refresh(missionId: String) {
        val result = getRequest(missionId)
        currentCoroutineContext().ensureActive()
        result.onSuccess { request ->
            if (missionId == loadedMissionId) _uiState.update { it.copy(isLoaded = true, request = request) }
        }
    }

    private companion object {
        const val REQUEST_ERROR = "No fue posible solicitar la rendición. Inténtalo nuevamente."
    }
}
