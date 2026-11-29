package com.groovycow.misionessecundarias.domain.repository

interface MissionCompletionVerificationRepository {
    suspend fun hasVerifiedParticipation(missionId: String): Boolean

    suspend fun verifyParticipation(
        missionId: String,
        code: String,
    ): Boolean
}
