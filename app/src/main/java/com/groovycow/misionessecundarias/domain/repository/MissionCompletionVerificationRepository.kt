package com.groovycow.misionessecundarias.domain.repository

interface MissionCompletionVerificationRepository {
    suspend fun verifyParticipation(
        missionId: String,
        code: String,
    ): Boolean
}
