package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.repository.PendingArrivalConfirmation
import com.groovycow.misionessecundarias.domain.usecase.ConfirmArrivalUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPendingArrivalConfirmationsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ArrivalConfirmationUiState(
    val missionId: String? = null,
    val pending: List<PendingArrivalConfirmation> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val hasLoadError: Boolean = false,
    val confirmingId: String? = null,
    val confirmationError: String? = null,
    val failedApplicationId: String? = null,
    val confirmedParticipant: String? = null,
)

class ArrivalConfirmationViewModel(
    private val getPendingConfirmations: GetPendingArrivalConfirmationsUseCase,
    private val confirmArrival: ConfirmArrivalUseCase,
) : ViewModel() {
    private val requests = Mutex()
    private val _uiState = MutableStateFlow(ArrivalConfirmationUiState())
    val uiState = _uiState.asStateFlow()

    // La pantalla controla la vida de esta consulta y puede cancelarla al salir.
    suspend fun refresh(
        missionId: String,
        reset: Boolean = false,
    ) {
        requests.withLock {
            if (reset || _uiState.value.missionId != missionId) {
                _uiState.value = ArrivalConfirmationUiState(missionId = missionId)
            }
            _uiState.update { it.copy(isLoading = !it.hasLoaded && !it.hasLoadError) }
            try {
                val pending = getPendingConfirmations(missionId)
                _uiState.update { state ->
                    val keepError = pending.any { it.applicationId == state.failedApplicationId }
                    state.copy(
                        pending = pending,
                        hasLoaded = true,
                        hasLoadError = false,
                        confirmationError = state.confirmationError.takeIf { keepError },
                        failedApplicationId = state.failedApplicationId.takeIf { keepError },
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiState.update { it.copy(hasLoadError = true) }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun confirm(
        missionId: String,
        applicationId: String,
    ) {
        val state = _uiState.value
        if (state.missionId != missionId || state.confirmingId != null) return
        val request = state.pending.firstOrNull { it.applicationId == applicationId } ?: return

        _uiState.update {
            it.copy(confirmingId = applicationId, confirmationError = null, failedApplicationId = null, confirmedParticipant = null)
        }
        viewModelScope.launch {
            requests.withLock {
                if (_uiState.value.missionId == missionId) {
                    submit(missionId, request)
                }
            }
        }
    }

    private suspend fun submit(
        missionId: String,
        request: PendingArrivalConfirmation,
    ) {
        try {
            if (confirmArrival(missionId, request.applicationId)) {
                _uiState.update { state ->
                    state.copy(
                        pending = state.pending.filterNot { it.applicationId == request.applicationId },
                        confirmedParticipant = request.participantName,
                    )
                }
            } else {
                showConfirmationError(request.applicationId, "Esta llegada ya no se puede confirmar.")
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            showConfirmationError(request.applicationId, "No pudimos confirmar la llegada. Inténtalo de nuevo.")
        } finally {
            _uiState.update { it.copy(confirmingId = null) }
        }
    }

    private fun showConfirmationError(
        applicationId: String,
        message: String,
    ) {
        _uiState.update { it.copy(confirmationError = message, failedApplicationId = applicationId) }
    }

    fun dismissConfirmationError() {
        _uiState.update { it.copy(confirmationError = null, failedApplicationId = null) }
    }
}
