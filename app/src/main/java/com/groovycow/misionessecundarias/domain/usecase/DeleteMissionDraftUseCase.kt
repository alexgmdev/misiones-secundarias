package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

/** Elimina un borrador propio que aún no ha sido publicado. */
class DeleteMissionDraftUseCase(private val repository: MissionRepository) {
    /**
     * Borra el borrador indicado.
     *
     * @param missionId Identificador del borrador propio.
     * @return Resultado de la operación o el error de repositorio.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(missionId: String): Result<Unit> =
        try {
            Result.success(repository.deleteMissionDraft(missionId))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
