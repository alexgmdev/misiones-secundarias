package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.PostMissionSummary

interface MissionCompletionVerificationRepository {
    suspend fun getPostMissionSummary(missionId: String): PostMissionSummary?

    suspend fun hasVerifiedParticipation(missionId: String): Boolean

    suspend fun verifyParticipation(
        missionId: String,
        code: String,
    ): Boolean
}
