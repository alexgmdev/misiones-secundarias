package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.PostMissionSummary
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import kotlin.coroutines.cancellation.CancellationException

class GetPostMissionSummaryUseCase(
    private val repository: MissionCompletionVerificationRepository,
) {
    suspend operator fun invoke(missionId: String): Result<PostMissionSummary?> =
        try {
            Result.success(repository.getPostMissionSummary(missionId))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
