package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ModerationError
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

class MarkReportInReviewUseCase(
    private val moderationRepository: ModerationRepository,
) {
    suspend operator fun invoke(report: ModerationReport): Result<ReportStatus> =
        try {
            if (!moderationRepository.getUserRole().equals(MODERATOR_ROLE, ignoreCase = true)) {
                throw ModerationValidationException(ModerationError.AccessDenied)
            }
            if (report.reportStatus != ReportStatus.PENDIENTE) {
                throw IllegalStateException("Solo se pueden poner en revisión reportes pendientes.")
            }
            Result.success(moderationRepository.markReportInReview(report.id))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private companion object {
        const val MODERATOR_ROLE = "moderator"
    }
}
