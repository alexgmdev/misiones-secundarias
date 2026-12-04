package com.groovycow.misionessecundarias.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.usecase.GetMyReportsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Estado de la pantalla "Mis reportes" (HU-103).
 *
 * @property reports Reportes enviados, del más reciente al más antiguo.
 * @property isLoading `true` en la primera carga o tras un error (se muestra el indicador de pantalla completa).
 * @property isRefreshing `true` mientras se actualiza con la lista ya visible (deslizar o reintentar).
 * @property errorMessage Mensaje sin detalles técnicos si la última carga falló, o `null`.
 */
data class MyReportsUiState(
    val reports: List<MyReport> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

/** Carga los reportes propios al abrir la pantalla y al actualizarla. */
class MyReportsViewModel(
    private val getMyReports: GetMyReportsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MyReportsUiState(isLoading = true))

    /** Estado observable. */
    val uiState: StateFlow<MyReportsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Recarga la lista (deslizar hacia abajo o "Reintentar"). */
    fun refresh() = load()

    private fun load() {
        _uiState.update { it.copy(isLoading = it.reports.isEmpty(), isRefreshing = it.reports.isNotEmpty(), errorMessage = null) }
        viewModelScope.launch {
            getMyReports()
                .onSuccess { _uiState.value = MyReportsUiState(reports = it) }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = error.toMessage()) }
                }
        }
    }

    private fun Throwable.toMessage(): String =
        if (generateSequence(this) { it.cause }.any { it is IOException }) {
            "Sin conexión. Intenta de nuevo"
        } else {
            "No fue posible cargar tus reportes. Intenta de nuevo."
        }
}
