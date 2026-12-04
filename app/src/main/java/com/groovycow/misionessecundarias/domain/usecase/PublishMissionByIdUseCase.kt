package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

/** Publica un borrador propio a partir de su identificador. */
class PublishMissionByIdUseCase(
    private val missionRepository: MissionRepository,
    private val publishMissionUseCase: PublishMissionUseCase,
) {
    /**
     * Busca la misión, la valida y la publica.
     *
     * @param missionId Identificador del borrador propio.
     * @return Misión publicada o el error de validación/repositorio.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(missionId: String): Result<Mission> {
        val mission =
            try {
                missionRepository.getMissionById(missionId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                return Result.failure(exception)
            }
        return if (mission == null) {
            Result.failure(IllegalStateException("La misión no existe o no te pertenece."))
        } else {
            publishMissionUseCase(mission)
        }
    }
}
