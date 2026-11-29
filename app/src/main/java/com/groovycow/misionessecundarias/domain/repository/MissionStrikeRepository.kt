package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate

interface MissionStrikeRepository {
    suspend fun getCandidates(missionId: String): List<MissionStrikeCandidate>

    suspend fun assignStrike(
        missionId: String,
        applicationId: String,
        reason: String,
    ): String?
}
