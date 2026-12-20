package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

class SetReportedMissionVisibilityUseCase(
    private val moderationRepository: ModerationRepository,
) {
    suspend operator fun invoke(
        report: ModerationReport,
        hidden: Boolean,
    ): Result<Boolean> =
        try {
            if (!report.targetType.equals(MISSION_TARGET_TYPE, ignoreCase = true)) {
                throw IllegalArgumentException("El reporte seleccionado no corresponde a una misión.")
            }
            if (!moderationRepository.getUserRole().equals(MODERATOR_ROLE, ignoreCase = true)) {
                throw ModerationValidationException(ModerationError.AccessDenied)
            }
            if (hidden && report.reportStatus !in ACTIVE_REPORT_STATUSES) {
                throw IllegalStateException("Solo se puede ocultar una misión mientras el reporte está activo.")
            }

            Result.success(moderationRepository.setReportedMissionHidden(report.id, hidden))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private companion object {
        const val MODERATOR_ROLE = "moderator"
        const val MISSION_TARGET_TYPE = "Misión"
        val ACTIVE_REPORT_STATUSES = setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)
    }
}
