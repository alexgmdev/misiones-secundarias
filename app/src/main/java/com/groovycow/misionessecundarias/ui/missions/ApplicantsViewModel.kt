package com.groovycow.misionessecundarias.ui.missions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.ApplicationDecision
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.usecase.AssignMissionLatenessStrikeUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionApplicantsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionStrikeCandidatesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateApplicationStatusUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado de la gestión de postulantes de una misión propia. */
data class ApplicantsUiState(
    val isLoading: Boolean = false,
    val applicants: List<MissionApplicant> = emptyList(),
    val error: String? = null,
    val updatingApplicationId: String? = null,
    val actionMessage: String? = null,
    val isActionError: Boolean = false,
    val progress: Map<String, PublicProgress> = emptyMap(),
)

data class MissionStrikeUiState(
    val missionId: String? = null,
    val candidates: Map<String, MissionStrikeCandidate> = emptyMap(),
    val isLoading: Boolean = false,
    val hasLoadError: Boolean = false,
    val assigningApplicationId: String? = null,
    val assignmentError: String? = null,
)

/** Carga postulantes y registra la decisión del publicador. */
class ApplicantsViewModel(
    private val getMissionApplicants: GetMissionApplicantsUseCase,
    private val updateApplicationStatus: UpdateApplicationStatusUseCase,
    private val getStrikeCandidates: GetMissionStrikeCandidatesUseCase,
    private val assignMissionStrike: AssignMissionLatenessStrikeUseCase,
    private val getPublicProgress: GetPublicProgressUseCase? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ApplicantsUiState())
    val uiState: StateFlow<ApplicantsUiState> = _uiState.asStateFlow()

    private val _strikeState = MutableStateFlow(MissionStrikeUiState())
    val strikeState = _strikeState.asStateFlow()

    suspend fun loadStrikeCandidates(missionId: String) {
        _strikeState.value = MissionStrikeUiState(missionId = missionId, isLoading = true)
        try {
            val candidates = getStrikeCandidates(missionId).associateBy { it.applicationId }
            updateStrikesFor(missionId) { it.copy(candidates = candidates, isLoading = false) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            updateStrikesFor(missionId) { it.copy(isLoading = false, hasLoadError = true) }
        }
    }

    suspend fun assignStrike(
        missionId: String,
        applicationId: String,
        reason: String,
    ): Boolean {
        val state = _strikeState.value
        val candidate = state.candidates[applicationId]
        val trimmedReason = reason.trim()
        val isReady = state.missionId == missionId && state.assigningApplicationId == null
        if (!isReady || candidate?.eligible != true || trimmedReason.isEmpty()) {
            return false
        }

        _strikeState.value = state.copy(assigningApplicationId = applicationId, assignmentError = null)
        return try {
            val strikeId = assignMissionStrike(missionId, applicationId, trimmedReason)
            updateStrikesFor(missionId) { current ->
                if (strikeId == null) {
                    current.copy(assignmentError = "No se pudo asignar el strike a esta postulación.")
                } else {
                    val assigned = candidate.copy(strikeId = strikeId, eligible = false)
                    current.copy(candidates = current.candidates + (applicationId to assigned))
                }
            }
            strikeId != null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            updateStrikesFor(missionId) { it.copy(assignmentError = "No pudimos guardar el strike. Inténtalo de nuevo.") }
            false
        } finally {
            updateStrikesFor(missionId) { it.copy(assigningApplicationId = null) }
        }
    }

    fun dismissStrikeError() {
        _strikeState.update { it.copy(assignmentError = null) }
    }

    private fun updateStrikesFor(
        missionId: String,
        transform: (MissionStrikeUiState) -> MissionStrikeUiState,
    ) {
        _strikeState.update { if (it.missionId == missionId) transform(it) else it }
    }

    fun loadApplicants(missionId: String) {
        viewModelScope.launch {
            _uiState.value = ApplicantsUiState(isLoading = true)
            getMissionApplicants(missionId).fold(
                onSuccess = { applicants ->
                    val progress =
                        getPublicProgress?.invoke(applicants.map { it.solverId }.distinct())?.getOrNull().orEmpty()
                    _uiState.value = ApplicantsUiState(applicants = applicants, progress = progress)
                },
                onFailure = { exception ->
                    _uiState.value =
                        ApplicantsUiState(
                            error = exception.toApplicantsErrorMessage(isUpdate = false),
                        )
                },
            )
        }
    }

    fun decide(
        applicationId: String,
        decision: ApplicationDecision,
    ) {
        if (_uiState.value.updatingApplicationId != null) return

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    updatingApplicationId = applicationId,
                    actionMessage = null,
                    isActionError = false,
                )

            updateApplicationStatus(applicationId, decision).fold(
                onSuccess = {
                    _uiState.value =
                        _uiState.value.copy(
                            applicants =
                                _uiState.value.applicants.map { applicant ->
                                    if (applicant.id == applicationId) {
                                        applicant.copy(status = decision.databaseValue)
                                    } else {
                                        applicant
                                    }
                                },
                            updatingApplicationId = null,
                            actionMessage =
                                if (decision == ApplicationDecision.ACCEPT) {
                                    "La postulación fue aceptada."
                                } else {
                                    "La postulación fue rechazada."
                                },
                        )
                },
                onFailure = { exception ->
                    _uiState.value =
                        _uiState.value.copy(
                            updatingApplicationId = null,
                            actionMessage = exception.toApplicantsErrorMessage(isUpdate = true),
                            isActionError = true,
                        )
                },
            )
        }
    }

    fun dismissNotice() {
        _uiState.value =
            _uiState.value.copy(
                error = null,
                actionMessage = null,
                isActionError = false,
            )
    }
}

internal fun Throwable.toApplicantsErrorMessage(isUpdate: Boolean): String {
    val rawMessage = message.orEmpty()
    val fallback =
        if (isUpdate) {
            "No fue posible guardar la decisión. Inténtalo nuevamente."
        } else {
            "No fue posible consultar los postulantes. Inténtalo nuevamente."
        }

    return when {
        rawMessage.contains("permission denied for table applications", ignoreCase = true) ->
            "No fue posible guardar la decisión porque faltan permisos en la base de datos."

        rawMessage.contains("Headers:", ignoreCase = true) ||
            rawMessage.contains("Authorization=Bearer", ignoreCase = true) ||
            rawMessage.contains("URL:", ignoreCase = true) -> fallback

        rawMessage.isBlank() -> fallback
        else -> rawMessage
    }
}
