package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionLogbook
import com.groovycow.misionessecundarias.domain.repository.LogbookRepository
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import kotlin.coroutines.cancellation.CancellationException

data class ParticipantReflection(
    val isVerified: Boolean,
    val entry: MissionLogbook? = null,
    val hasEntryLoadError: Boolean = false,
)

class LoadParticipantReflectionUseCase(
    private val verificationRepository: MissionCompletionVerificationRepository,
    private val logbookRepository: LogbookRepository,
) {
    suspend operator fun invoke(missionId: String): ParticipantReflection {
        if (!verificationRepository.hasVerifiedParticipation(missionId)) {
            return ParticipantReflection(isVerified = false)
        }

        return try {
            ParticipantReflection(isVerified = true, entry = logbookRepository.getOwnParticipantLogbook(missionId))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            ParticipantReflection(isVerified = true, hasEntryLoadError = true)
        }
    }
}
