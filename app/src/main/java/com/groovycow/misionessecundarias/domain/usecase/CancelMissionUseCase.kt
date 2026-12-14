package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

/**
 * Cancela una misión creada por el publicador (HU-038).
 *
 * Solo admite misiones en estado "Publicada" o "Asignada". Una vez cancelada, la misión
 * deja de mostrarse en la búsqueda porque el listado público solo consulta "Publicada".
 */
class CancelMissionUseCase(
    private val missionRepository: MissionRepository,
) {
    /**
     * @param missionId Identificador de la misión que el publicador quiere cancelar.
     * @return Misión cancelada, o el error tipado/de repositorio.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(missionId: String): Result<Mission> {
        return try {
            val mission =
                missionRepository.getMissionById(missionId)
                    ?: throw MissionValidationException(MissionError.NotFound)

            if (mission.status == CANCELLED_STATUS) {
                Result.success(mission)
            } else {
                validate(mission)
                Result.success(missionRepository.cancelMission(missionId))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    private fun validate(mission: Mission) {
        if (mission.status !in CANCELLABLE_STATUSES) {
            throw MissionValidationException(MissionError.NotCancellable)
        }
    }

    companion object {
        /** Estado final de una misión cancelada por su publicador. */
        const val CANCELLED_STATUS = "Cancelada"

        private val CANCELLABLE_STATUSES = setOf("Publicada", "Asignada")
    }
}
