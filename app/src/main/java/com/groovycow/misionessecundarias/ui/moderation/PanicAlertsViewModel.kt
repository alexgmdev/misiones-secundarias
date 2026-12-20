package com.groovycow.misionessecundarias.ui.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.domain.usecase.GetPanicAlertsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado de la sección "Alertas de emergencia" (HU-073).
 *
 * @property alerts Alertas abiertas, la más reciente primero.
 * @property isLoading `true` mientras se consultan.
 */
data class PanicAlertsUiState(
    val alerts: List<PanicAlert> = emptyList(),
    val isLoading: Boolean = false,
) {
    /** La sección solo se muestra si hay alertas abiertas. */
    val isVisible: Boolean get() = alerts.isNotEmpty()
}

/** Carga las alertas de pánico abiertas para la cola de moderación. */
class PanicAlertsViewModel(
    private val getPanicAlerts: GetPanicAlertsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PanicAlertsUiState())
    val uiState: StateFlow<PanicAlertsUiState> = _uiState.asStateFlow()

    /** Consulta las alertas abiertas; ante un error la sección queda oculta. */
    fun load() {
        _uiState.value = _uiState.value.copy(isLoading = true)
        viewModelScope.launch {
            val alerts = getPanicAlerts().getOrDefault(emptyList())
            _uiState.value = PanicAlertsUiState(alerts = alerts)
        }
    }
}
