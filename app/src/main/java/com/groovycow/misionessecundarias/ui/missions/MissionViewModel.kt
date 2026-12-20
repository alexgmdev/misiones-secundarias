package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.repository.OfflineMissionCatalog
import com.groovycow.misionessecundarias.domain.repository.isCatalogNetworkFailure
import com.groovycow.misionessecundarias.domain.usecase.FilterMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.MissionResult
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.ui.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Estado de la vista de misiones.
 *
 * @property missions Misiones cargadas para la pestaña actual.
 * @property results Misiones que cumplen los filtros, ya ordenadas.
 * @property categories Categorías disponibles para filtrar.
 */
data class MissionUiState(
    val isLoading: Boolean = true,
    val missions: List<Mission> = emptyList(),
    val error: String? = null,
    val showOnlyMine: Boolean = false,
    val filters: MissionFilters = MissionFilters(),
    val userLocation: GeoPoint? = null,
    val results: List<MissionResult> = emptyList(),
    val categories: List<String> = emptyList(),
    val cachedAtMillis: Long? = null,
)

class MissionViewModel(
    private val getMissionsUseCase: GetMissionsUseCase,
    private val getMyMissionsUseCase: GetMyMissionsUseCase,
    private val filterMissionsUseCase: FilterMissionsUseCase = FilterMissionsUseCase(),
    private val today: () -> LocalDate = { LocalDate.now(FilterMissionsUseCase.CALI_ZONE) },
    private val offlineCatalog: OfflineMissionCatalog? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MissionUiState())
    val uiState: StateFlow<MissionUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadMissions()
    }

    /** Carga las misiones disponibles. */
    fun loadMissions() = load(onlyMine = false) { offlineCatalog?.refresh() ?: getMissionsUseCase() }

    /** Carga solo las misiones creadas por el usuario actual (pestaña "Mis misiones"). */
    fun loadMyMissions() = load(onlyMine = true, getMyMissionsUseCase::invoke)

    /** Vuelve a cargar la pestaña actual. */
    fun reload() = if (_uiState.value.showOnlyMine) loadMyMissions() else loadMissions()

    fun onFiltersChange(filters: MissionFilters) = publish { it.copy(filters = filters) }

    fun onUserLocation(location: GeoPoint) = publish { it.copy(userLocation = location) }

    private fun load(
        onlyMine: Boolean,
        query: suspend () -> Result<List<Mission>>,
    ) {
        loadJob?.cancel()
        publish {
            // Al cambiar de pestaña no se muestran las misiones de la otra mientras carga.
            val kept = if (it.showOnlyMine == onlyMine && it.cachedAtMillis == null) it.missions else emptyList()
            it.copy(isLoading = true, error = null, showOnlyMine = onlyMine, missions = kept, cachedAtMillis = null)
        }
        loadJob =
            viewModelScope.launch {
                val result = query()
                // Una carga reemplazada no debe publicar su resultado ni su cancelación.
                ensureActive()
                result.fold(
                    onSuccess = { missions -> publish { it.copy(isLoading = false, missions = missions) } },
                    onFailure = { exception ->
                        showLoadFailure(exception, offlineCatalog.takeUnless { onlyMine })
                    },
                )
            }
    }

    private suspend fun showLoadFailure(
        exception: Throwable,
        catalog: OfflineMissionCatalog?,
    ) {
        val message = exception.userMessage("No fue posible cargar las misiones. Intenta de nuevo.")
        if (catalog == null || !exception.isCatalogNetworkFailure()) {
            publish { it.copy(isLoading = false, missions = emptyList(), error = message) }
            return
        }

        catalog.observe().collect { snapshot ->
            publish {
                it.copy(
                    isLoading = false,
                    missions = snapshot?.missions.orEmpty(),
                    error = message.takeIf { snapshot == null },
                    cachedAtMillis = snapshot?.updatedAtMillis,
                )
            }
        }
    }

    /** Aplica un cambio y recalcula los resultados y las categorías. */
    private fun publish(change: (MissionUiState) -> MissionUiState) {
        _uiState.update { current ->
            val next = change(current)
            next.copy(
                results =
                    filterMissionsUseCase(
                        missions = next.missions,
                        filters = next.filters.effectiveFor(next.showOnlyMine),
                        userLocation = next.userLocation,
                        today = today(),
                    ),
                categories =
                    next.missions
                        .mapNotNull { it.category?.trim()?.takeIf(String::isNotBlank) }
                        .distinct()
                        .sorted(),
            )
        }
    }
}
