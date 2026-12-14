package com.groovycow.misionessecundarias.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AppealStatus
import com.groovycow.misionessecundarias.domain.model.MyAppeal
import com.groovycow.misionessecundarias.domain.usecase.GetMyAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitAccountAppealUseCase
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Momento en que está la apelación de la suspensión vigente. */
enum class AppealStage { LOADING, FORM, IN_REVIEW, REJECTED }

data class AccountAppealUiState(
    val stage: AppealStage = AppealStage.LOADING,
    val appeal: MyAppeal? = null,
    val isSubmitting: Boolean = false,
    val message: String? = null,
)

/** Pantalla de cuenta suspendida (HU-102). */
class AccountAppealViewModel(
    private val submitAppeal: SubmitAccountAppealUseCase,
    private val getMyAppeal: GetMyAppealUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AccountAppealUiState())
    val uiState: StateFlow<AccountAppealUiState> = _uiState.asStateFlow()

    /** Se reinicia en cada entrada: el ViewModel sobrevive al cierre de sesión. */
    fun load() {
        _uiState.value = AccountAppealUiState()
        viewModelScope.launch {
            // Si la consulta falla se muestra el formulario; el servidor impide los envíos repetidos.
            val appeal = getMyAppeal().getOrNull()
            _uiState.value = AccountAppealUiState(stage = stageOf(appeal), appeal = appeal)
        }
    }

    fun submit(reason: String) {
        val state = _uiState.value
        if (state.isSubmitting || state.stage != AppealStage.FORM) return
        _uiState.value = state.copy(isSubmitting = true, message = null)
        viewModelScope.launch {
            submitAppeal(reason).fold(
                onSuccess = {
                    _uiState.value =
                        AccountAppealUiState(
                            stage = AppealStage.IN_REVIEW,
                            appeal = MyAppeal(status = AppealStatus.PENDING, reason = reason.trim()),
                        )
                },
                onFailure = { error ->
                    _uiState.value =
                        AccountAppealUiState(
                            stage = AppealStage.FORM,
                            message = error.userMessage("No se pudo enviar la apelación. Intenta nuevamente."),
                        )
                },
            )
        }
    }

    private fun stageOf(appeal: MyAppeal?): AppealStage =
        when (appeal?.status) {
            AppealStatus.PENDING, AppealStatus.IN_REVIEW -> AppealStage.IN_REVIEW
            AppealStatus.REJECTED -> AppealStage.REJECTED
            else -> AppealStage.FORM
        }
}
