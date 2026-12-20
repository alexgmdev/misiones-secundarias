package com.groovycow.misionessecundarias.ui.missions.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.usecase.GetMissionMoodsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMoodUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetMyMoodUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ánimo del solucionador en una misión; [isSatisfied] es null mientras no se haya cargado. */
data class SolverMoodUiState(
    val isSatisfied: Boolean? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
)

/** Botón de ánimo del solucionador (HU-057), con un estado por misión. */
class SolverMoodViewModel(
    private val getMyMood: GetMyMoodUseCase,
    private val setMyMood: SetMyMoodUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(emptyMap<String, SolverMoodUiState>())
    val uiState: StateFlow<Map<String, SolverMoodUiState>> = _uiState.asStateFlow()

    /** Consulta el ánimo guardado de la misión. */
    fun load(missionId: String) {
        if (stateOf(missionId).isBusy) return
        viewModelScope.launch {
            getMyMood(missionId).fold(
                onSuccess = { save(missionId, SolverMoodUiState(isSatisfied = it)) },
                onFailure = { save(missionId, stateOf(missionId).copy(error = LOAD_ERROR)) },
            )
        }
    }

    /** Alterna entre conforme y disconforme; si falla, conserva el valor anterior. */
    fun toggle(missionId: String) {
        val current = stateOf(missionId)
        val satisfied = current.isSatisfied ?: return
        if (current.isBusy) return
        save(missionId, current.copy(isBusy = true, error = null))
        viewModelScope.launch {
            setMyMood(missionId, !satisfied).fold(
                onSuccess = { save(missionId, SolverMoodUiState(isSatisfied = !satisfied)) },
                onFailure = { save(missionId, SolverMoodUiState(isSatisfied = satisfied, error = SAVE_ERROR)) },
            )
        }
    }

    private fun stateOf(missionId: String) = _uiState.value[missionId] ?: SolverMoodUiState()

    private fun save(
        missionId: String,
        state: SolverMoodUiState,
    ) = _uiState.update { it + (missionId to state) }

    private companion object {
        const val LOAD_ERROR = "No fue posible consultar tu estado de ánimo."
        const val SAVE_ERROR = "No fue posible enviar tu estado de ánimo. Inténtalo nuevamente."
    }
}

/** Ánimos que recibe el publicador en el panel en vivo (HU-052 y HU-057). */
class MoodAlertsViewModel(
    private val getMissionMoods: GetMissionMoodsUseCase,
) : ViewModel() {
    private val _moods = MutableStateFlow<List<SolverMood>?>(null)

    /** Ánimos de la misión visible, o null mientras no se hayan podido consultar. */
    val moods: StateFlow<List<SolverMood>?> = _moods.asStateFlow()

    private var loadedMissionId: String? = null

    /** Actualiza los ánimos; si la consulta falla, conserva los que ya se mostraban de la misma misión. */
    fun load(missionId: String): Job {
        if (missionId != loadedMissionId) {
            loadedMissionId = missionId
            _moods.value = null
        }
        return viewModelScope.launch {
            val result = getMissionMoods(missionId)
            ensureActive()
            result.onSuccess {
                if (missionId == loadedMissionId) _moods.value = it
            }
        }
    }
}
