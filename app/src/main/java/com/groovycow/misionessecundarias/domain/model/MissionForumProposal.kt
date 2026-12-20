package com.groovycow.misionessecundarias.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MissionForumProposal(
    val id: String,
    @SerialName("mission_id")
    val missionId: String,
    @SerialName("author_id")
    val authorId: String,
    val title: String,
    val description: String,
    @SerialName("option_for")
    val optionFor: String,
    @SerialName("option_against")
    val optionAgainst: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("votes_for")
    val votesFor: Int = 0,
    @SerialName("votes_against")
    val votesAgainst: Int = 0,
    @SerialName("my_vote")
    val myVote: Boolean? = null,
)

data class CreateForumProposal(
    val missionId: String,
    val title: String,
    val description: String,
    val optionFor: String,
    val optionAgainst: String,
)

data class CastForumVote(
    val proposalId: String,
    val voteFor: Boolean,
)
