package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository

class VerifyMissionCompletionUseCase(
    private val repository: MissionCompletionVerificationRepository,
) {
    suspend operator fun invoke(
        missionId: String,
        code: String,
    ): Boolean = repository.verifyParticipation(missionId, code)
}
