package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.repository.MissionForumProposalRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class MissionForumProposalRepositoryImpl(
    private val supabase: SupabaseClient,
) : MissionForumProposalRepository {
    override suspend fun getProposals(missionId: String): List<MissionForumProposal> {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        val proposals =
            supabase
                .from("mission_forum_proposals")
                .select(
                    columns =
                        Columns.raw(
                            "id,mission_id,author_id,title,description," +
                                "option_for,option_against,created_at",
                        ),
                ) {
                    filter {
                        eq("mission_id", missionId)
                    }
                }
                .decodeList<MissionForumProposal>()

        return proposals.map { proposal ->
            val votes = getVoteRecords(proposal.id)

            proposal.copy(
                votesFor = votes.count { it.voteFor },
                votesAgainst = votes.count { !it.voteFor },
                myVote = votes.firstOrNull { it.voterId == userId }?.voteFor,
            )
        }.sortedByDescending { it.createdAt }
    }

    override suspend fun createProposal(proposal: CreateForumProposal): MissionForumProposal {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        return supabase
            .from("mission_forum_proposals")
            .insert(
                NewForumProposal(
                    missionId = proposal.missionId,
                    authorId = userId,
                    title = proposal.title.trim(),
                    description = proposal.description.trim(),
                    optionFor = proposal.optionFor.trim(),
                    optionAgainst = proposal.optionAgainst.trim(),
                ),
            ) {
                select(
                    columns =
                        Columns.raw(
                            "id,mission_id,author_id,title,description," +
                                "option_for,option_against,created_at",
                        ),
                )
            }
            .decodeSingle<MissionForumProposal>()
    }

    override suspend fun vote(vote: CastForumVote) {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        supabase
            .from("mission_forum_votes")
            .insert(
                NewForumVote(
                    proposalId = vote.proposalId,
                    voterId = userId,
                    voteFor = vote.voteFor,
                ),
            )
    }

    override suspend fun getMyVote(proposalId: String): Boolean? {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("No hay una sesión autenticada.")

        return supabase
            .from("mission_forum_votes")
            .select(
                columns = Columns.raw("vote_for"),
            ) {
                filter {
                    eq("proposal_id", proposalId)
                    eq("voter_id", userId)
                }
            }
            .decodeList<ForumVoteRecord>()
            .firstOrNull()
            ?.voteFor
    }

    private suspend fun getVoteRecords(proposalId: String): List<ForumVoteRecord> {
        return supabase
            .from("mission_forum_votes")
            .select(
                columns = Columns.raw("voter_id,vote_for"),
            ) {
                filter {
                    eq("proposal_id", proposalId)
                }
            }
            .decodeList<ForumVoteRecord>()
    }

    @Serializable
    private data class NewForumProposal(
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
    )

    @Serializable
    private data class NewForumVote(
        @SerialName("proposal_id")
        val proposalId: String,
        @SerialName("voter_id")
        val voterId: String,
        @SerialName("vote_for")
        val voteFor: Boolean,
    )

    @Serializable
    private data class ForumVoteRecord(
        @SerialName("voter_id")
        val voterId: String,
        @SerialName("vote_for")
        val voteFor: Boolean,
    )
}
