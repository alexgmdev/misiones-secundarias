package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

/** Obtiene el contexto publicado de una misión reportada, exclusivamente para moderadores. */
class GetReportedMissionContextUseCase(
    private val moderationRepository: ModerationRepository,
    private val missionRepository: MissionRepository,
) {
    suspend operator fun invoke(report: ModerationReport): Result<Mission?> =
        try {
            if (!report.targetType.equals(MISSION_TARGET_TYPE, ignoreCase = true)) {
                throw IllegalArgumentException("El reporte seleccionado no corresponde a una misión.")
            }
            if (!moderationRepository.getUserRole().equals(MODERATOR_ROLE, ignoreCase = true)) {
                throw ModerationValidationException(ModerationError.AccessDenied)
            }

            Result.success(missionRepository.getMissionById(report.targetId))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private companion object {
        const val MODERATOR_ROLE = "moderator"
        const val MISSION_TARGET_TYPE = "Misión"
    }
}
