package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

/** Suspende una misión reportada tras validar el rol y el motivo de la decisión. */
class SuspendReportedMissionUseCase(private val moderationRepository: ModerationRepository) {
    suspend operator fun invoke(
        report: ModerationReport,
        reason: String,
    ): Result<Boolean> =
        try {
            if (!report.targetType.equals("Misión", ignoreCase = true)) {
                throw IllegalArgumentException("El reporte seleccionado no corresponde a una misión.")
            }
            if (!moderationRepository.getUserRole().equals("moderator", ignoreCase = true)) {
                throw ModerationValidationException(ModerationError.AccessDenied)
            }
            if (report.reportStatus !in setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)) {
                throw IllegalArgumentException("Solo se pueden suspender misiones con reportes activos.")
            }
            val normalizedReason = reason.trim()
            if (normalizedReason.isEmpty() || normalizedReason.length > 500) {
                throw IllegalArgumentException("Ingresa un motivo de 1 a 500 caracteres.")
            }
            Result.success(moderationRepository.suspendReportedMission(report.id, normalizedReason))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
