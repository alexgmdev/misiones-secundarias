package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AccountAppeal
import com.groovycow.misionessecundarias.domain.usecase.GetAccountAppealsUseCase
import com.groovycow.misionessecundarias.domain.usecase.ResolveAppealUseCase
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pestañas de la bandeja. */
enum class AppealTab { PENDING, RESOLVED }

/** Decisión que espera confirmación. */
data class AppealDecision(val appeal: AccountAppeal, val approve: Boolean)

data class AccountAppealsUiState(
    val isLoading: Boolean = true,
    val appeals: List<AccountAppeal> = emptyList(),
    val tab: AppealTab = AppealTab.PENDING,
    val loadError: String? = null,
    val decision: AppealDecision? = null,
    val response: String = "",
    val isResolving: Boolean = false,
    val actionError: String? = null,
) {
    val pendingCount: Int get() = appeals.count { it.isPending }
    val resolvedCount: Int get() = appeals.size - pendingCount
    val visible: List<AccountAppeal> get() = appeals.filter { it.isPending == (tab == AppealTab.PENDING) }

    /** El rechazo exige una respuesta de al menos 10 caracteres. */
    val canConfirm: Boolean
        get() =
            decision != null && !isResolving &&
                (decision.approve || response.trim().length >= ResolveAppealUseCase.MIN_RESPONSE)
}

/** Bandeja de apelaciones de cuenta y sus decisiones (HU-107, 112 y 113). */
class AccountAppealsViewModel(
    private val getAppeals: GetAccountAppealsUseCase,
    private val resolveAppeal: ResolveAppealUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AccountAppealsUiState())
    val uiState: StateFlow<AccountAppealsUiState> = _uiState.asStateFlow()

    fun load() {
        _uiState.value = AccountAppealsUiState(tab = _uiState.value.tab)
        viewModelScope.launch {
            getAppeals().fold(
                onSuccess = { appeals -> _uiState.update { it.copy(isLoading = false, appeals = appeals) } },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, loadError = error.userMessage("No se pudieron cargar las apelaciones."))
                    }
                },
            )
        }
    }

    fun selectTab(tab: AppealTab) {
        _uiState.update { it.copy(tab = tab) }
    }

    fun askApprove(appeal: AccountAppeal) = ask(AppealDecision(appeal, approve = true))

    fun askReject(appeal: AccountAppeal) = ask(AppealDecision(appeal, approve = false))

    fun onResponseChange(value: String) {
        _uiState.update { it.copy(response = value.take(ResolveAppealUseCase.MAX_RESPONSE), actionError = null) }
    }

    fun dismiss() {
        if (_uiState.value.isResolving) return
        _uiState.update { it.copy(decision = null, response = "", actionError = null) }
    }

    fun confirm() {
        val state = _uiState.value
        val decision = state.decision
        if (decision == null || !state.canConfirm) return
        _uiState.value = state.copy(isResolving = true, actionError = null)
        viewModelScope.launch {
            resolveAppeal(decision.appeal.id, decision.approve, state.response).fold(
                onSuccess = { load() },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isResolving = false, actionError = error.userMessage("No se pudo resolver la apelación."))
                    }
                },
            )
        }
    }

    private fun ask(decision: AppealDecision) {
        _uiState.update { it.copy(decision = decision, response = "", actionError = null) }
    }
}
