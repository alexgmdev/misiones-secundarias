package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.CastForumVote
import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.CreateForumQuestion
import com.groovycow.misionessecundarias.domain.model.CreateForumReply
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionForumQuestion
import com.groovycow.misionessecundarias.domain.model.MissionForumReply
import com.groovycow.misionessecundarias.domain.repository.MissionForumProposalRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumRepository
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumProposalUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumQuestionUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumReplyUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumProposalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumQuestionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumRepliesUseCase
import com.groovycow.misionessecundarias.domain.usecase.VoteOnMissionForumProposalUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ForumBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val questions = mockk<MissionForumRepository>()
    private val replies = mockk<MissionForumReplyRepository>()
    private val proposals = mockk<MissionForumProposalRepository>()
    private val forum = MissionForumViewModel(GetMissionForumQuestionsUseCase(questions), CreateMissionForumQuestionUseCase(questions))
    private val thread = MissionForumThreadViewModel(GetMissionForumRepliesUseCase(replies), CreateMissionForumReplyUseCase(replies))
    private val polls =
        MissionForumProposalViewModel(
            GetMissionForumProposalsUseCase(proposals),
            CreateMissionForumProposalUseCase(proposals),
            VoteOnMissionForumProposalUseCase(proposals),
        )
    private val draft = CreateForumProposal("m", "Lugar", "Parque o plaza", "Parque", "Plaza")
    private val proposal = MissionForumProposal("p", "m", "u", "Lugar", "Parque o plaza", "Parque", "Plaza", "2026")

    @Test
    fun questionsAreTrimmedAndInsertedBeforeExistingOnes() {
        val row = MissionForumQuestion("q", "m", "u", "Lugar", "Dónde será", "1", "1")
        coEvery { questions.getQuestions("m") } returns listOf(row)
        coEvery { questions.createQuestion(CreateForumQuestion("m", "Lugar", "Dónde será")) } returns row.copy(id = "n")
        forum.loadQuestions("m")
        forum.publishQuestion("m", " Lugar ", " Dónde será ")
        assertEquals(listOf("n", "q"), forum.uiState.value.questions.map { it.id })
        assertNotNull(forum.uiState.value.successMessage)
        forum.clearMessages()
        assertNull(forum.uiState.value.successMessage)
    }

    @Test
    fun invalidQuestionsDoNotReachRepository() {
        forum.loadQuestions(" ")
        assertNotNull(forum.uiState.value.error)
        forum.publishQuestion("", "Lugar", "Dónde será")
        assertNotNull(forum.uiState.value.error)
        listOf("abcd", "a".repeat(121)).forEach {
            forum.publishQuestion("m", it, "Dónde será")
            assertNotNull(forum.uiState.value.error)
        }
        listOf("corto", "a".repeat(2001)).forEach {
            forum.publishQuestion("m", "Lugar", it)
            assertNotNull(forum.uiState.value.error)
        }
        assertFalse(forum.uiState.value.isCreating)
        coVerify(exactly = 0) { questions.createQuestion(any()) }
    }

    @Test
    fun threadAppendsOnlySavedReplies() {
        val row = MissionForumReply("r", "q", "u", "Hola", "1")
        coEvery { replies.getReplies("q") } returns listOf(row)
        coEvery { replies.createReply(CreateForumReply("q", "Sí")) } returns row.copy(id = "two", content = "Sí")
        thread.loadReplies("q")
        thread.publishReply("q", " Sí ")
        assertEquals(listOf("Hola", "Sí"), thread.uiState.value.replies.map { it.content })
        assertFalse(thread.uiState.value.isSending)
        assertNotNull(thread.uiState.value.successMessage)
    }

    @Test
    fun invalidRepliesOrThreadIdsAreRejected() {
        thread.loadReplies("")
        assertNotNull(thread.uiState.value.error)
        thread.publishReply("", "Hola")
        assertNotNull(thread.uiState.value.error)
        listOf(" ", "a".repeat(2001)).forEach {
            thread.publishReply("q", it)
            assertNotNull(thread.uiState.value.error)
        }
        coVerify(exactly = 0) { replies.createReply(any()) }
    }

    @Test
    fun invalidPollsDoNotPersist() {
        polls.loadProposals("")
        assertNotNull(polls.uiState.value.error)
        listOf(
            draft.copy(missionId = ""),
            draft.copy(title = "abc"),
            draft.copy(title = "a".repeat(121)),
            draft.copy(description = "abc"),
            draft.copy(description = "a".repeat(1001)),
            draft.copy(optionFor = " "),
            draft.copy(optionAgainst = " "),
            draft.copy(optionFor = "a".repeat(81)),
            draft.copy(optionAgainst = "a".repeat(81)),
            draft.copy(optionAgainst = " PARQUE "),
        ).forEach {
            polls.publishProposal(it)
            assertNotNull(polls.uiState.value.error)
            assertFalse(polls.uiState.value.isCreating)
        }
        coVerify(exactly = 0) { proposals.createProposal(any()) }
    }

    @Test
    fun votingOnlyChangesTargetAndUpdatesBothCounters() {
        coEvery { proposals.getProposals("m") } returns listOf(proposal)
        coEvery { proposals.createProposal(draft) } returns proposal.copy(id = "new")
        coEvery { proposals.getMyVote(any()) } returns null
        coEvery { proposals.vote(any()) } returns Unit
        polls.loadProposals("m")
        polls.publishProposal(draft.copy(title = " Lugar "))
        polls.vote("p", false)
        polls.vote("new", true)
        val state = polls.uiState.value
        assertEquals(listOf("new", "p"), state.proposals.map { it.id })
        assertEquals(listOf(true, false), state.proposals.map { it.myVote })
        assertEquals(listOf(1, 0), state.proposals.map { it.votesFor })
        assertEquals(listOf(0, 1), state.proposals.map { it.votesAgainst })
        assertNull(state.votingProposalId)
        coVerify(exactly = 1) { proposals.vote(CastForumVote("p", false)) }
    }

    @Test
    fun existingNegativeVoteStillPreventsSecondVote() {
        coEvery { proposals.getMyVote("p") } returns false
        polls.vote("", true)
        assertNotNull(polls.uiState.value.error)
        polls.vote("p", true)
        assertEquals("Ya has votado en esta propuesta.", polls.uiState.value.error)
        assertNull(polls.uiState.value.votingProposalId)
        coVerify(exactly = 0) { proposals.vote(any()) }
    }

    @Test
    fun failuresWithoutMessageExposeFallbacksAndReleaseLoadingStates() {
        coEvery { questions.getQuestions(any()) } throws IOException()
        coEvery { questions.createQuestion(any()) } throws IOException()
        coEvery { replies.getReplies(any()) } throws IOException()
        coEvery { replies.createReply(any()) } throws IOException()
        coEvery { proposals.getProposals(any()) } throws IOException()
        coEvery { proposals.createProposal(any()) } throws IOException()
        coEvery { proposals.getMyVote(any()) } throws IOException()
        forum.loadQuestions("m")
        assertFalse(forum.uiState.value.isLoading)
        assertEquals("No fue posible cargar las preguntas.", forum.uiState.value.error)
        forum.publishQuestion("m", "Lugar", "Dónde será")
        assertEquals("No fue posible publicar la pregunta.", forum.uiState.value.error)
        thread.loadReplies("q")
        assertFalse(thread.uiState.value.isLoading)
        assertEquals("No fue posible cargar las respuestas.", thread.uiState.value.error)
        thread.publishReply("q", "Hola")
        assertEquals("No fue posible publicar la respuesta.", thread.uiState.value.error)
        polls.loadProposals("m")
        assertFalse(polls.uiState.value.isLoading)
        assertEquals("No fue posible cargar las propuestas.", polls.uiState.value.error)
        polls.publishProposal(draft)
        assertEquals("No fue posible publicar la propuesta.", polls.uiState.value.error)
        polls.vote("p", false)
        assertEquals("No fue posible registrar el voto.", polls.uiState.value.error)
        assertNull(polls.uiState.value.votingProposalId)
    }
}
