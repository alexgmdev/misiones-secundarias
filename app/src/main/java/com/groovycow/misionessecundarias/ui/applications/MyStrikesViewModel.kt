package com.groovycow.misionessecundarias.ui.applications

import androidx.lifecycle.ViewModel
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike
import com.groovycow.misionessecundarias.domain.usecase.GetOwnMissionStrikesUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitMissionStrikeAppealUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MyStrikesUiState(
    val strikes: List<OwnMissionStrike> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoadError: Boolean = false,
    val submittingStrikeId: String? = null,
    val submissionError: String? = null,
    val confirmedStrikeIds: Set<String> = emptySet(),
)

class MyStrikesViewModel(
    private val getOwnStrikes: GetOwnMissionStrikesUseCase,
    private val submitAppeal: SubmitMissionStrikeAppealUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MyStrikesUiState())
    val uiState = _uiState.asStateFlow()

    suspend fun load() {
        _uiState.value = MyStrikesUiState(isLoading = true)
        refresh()
    }

    suspend fun submit(
        strikeId: String,
        justification: String,
    ): Boolean {
        val state = _uiState.value
        val text = justification.trim()
        if (state.submittingStrikeId != null || text.isEmpty() || !canSubmit(state, strikeId)) return false

        _uiState.value = state.copy(submittingStrikeId = strikeId, submissionError = null)
        return try {
            val submitted = submitAppeal(strikeId, text)
            if (submitted) {
                _uiState.update { it.copy(confirmedStrikeIds = it.confirmedStrikeIds + strikeId) }
                refresh()
            } else {
                _uiState.update { it.copy(submissionError = "No se pudo registrar el descargo para esta sanción.") }
            }
            submitted
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            _uiState.update { it.copy(submissionError = "No pudimos enviar el descargo. Inténtalo de nuevo.") }
            false
        } finally {
            _uiState.update { it.copy(submittingStrikeId = null) }
        }
    }

    fun clearSubmissionError() {
        _uiState.update { it.copy(submissionError = null) }
    }

    private fun canSubmit(
        state: MyStrikesUiState,
        strikeId: String,
    ): Boolean =
        strikeId !in state.confirmedStrikeIds &&
            state.strikes.any { it.id == strikeId && it.appeal == null }

    private suspend fun refresh() {
        try {
            val strikes = getOwnStrikes()
            _uiState.update { it.copy(strikes = strikes, hasLoadError = false) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            _uiState.update { it.copy(hasLoadError = true) }
        } finally {
            _uiState.update { it.copy(isLoading = false) }
        }
    }
}
