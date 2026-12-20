package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumContractTest {
    @Test
    fun questionsOrderedByMostRecentInteractionAndCreatedBySession() =
        repositoryTest { client ->
            val repo = MissionForumRepositoryImpl(client)
            val row = """{"id":"q","mission_id":"m","author_id":"owner","title":"Lugar","content":"Dónde"
                       ,"created_at":"1","last_interaction_at":"1"}"""
            val newer = row.replace("\"q\"", "\"n\"").replace("at\":\"1", "at\":\"2")
            reply("[$row,$newer]", "[$row]")
            assertEquals(listOf("n", "q"), repo.getQuestions("m").map { it.id })
            checkRequest("GET", "mission_forum_questions", "mission_id" to "eq.m")
            assertEquals("q", repo.createQuestion(CreateForumQuestion("m", " Lugar ", " Dónde ")).id)
            val fields = body().jsonArray.single().jsonObject
            assertEquals("owner", fields.getValue("author_id").jsonPrimitive.content)
            assertEquals("Lugar", fields.getValue("title").jsonPrimitive.content)
        }

    @Test
    fun threadRepliesAreChronologicalAndTrimContent() =
        repositoryTest { client ->
            val repo = MissionForumReplyRepositoryImpl(client)
            val row = """{"id":"a","question_id":"q","author_id":"owner","content":"Aquí","created_at":"1"}"""
            val newer = row.replace("\"a\"", "\"b\"").replace("\"1\"", "\"2\"")
            reply("[$newer,$row]", "[$row]")
            assertEquals(listOf("a", "b"), repo.getReplies("q").map { it.id })
            checkRequest("GET", "mission_forum_replies", "question_id" to "eq.q")
            assertEquals("a", repo.createReply(CreateForumReply("q", " Aquí ")).id)
            assertEquals("Aquí", body().jsonArray.single().jsonObject.getValue("content").jsonPrimitive.content)
        }

    @Test
    fun proposalVotesCountBothSidesAndIdentifyCurrentUser() =
        repositoryTest { client ->
            val repo = MissionForumProposalRepositoryImpl(client)
            val votes = """[{"voter_id":"other","vote_for":true},{"voter_id":"owner","vote_for":false}]"""
            reply("[$proposal]", votes, "[]")
            val poll = repo.getProposals("m").single()
            assertEquals(1, poll.votesFor)
            assertEquals(1, poll.votesAgainst)
            assertEquals(false, poll.myVote)
            assertNull(repo.getMyVote("other"))
            checkRequest("GET", "mission_forum_votes", "proposal_id" to "eq.other", "voter_id" to "eq.owner")
        }

    @Test
    fun proposalAndVoteUseSignedInAuthor() =
        repositoryTest { client ->
            val repo = MissionForumProposalRepositoryImpl(client)
            reply("[$proposal]", "")
            val poll = repo.createProposal(CreateForumProposal("m", " Plan ", " Texto ", " Sí ", " No "))
            val fields = body().jsonArray.single().jsonObject
            assertEquals("owner", fields.getValue("author_id").jsonPrimitive.content)
            assertEquals("Sí", fields.getValue("option_for").jsonPrimitive.content)
            repo.vote(CastForumVote(poll.id, false))
            checkRequest("POST", "mission_forum_votes")
            assertEquals("owner", body().jsonArray.single().jsonObject.getValue("voter_id").jsonPrimitive.content)
        }

    @Test
    fun anonymousForumMutationsAreStoppedBeforePosting() =
        repositoryTest(user = null) { client ->
            val repo = MissionForumProposalRepositoryImpl(client)
            assertTrue(runCatching { repo.vote(CastForumVote("p", true)) }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.getMyVote("p") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.getProposals("m") }.exceptionOrNull() is IllegalStateException)
            val post = runCatching { repo.createProposal(CreateForumProposal("m", "Plan", "Texto", "Sí", "No")) }
            assertTrue(post.exceptionOrNull() is IllegalStateException)
            val question = runCatching { MissionForumRepositoryImpl(client).createQuestion(CreateForumQuestion("m", "Lugar", "Dónde")) }
            val answer = runCatching { MissionForumReplyRepositoryImpl(client).createReply(CreateForumReply("q", "Aquí")) }
            assertTrue(question.exceptionOrNull() is IllegalStateException)
            assertTrue(answer.exceptionOrNull() is IllegalStateException)
            assertTrue(requests.isEmpty())
        }

    private val proposal =
        """{"id":"p","mission_id":"m","author_id":"owner","title":"Plan","description":"Texto",
           "option_for":"Sí","option_against":"No","created_at":"2026"}"""
}
