package com.groovycow.misionessecundarias.ui.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.usecase.VerifyMissionCompletionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MissionCompletionVerificationUiState(
    val missionId: String? = null,
    val code: String = "",
    val isSubmitting: Boolean = false,
    val isVerified: Boolean = false,
    val error: VerificationError? = null,
)

enum class VerificationError { REJECTED, REQUEST_FAILED }

class MissionCompletionVerificationViewModel(
    private val verifyCompletion: VerifyMissionCompletionUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MissionCompletionVerificationUiState())
    val uiState = _uiState.asStateFlow()
    private var verificationJob: Job? = null

    fun open(missionId: String) {
        if (!_uiState.value.isSubmitting) {
            _uiState.value = MissionCompletionVerificationUiState(missionId = missionId)
        }
    }

    fun dismiss() {
        if (!_uiState.value.isSubmitting) {
            _uiState.value = MissionCompletionVerificationUiState()
        }
    }

    fun clear() {
        verificationJob?.cancel()
        _uiState.value = MissionCompletionVerificationUiState()
    }

    fun changeCode(code: String) {
        _uiState.update { state ->
            if (state.isSubmitting || state.isVerified) state else state.copy(code = code, error = null)
        }
    }

    fun submit() {
        val state = _uiState.value
        val missionId = state.missionId ?: return
        if (state.code.isBlank() || state.isSubmitting || state.isVerified) return

        _uiState.value = state.copy(isSubmitting = true, error = null)
        verificationJob =
            viewModelScope.launch {
                try {
                    val verified = verifyCompletion(missionId, state.code.trim())
                    ensureActive()
                    if (verified) {
                        _uiState.update { it.copy(isVerified = true, code = "") }
                    } else {
                        _uiState.update { it.copy(error = VerificationError.REJECTED) }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    if (isActive) _uiState.update { it.copy(error = VerificationError.REQUEST_FAILED) }
                } finally {
                    if (isActive) _uiState.update { it.copy(isSubmitting = false) }
                }
            }
    }
}
