package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.usecase.CastSurrenderVoteUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetSurrenderRequestUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Votación de rendición que ve un solucionador en una misión. */
data class SurrenderVoteUiState(
    val request: SurrenderRequest? = null,
    /** Solicitud cuya ventana emergente se cerró sin votar. */
    val postponedRequestId: String? = null,
    val isSending: Boolean = false,
    val error: String? = null,
) {
    /** Indica si la solicitud debe aparecer en una ventana emergente. */
    val showsPopup: Boolean
        get() = request != null && request.canVote && request.id != postponedRequestId
}

/** Voto del solucionador en la rendición anticipada (HU-063), con un estado por misión. */
class SurrenderVoteViewModel(
    private val getRequest: GetSurrenderRequestUseCase,
    private val castVote: CastSurrenderVoteUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(emptyMap<String, SurrenderVoteUiState>())
    val uiState: StateFlow<Map<String, SurrenderVoteUiState>> = _uiState.asStateFlow()

    /** Consulta la solicitud de la misión; si falla, conserva la que ya se mostraba. */
    fun load(missionId: String) {
        viewModelScope.launch { refresh(missionId) }
    }

    /** Registra el voto, una sola vez por solicitud. */
    fun vote(
        missionId: String,
        approves: Boolean,
    ) {
        val state = stateOf(missionId)
        val request = state.request?.takeIf { it.canVote } ?: return
        if (state.isSending) return
        change(missionId) { it.copy(isSending = true, error = null) }
        viewModelScope.launch {
            val error = if (castVote(request.id, approves).isSuccess) null else VOTE_ERROR
            refresh(missionId)
            // Con error se cierra la ventana para que el mensaje sea visible; el botón permite reintentar.
            val postponed = if (error == null) state.postponedRequestId else request.id
            change(missionId) { it.copy(isSending = false, error = error, postponedRequestId = postponed) }
        }
    }

    /** Cierra la ventana emergente sin votar. */
    fun postpone(missionId: String) = change(missionId) { it.copy(postponedRequestId = it.request?.id) }

    /** Vuelve a mostrar la ventana emergente. */
    fun reopen(missionId: String) = change(missionId) { it.copy(postponedRequestId = null, error = null) }

    private suspend fun refresh(missionId: String) {
        getRequest(missionId).onSuccess { request -> change(missionId) { it.copy(request = request) } }
    }

    private fun stateOf(missionId: String) = _uiState.value[missionId] ?: SurrenderVoteUiState()

    private fun change(
        missionId: String,
        transform: (SurrenderVoteUiState) -> SurrenderVoteUiState,
    ) = _uiState.update { it + (missionId to transform(it[missionId] ?: SurrenderVoteUiState())) }

    private companion object {
        const val VOTE_ERROR = "No fue posible enviar tu voto. Inténtalo nuevamente."
    }
}
