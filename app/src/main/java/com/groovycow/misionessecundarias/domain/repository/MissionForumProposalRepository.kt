package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal

interface MissionForumProposalRepository {

    suspend fun getProposals(missionId: String): List<MissionForumProposal>

    suspend fun createProposal(
        proposal: CreateForumProposal,
    ): MissionForumProposal

    suspend fun vote(
        vote: CastForumVote,
    )

    suspend fun getMyVote(
        proposalId: String,
    ): Boolean?
}
