package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import com.groovycow.misionessecundarias.domain.usecase.CastSurrenderVoteUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetSurrenderRequestUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Pruebas de HU-063: voto del solucionador en la rendición anticipada. */
class SurrenderVoteViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<SurrenderRepository>()
    private val open = SurrenderRequest("r1", SurrenderStatus.OPEN)
    private val voted = open.copy(approvals = 1, myVote = true)

    private fun viewModel() = SurrenderVoteViewModel(GetSurrenderRequestUseCase(repository), CastSurrenderVoteUseCase(repository))

    private fun SurrenderVoteViewModel.state(missionId: String = "m1") = uiState.value.getValue(missionId)

    @Test
    fun anOpenRequestPopsUpUntilItIsPostponed() {
        coEvery { repository.getLatest("m1") } returns open
        val viewModel = viewModel()

        viewModel.load("m1")
        assertEquals(true, viewModel.state().showsPopup)

        viewModel.postpone("m1")
        viewModel.load("m1")

        assertEquals(false, viewModel.state().showsPopup)
        assertEquals(true, viewModel.state().request?.canVote)
    }

    @Test
    fun aNewRequestPopsUpEvenIfThePreviousOneWasPostponed() {
        coEvery { repository.getLatest("m1") } returns open andThen SurrenderRequest("r2", SurrenderStatus.OPEN)
        val viewModel = viewModel()
        viewModel.load("m1")
        viewModel.postpone("m1")

        viewModel.load("m1")

        assertEquals(true, viewModel.state().showsPopup)
    }

    @Test
    fun votingSendsTheChoiceAndClosesThePopup() {
        coEvery { repository.getLatest("m1") } returns open andThen voted
        coEvery { repository.vote("r1", true) } returns Unit
        val viewModel = viewModel()
        viewModel.load("m1")

        viewModel.vote("m1", approves = true)

        assertEquals(voted, viewModel.state().request)
        assertEquals(false, viewModel.state().showsPopup)
        assertNull(viewModel.state().error)
    }

    @Test
    fun aSolverVotesOnlyOnce() {
        coEvery { repository.getLatest("m1") } returns voted
        val viewModel = viewModel()
        viewModel.load("m1")

        viewModel.vote("m1", approves = false)

        coVerify(exactly = 0) { repository.vote(any(), any()) }
    }

    @Test
    fun aFailedVoteShowsAnErrorAndAllowsRetrying() {
        coEvery { repository.getLatest("m1") } returns open
        coEvery { repository.vote("r1", false) } throws IllegalStateException("sin red")
        val viewModel = viewModel()
        viewModel.load("m1")

        viewModel.vote("m1", approves = false)

        assertNotNull(viewModel.state().error)
        assertEquals(false, viewModel.state().isSending)
        assertEquals(true, viewModel.state().request?.canVote)
    }

    @Test
    fun eachMissionKeepsItsOwnState() {
        coEvery { repository.getLatest("m1") } returns open
        coEvery { repository.getLatest("m2") } returns null
        val viewModel = viewModel()

        viewModel.load("m1")
        viewModel.load("m2")

        assertEquals(open, viewModel.state("m1").request)
        assertNull(viewModel.state("m2").request)
    }
}
