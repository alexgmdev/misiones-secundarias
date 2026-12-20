package com.groovycow.misionessecundarias.ui.missions.rating

import com.groovycow.misionessecundarias.domain.model.PublisherReputation
import com.groovycow.misionessecundarias.domain.repository.RatingRepository
import com.groovycow.misionessecundarias.domain.usecase.GetPublisherReputationUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ReputationBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun publisherSwitchDoesNotKeepPreviousReputationOnFailure() {
        val repo = mockk<RatingRepository>()
        val vm = PublisherReputationViewModel(GetPublisherReputationUseCase(repo))
        val gate = CompletableDeferred<PublisherReputation>()
        coEvery { repo.getPublisherReputation("p") } coAnswers { gate.await() }
        coEvery { repo.getPublisherReputation("q") } throws IOException()
        vm.load(" ")
        coVerify(exactly = 0) { repo.getPublisherReputation(any()) }
        vm.load("p")
        assertTrue(vm.uiState.value.isLoading)
        val reputation = PublisherReputation(4.5, 2)
        gate.complete(reputation)
        assertEquals(reputation, vm.uiState.value.reputation)
        vm.load("q")
        assertEquals(PublisherReputationUiState(), vm.uiState.value)
    }
}
