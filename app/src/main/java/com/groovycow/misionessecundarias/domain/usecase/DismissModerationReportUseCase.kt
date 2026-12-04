package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

/**
 * Desestima un reporte de moderación por considerarse infundado (HU - Moderación y Seguridad).
 *
 * Archiva el caso como 'Desestimado' sin aplicar sanciones al contenido o usuario reportado.
 */
class DismissModerationReportUseCase(
    private val moderationRepository: ModerationRepository,
) {
    /**
     * @param report Reporte que se desea desestimar.
     * @return El estado del reporte actualizado (ReportStatus.DESESTIMADO).
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(report: ModerationReport): Result<ReportStatus> {
        return try {
            validatePermissionsAndStatus(report)
            Result.success(moderationRepository.dismissReport(report.id))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    private suspend fun validatePermissionsAndStatus(report: ModerationReport) {
        if (!moderationRepository.getUserRole().equals(MODERATOR_ROLE, ignoreCase = true)) {
            throw ModerationValidationException(ModerationError.AccessDenied)
        }
        if (report.reportStatus !in ACTIVE_REPORT_STATUSES) {
            throw IllegalArgumentException("Solo se pueden desestimar reportes activos.")
        }
    }

    private companion object {
        const val MODERATOR_ROLE = "moderator"
        val ACTIVE_REPORT_STATUSES = setOf(ReportStatus.PENDIENTE, ReportStatus.EN_REVISION)
    }
}
