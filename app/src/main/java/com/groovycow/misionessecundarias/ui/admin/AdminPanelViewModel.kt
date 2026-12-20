package com.groovycow.misionessecundarias.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.usecase.GetAdminMetricsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** Estado de la interfaz del Panel Administrativo de Moderador. */
sealed interface AdminPanelUiState {
    /** Se están consultando el rol y las métricas operativas. */
    data object Loading : AdminPanelUiState

    /** El usuario es un moderador/admin autorizado y se muestran sus métricas. */
    data class Success(
        val metrics: AdminMetrics,
        val selectedPeriod: AdminTimePeriod = AdminTimePeriod.ALL,
        val selectedCategory: String? = null,
    ) : AdminPanelUiState

    /** Acceso denegado porque el usuario no posee rol de moderador ni administrador. */
    data object AccessDenied : AdminPanelUiState

    /** Error de conexión o servidor al consultar el panel. */
    data class Error(val error: AdminError) : AdminPanelUiState
}

/** ViewModel del Panel Administrativo (Monitoreo y Métricas). */
class AdminPanelViewModel(
    private val getAdminMetricsUseCase: GetAdminMetricsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AdminPanelUiState>(AdminPanelUiState.Loading)
    val uiState: StateFlow<AdminPanelUiState> = _uiState.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(AdminTimePeriod.ALL)
    val selectedPeriod: StateFlow<AdminTimePeriod> = _selectedPeriod.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    init {
        loadMetrics()
    }

    /** Consulta las métricas aplicando el período y categoría seleccionados. */
    fun loadMetrics() {
        _uiState.value = AdminPanelUiState.Loading
        viewModelScope.launch {
            getAdminMetricsUseCase(_selectedPeriod.value, _selectedCategory.value).fold(
                onSuccess = { metrics ->
                    _uiState.value =
                        AdminPanelUiState.Success(
                            metrics = metrics,
                            selectedPeriod = _selectedPeriod.value,
                            selectedCategory = _selectedCategory.value,
                        )
                },
                onFailure = { exception ->
                    val adminError = exception.toAdminError()
                    _uiState.value =
                        if (adminError == AdminError.AccessDenied) {
                            AdminPanelUiState.AccessDenied
                        } else {
                            AdminPanelUiState.Error(adminError)
                        }
                },
            )
        }
    }

    /** Actualiza el filtro por período de tiempo (HU-091) y recalcula el panel. */
    fun updatePeriod(period: AdminTimePeriod) {
        if (_selectedPeriod.value == period) return
        _selectedPeriod.value = period
        loadMetrics()
    }

    /** Actualiza el filtro por categoría temática (HU-092) y recalcula las métricas de misiones. */
    fun updateCategory(category: String?) {
        val normalized = category?.trim()?.takeIf(String::isNotEmpty)
        if (_selectedCategory.value == normalized) return
        _selectedCategory.value = normalized
        loadMetrics()
    }
}

internal fun Throwable.toAdminError(): AdminError =
    when {
        this is AdminValidationException -> error
        hasIOExceptionCause() -> AdminError.NoConnection
        else -> AdminError.ServerError
    }

private fun Throwable.hasIOExceptionCause(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        if (current is IOException) return true
        current = current.cause
    }
    return false
}
