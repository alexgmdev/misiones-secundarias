package com.groovycow.misionessecundarias.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.model.MissionCategoryShare
import com.groovycow.misionessecundarias.domain.model.OperationalMetricsComparison
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.usecase.CompareOperationalMetricsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionActivityUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionCategoryDistributionUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicationMetricsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.YearMonth

/** Estado de carga, acceso y resultados de las métricas de publicaciones. */
sealed interface PublicationMetricsUiState {
    data object Loading : PublicationMetricsUiState

    data object AccessDenied : PublicationMetricsUiState

    data class Error(val error: AdminError) : PublicationMetricsUiState

    data class Success(val metrics: PublicationMetrics) : PublicationMetricsUiState
}

/** Estado de la serie diaria del mes visible. */
sealed interface MissionActivityUiState {
    val month: YearMonth

    data class Loading(override val month: YearMonth) : MissionActivityUiState

    data class Error(override val month: YearMonth, val error: AdminError) : MissionActivityUiState

    data class Success(override val month: YearMonth, val days: List<MissionActivityDay>) : MissionActivityUiState
}

/** Estado del gráfico de distribución por categoría. */
sealed interface MissionCategoryUiState {
    data object Loading : MissionCategoryUiState

    data class Error(val error: AdminError) : MissionCategoryUiState

    data class Success(val categories: List<MissionCategoryShare>) : MissionCategoryUiState
}

/** Meses seleccionados y estado del diálogo de comparación. */
data class PeriodComparisonUiState(
    val periodA: YearMonth,
    val periodB: YearMonth,
    val currentMonth: YearMonth,
    val result: PeriodComparisonResult = PeriodComparisonResult.Idle,
)

/** Estado de la consulta correspondiente a los meses seleccionados. */
sealed interface PeriodComparisonResult {
    data object Idle : PeriodComparisonResult

    data object Loading : PeriodComparisonResult

    data class Error(val error: AdminError) : PeriodComparisonResult

    data class Success(val comparison: OperationalMetricsComparison) : PeriodComparisonResult
}

/** Coordina la consulta de métricas para cada visita a la pantalla. */
class PublicationMetricsViewModel(
    private val getPublicationMetrics: GetPublicationMetricsUseCase,
    private val getMissionActivity: GetMissionActivityUseCase,
    private val getMissionCategoryDistribution: GetMissionCategoryDistributionUseCase,
    private val compareOperationalMetrics: CompareOperationalMetricsUseCase,
    private val clock: Clock,
) : ViewModel() {
    private val _uiState = MutableStateFlow<PublicationMetricsUiState>(PublicationMetricsUiState.Loading)
    val uiState: StateFlow<PublicationMetricsUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    private val _activity = MutableStateFlow<MissionActivityUiState?>(null)
    val activity: StateFlow<MissionActivityUiState?> = _activity.asStateFlow()
    private var activityJob: Job? = null

    private val _categoryDistribution = MutableStateFlow<MissionCategoryUiState>(MissionCategoryUiState.Loading)
    val categoryDistribution: StateFlow<MissionCategoryUiState> = _categoryDistribution.asStateFlow()
    private var categoryJob: Job? = null

    private val _periodComparison = MutableStateFlow<PeriodComparisonUiState?>(null)
    val periodComparison: StateFlow<PeriodComparisonUiState?> = _periodComparison.asStateFlow()
    private var comparisonJob: Job? = null

    /** Cancela la consulta y borra los totales al salir de la pantalla. */
    fun clearMetrics() {
        loadJob?.cancel()
        loadJob = null
        _uiState.value = PublicationMetricsUiState.Loading
        activityJob?.cancel()
        activityJob = null
        _activity.value = null
        categoryJob?.cancel()
        categoryJob = null
        _categoryDistribution.value = MissionCategoryUiState.Loading
        closeComparison()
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

    /** Carga el mes actual en la primera visita o reintenta el mes visible. */
    fun loadActivity() {
        if (activityJob?.isActive == true) return
        fetchActivity(_activity.value?.month ?: YearMonth.now(clock))
    }

    /** Selecciona otro mes y cancela la consulta anterior antes de mostrarlo. */
    fun moveActivityMonth(offset: Long) {
        val current = _activity.value?.month ?: YearMonth.now(clock)
        fetchActivity(current.plusMonths(offset))
    }

    /** Carga o reintenta la distribución sin alterar los otros indicadores. */
    fun loadCategoryDistribution() {
        if (categoryJob?.isActive == true) return
        _categoryDistribution.value = MissionCategoryUiState.Loading
        categoryJob =
            viewModelScope.launch {
                val result = getMissionCategoryDistribution()
                ensureActive()
                _categoryDistribution.value =
                    result.fold(
                        onSuccess = { MissionCategoryUiState.Success(it) },
                        onFailure = { MissionCategoryUiState.Error(it.toAdminError()) },
                    )
            }
    }

    /** Abre la comparación con el mes anterior como A y el actual como B. */
    fun openComparison() {
        val current = YearMonth.now(clock)
        _periodComparison.value = PeriodComparisonUiState(current.minusMonths(1), current, current)
    }

    /** Anula cualquier consulta y borra la selección al cerrar el diálogo. */
    fun closeComparison() {
        comparisonJob?.cancel()
        comparisonJob = null
        _periodComparison.value = null
    }

    /** Cambia la selección y descarta resultados del par anterior. */
    fun selectComparisonPeriods(
        periodA: YearMonth,
        periodB: YearMonth,
    ) {
        val current = _periodComparison.value ?: return
        if (current.periodA == periodA && current.periodB == periodB) return
        comparisonJob?.cancel()
        comparisonJob = null
        _periodComparison.value = current.copy(periodA = periodA, periodB = periodB, result = PeriodComparisonResult.Idle)
    }

    /** Consulta ambos meses. Una solicitud en curso no se repite. */
    fun comparePeriods() {
        val current = _periodComparison.value ?: return
        if (comparisonJob?.isActive == true) return
        _periodComparison.value = current.copy(result = PeriodComparisonResult.Loading)
        comparisonJob =
            viewModelScope.launch {
                val result = compareOperationalMetrics(current.periodA, current.periodB)
                ensureActive()
                _periodComparison.value =
                    current.copy(
                        result =
                            result.fold(
                                onSuccess = { PeriodComparisonResult.Success(it) },
                                onFailure = { PeriodComparisonResult.Error(it.toAdminError()) },
                            ),
                    )
            }
    }

    private fun fetchActivity(month: YearMonth) {
        activityJob?.cancel()
        _activity.value = MissionActivityUiState.Loading(month)
        activityJob =
            viewModelScope.launch {
                val result = getMissionActivity(month)
                ensureActive()
                _activity.value =
                    result.fold(
                        onSuccess = { MissionActivityUiState.Success(month, it) },
                        onFailure = { MissionActivityUiState.Error(month, it.toAdminError()) },
                    )
            }
    }
}
