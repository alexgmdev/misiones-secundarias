package com.groovycow.misionessecundarias.ui.missions.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionDateChange
import com.groovycow.misionessecundarias.domain.model.MissionDateChangeResult
import com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.usecase.ProposeMissionDateChangeUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDetailsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

/** Estado del formulario de edición de una misión publicada (HU-032 y HU-033). */
data class EditMissionUiState(
    /** Identificador de la misión cargada. */
    val missionId: String = "",
    /** Título editable. */
    val title: String = "",
    /** Descripción editable. */
    val description: String = "",
    /** Requisitos editables. */
    val requirements: String = "",
    /** Categoría opcional. */
    val category: String = "",
    /** Recompensa informativa opcional. */
    val reward: String = "",
    /** Fecha y hora actuales de la misión; `null` cuando está por consensuar. */
    val currentDateTime: String? = null,
    /** Nueva fecha propuesta para la misión. */
    val dateChangeDate: LocalDate? = null,
    /** Nueva hora propuesta para la misión. */
    val dateChangeTime: LocalTime? = null,
    /** Motivo del cambio de fecha. */
    val dateChangeReason: String = "",
    /** Indica que el cambio de fecha se está procesando. */
    val isProposingDateChange: Boolean = false,
    /** Mensaje cuando se abre una votación en el foro. */
    val dateChangeMessage: String? = null,
    /** Error del cambio de fecha. */
    val dateChangeError: MissionError? = null,
    /** Indica que la actualización descriptiva está en curso. */
    val isSaving: Boolean = false,
    /** Misión actualizada correctamente. */
    val savedMission: Mission? = null,
    /** Error de validación, red o servidor de los datos descriptivos. */
    val error: MissionError? = null,
)

/** Maneja la edición de los datos descriptivos y la fecha de una misión publicada. */
class EditMissionViewModel(
    private val updateMissionDetailsUseCase: UpdateMissionDetailsUseCase,
    private val proposeMissionDateChangeUseCase: ProposeMissionDateChangeUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EditMissionUiState())
    private var loadedMission: Mission? = null

    /** Estado actual del formulario. */
    val uiState: StateFlow<EditMissionUiState> = _uiState.asStateFlow()

    /** Carga los valores actuales de [mission]. */
    fun load(mission: Mission) {
        val current = _uiState.value
        val keepsCurrentState =
            current.missionId == mission.id &&
                current.savedMission == null &&
                current.dateChangeMessage == null
        if (keepsCurrentState) return
        loadedMission = mission
        _uiState.value =
            EditMissionUiState(
                missionId = mission.id,
                title = mission.title,
                description = mission.description,
                requirements = mission.requirements.orEmpty(),
                category = mission.category.orEmpty(),
                reward = mission.reward.orEmpty(),
                currentDateTime = mission.dateTime,
            )
    }

    /** Actualiza el título. */
    fun onTitleChange(value: String) = update { copy(title = value) }

    /** Actualiza la descripción. */
    fun onDescriptionChange(value: String) = update { copy(description = value) }

    /** Actualiza los requisitos. */
    fun onRequirementsChange(value: String) = update { copy(requirements = value) }

    /** Actualiza la categoría opcional. */
    fun onCategoryChange(value: String) = update { copy(category = value) }

    /** Actualiza la recompensa informativa opcional. */
    fun onRewardChange(value: String) = update { copy(reward = value) }

    /** Actualiza la nueva fecha propuesta. */
    fun onDateChange(value: LocalDate) = updateDateChange { copy(dateChangeDate = value) }

    /** Actualiza la nueva hora propuesta. */
    fun onTimeChange(value: LocalTime) = updateDateChange { copy(dateChangeTime = value) }

    /** Actualiza el motivo del cambio de fecha. */
    fun onReasonChange(value: String) = updateDateChange { copy(dateChangeReason = value) }

    /** Valida y guarda los cambios descriptivos; ignora envíos repetidos. */
    fun save() {
        val current = _uiState.value
        if (current.isSaving || current.savedMission != null) return
        val update =
            MissionDetailsUpdate(
                title = current.title,
                description = current.description,
                requirements = current.requirements,
                category = current.category.takeIf { it.isNotBlank() },
                reward = current.reward.takeIf { it.isNotBlank() },
            )
        if (update.title.isBlank() || update.description.isBlank() || update.requirements.isBlank()) {
            _uiState.value = current.copy(error = MissionError.InvalidDetails)
            return
        }

        _uiState.value = current.copy(isSaving = true, error = null)
        viewModelScope.launch {
            updateMissionDetailsUseCase(current.missionId, update).fold(
                onSuccess = { mission ->
                    _uiState.value =
                        _uiState.value.copy(
                            isSaving = false,
                            savedMission = mergeDescriptiveChanges(mission),
                        )
                },
                onFailure = { exception ->
                    _uiState.value =
                        _uiState.value.copy(isSaving = false, error = exception.toMissionError())
                },
            )
        }
    }

    /** Valida y solicita el cambio de fecha de la misión. */
    fun proposeDateChange() {
        val current = _uiState.value
        if (current.isProposingDateChange || current.dateChangeMessage != null) return

        val date = current.dateChangeDate
        val time = current.dateChangeTime
        if (date == null || time == null) {
            _uiState.value =
                current.copy(
                    dateChangeError =
                        if (date == null) MissionError.DateRequired else MissionError.TimeRequired,
                )
            return
        }

        _uiState.value =
            current.copy(
                isProposingDateChange = true,
                dateChangeError = null,
                dateChangeMessage = null,
            )
        viewModelScope.launch {
            proposeMissionDateChangeUseCase(
                MissionDateChange(
                    missionId = current.missionId,
                    date = date,
                    time = time,
                    reason = current.dateChangeReason,
                ),
            ).fold(
                onSuccess = { result ->
                    _uiState.value =
                        when (result) {
                            is MissionDateChangeResult.DateUpdated ->
                                _uiState.value.copy(
                                    isProposingDateChange = false,
                                    savedMission = mergeDateChanges(result.mission),
                                )

                            is MissionDateChangeResult.VoteOpened ->
                                _uiState.value.copy(
                                    isProposingDateChange = false,
                                    dateChangeMessage = "Se abrió la votación en el foro: ${result.proposal.title}",
                                    dateChangeDate = null,
                                    dateChangeTime = null,
                                    dateChangeReason = "",
                                )
                        }
                },
                onFailure = { exception ->
                    _uiState.value =
                        _uiState.value.copy(
                            isProposingDateChange = false,
                            dateChangeError = exception.toMissionError(),
                        )
                },
            )
        }
    }

    private fun update(transform: EditMissionUiState.() -> EditMissionUiState) {
        val current = _uiState.value
        if (current.isSaving || current.savedMission != null) return
        _uiState.value = current.transform().copy(error = null)
    }

    private fun updateDateChange(transform: EditMissionUiState.() -> EditMissionUiState) {
        val current = _uiState.value
        if (current.isProposingDateChange || current.savedMission != null) return
        _uiState.value =
            current.transform().copy(
                dateChangeError = null,
                dateChangeMessage = null,
            )
    }

    private fun mergeDescriptiveChanges(updated: Mission): Mission =
        loadedMission?.copy(
            title = updated.title,
            description = updated.description,
            requirements = updated.requirements,
            category = updated.category,
            reward = updated.reward,
        ) ?: updated

    private fun mergeDateChanges(updated: Mission): Mission =
        loadedMission?.copy(
            dateTime = updated.dateTime,
            consensusDate = updated.consensusDate,
        ) ?: updated

    private fun Throwable.toMissionError(): MissionError =
        when (this) {
            is MissionValidationException -> error
            else -> if (hasIOExceptionCause()) MissionError.NoConnection else MissionError.ServerError
        }

    private fun Throwable.hasIOExceptionCause(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }
}
