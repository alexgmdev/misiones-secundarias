package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike

interface MissionStrikeRepository {
    suspend fun getCandidates(missionId: String): List<MissionStrikeCandidate>

    suspend fun getOwnStrikes(): List<OwnMissionStrike>

    suspend fun submitAppeal(
        strikeId: String,
        justification: String,
    ): Boolean

    suspend fun assignStrike(
        missionId: String,
        applicationId: String,
        reason: String,
    ): String?
}
