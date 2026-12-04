package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateMissionDraft
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

/** Actualiza un borrador propio sin cambiar su estado. */
class UpdateMissionDraftUseCase(private val repository: MissionRepository) {
    /**
     * Persiste los cambios de un borrador existente.
     *
     * @param missionId Identificador del borrador propio.
     * @param draft Datos editados en el formulario.
     * @return Misión actualizada o el error de repositorio.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(
        missionId: String,
        draft: CreateMissionDraft,
    ): Result<Mission> =
        try {
            Result.success(repository.updateMissionDraft(missionId, draft))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
