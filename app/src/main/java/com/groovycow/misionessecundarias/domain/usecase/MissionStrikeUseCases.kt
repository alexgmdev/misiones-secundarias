package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository

class GetMissionStrikeCandidatesUseCase(private val repository: MissionStrikeRepository) {
    suspend operator fun invoke(missionId: String): List<MissionStrikeCandidate> = repository.getCandidates(missionId)
}

class AssignMissionLatenessStrikeUseCase(private val repository: MissionStrikeRepository) {
    suspend operator fun invoke(
        missionId: String,
        applicationId: String,
        reason: String,
    ): String? = repository.assignStrike(missionId, applicationId, reason)
}

class GetOwnMissionStrikesUseCase(private val repository: MissionStrikeRepository) {
    suspend operator fun invoke(): List<OwnMissionStrike> = repository.getOwnStrikes()
}

class SubmitMissionStrikeAppealUseCase(private val repository: MissionStrikeRepository) {
    suspend operator fun invoke(
        strikeId: String,
        justification: String,
    ): Boolean = repository.submitAppeal(strikeId, justification)
}
