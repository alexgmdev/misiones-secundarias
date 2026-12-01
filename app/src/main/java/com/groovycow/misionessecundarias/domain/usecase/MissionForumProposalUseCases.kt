package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.repository.MissionForumProposalRepository

class GetMissionForumProposalsUseCase(
    private val repository: MissionForumProposalRepository,
) {
    suspend operator fun invoke(missionId: String): List<MissionForumProposal> {
        require(missionId.isNotBlank()) {
            "La misión no es válida."
        }

        return repository.getProposals(missionId)
    }
}

class CreateMissionForumProposalUseCase(
    private val repository: MissionForumProposalRepository,
) {
    suspend operator fun invoke(
        proposal: CreateForumProposal,
    ): MissionForumProposal {
        val title = proposal.title.trim()
        val description = proposal.description.trim()
        val optionFor = proposal.optionFor.trim()
        val optionAgainst = proposal.optionAgainst.trim()

        require(proposal.missionId.isNotBlank()) {
            "La misión no es válida."
        }
        require(title.length in 5..120) {
            "El título debe tener entre 5 y 120 caracteres."
        }
        require(description.length in 10..1000) {
            "La descripción debe tener entre 10 y 1000 caracteres."
        }
        require(optionFor.length in 1..80) {
            "La primera opción debe tener entre 1 y 80 caracteres."
        }
        require(optionAgainst.length in 1..80) {
            "La segunda opción debe tener entre 1 y 80 caracteres."
        }
        require(!optionFor.equals(optionAgainst, ignoreCase = true)) {
            "Las opciones deben ser diferentes."
        }

        return repository.createProposal(
            proposal.copy(
                title = title,
                description = description,
                optionFor = optionFor,
                optionAgainst = optionAgainst,
            ),
        )
    }
}

class VoteOnMissionForumProposalUseCase(
    private val repository: MissionForumProposalRepository,
) {
    suspend operator fun invoke(vote: CastForumVote) {
        require(vote.proposalId.isNotBlank()) {
            "La propuesta no es válida."
        }

        require(repository.getMyVote(vote.proposalId) == null) {
            "Ya has votado en esta propuesta."
        }

        repository.vote(vote)
    }
}
