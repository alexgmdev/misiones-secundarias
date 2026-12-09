package com.groovycow.misionessecundarias.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.usecase.GetPublicationMetricsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estado de carga, acceso y resultados de las métricas de publicaciones. */
sealed interface PublicationMetricsUiState {
    data object Loading : PublicationMetricsUiState

    data object AccessDenied : PublicationMetricsUiState

    data class Error(val error: AdminError) : PublicationMetricsUiState

    data class Success(val metrics: PublicationMetrics) : PublicationMetricsUiState
}

/** Coordina la consulta de métricas para cada visita a la pantalla. */
class PublicationMetricsViewModel(
    private val getPublicationMetrics: GetPublicationMetricsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<PublicationMetricsUiState>(PublicationMetricsUiState.Loading)
    val uiState: StateFlow<PublicationMetricsUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    /** Cancela la consulta y borra los totales al salir de la pantalla. */
    fun clearMetrics() {
        loadJob?.cancel()
        loadJob = null
        _uiState.value = PublicationMetricsUiState.Loading
    }

    /** Solicita los totales y evita cargas simultáneas. */
    fun loadMetrics() {
        if (loadJob?.isActive == true) return
        _uiState.value = PublicationMetricsUiState.Loading
        loadJob =
            viewModelScope.launch {
                _uiState.value =
                    getPublicationMetrics().fold(
                        onSuccess = { PublicationMetricsUiState.Success(it) },
                        onFailure = { exception ->
                            val error = exception.toAdminError()
                            if (error == AdminError.AccessDenied) {
                                PublicationMetricsUiState.AccessDenied
                            } else {
                                PublicationMetricsUiState.Error(error)
                            }
                        },
                    )
            }
    }
}
