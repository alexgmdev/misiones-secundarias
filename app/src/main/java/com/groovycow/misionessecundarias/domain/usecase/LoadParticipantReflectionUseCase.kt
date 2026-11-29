package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionLogbook
import com.groovycow.misionessecundarias.domain.repository.LogbookRepository
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository

data class ParticipantReflection(
    val isVerified: Boolean,
    val entry: MissionLogbook? = null,
)

class LoadParticipantReflectionUseCase(
    private val verificationRepository: MissionCompletionVerificationRepository,
    private val logbookRepository: LogbookRepository,
) {
    suspend operator fun invoke(missionId: String): ParticipantReflection {
        val isVerified = verificationRepository.hasVerifiedParticipation(missionId)
        return ParticipantReflection(
            isVerified = isVerified,
            entry = if (isVerified) logbookRepository.getOwnParticipantLogbook(missionId) else null,
        )
    }
}
