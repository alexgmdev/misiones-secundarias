package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportedUserAudit
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

/** Carga denuncias recibidas y sanciones previas de un usuario, previa validación de moderador. */
class GetReportedUserAuditUseCase(
    private val moderationRepository: ModerationRepository,
) {
    suspend operator fun invoke(report: ModerationReport): Result<ReportedUserAudit?> =
        try {
            if (!report.targetType.equals(USER_TARGET_TYPE, ignoreCase = true)) {
                throw IllegalArgumentException("El reporte seleccionado no corresponde a un usuario.")
            }
            if (!moderationRepository.getUserRole().equals(MODERATOR_ROLE, ignoreCase = true)) {
                throw ModerationValidationException(ModerationError.AccessDenied)
            }

            val profile = moderationRepository.getReportedUserProfile(report.targetId)
            if (profile == null) {
                Result.success(null)
            } else {
                val reports = moderationRepository.getReportsReceivedByUser(profile.id)
                val sanctions = moderationRepository.getSanctionsForUser(profile.id)
                Result.success(ReportedUserAudit(profile, reports, sanctions))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private companion object {
        const val MODERATOR_ROLE = "moderator"
        const val USER_TARGET_TYPE = "Usuario"
    }
}
