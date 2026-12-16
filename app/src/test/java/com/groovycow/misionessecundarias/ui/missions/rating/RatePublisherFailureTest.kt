package com.groovycow.misionessecundarias.ui.missions.rating

import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.domain.model.PublisherRating
import com.groovycow.misionessecundarias.domain.usecase.RatePublisherUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class RatePublisherFailureTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val rate = mockk<RatePublisherUseCase>()
    private val vm = RatePublisherViewModel(rate)

    @Test
    fun submissionFreezesStarsUntilDismissed() {
        val gate = CompletableDeferred<Result<PublisherRating>>()
        coEvery { rate("m", 4) } coAnswers { gate.await() }
        vm.submit()
        vm.open("m")
        vm.selectStars(4)
        vm.submit()
        vm.submit()
        vm.selectStars(1)
        assertEquals(4, vm.uiState.value.stars)
        gate.complete(Result.success(PublisherRating("r", "m", "u", "p", 4)))
        vm.submit()
        vm.selectStars(2)
        assertTrue(vm.uiState.value.isCompleted)
        assertEquals(4, vm.uiState.value.stars)
        vm.dismiss()
        assertEquals(RatePublisherUiState(), vm.uiState.value)
        coVerify(exactly = 1) { rate(any(), any()) }
    }

    @Test
    fun submissionFailureDistinguishesSessionNetworkAndServer() {
        vm.open("m")
        val errors =
            listOf(
                MissionSessionRequiredException() to "iniciar sesión",
                IllegalStateException(IOException()) to "Sin conexión",
                IllegalStateException() to "Ocurrió un error",
            )
        errors.forEach { (failure, text) ->
            coEvery { rate("m", 5) } returns Result.failure(failure)
            vm.submit()
            assertTrue(vm.uiState.value.isError)
            assertFalse(vm.uiState.value.isSubmitting)
            assertTrue(vm.uiState.value.message.orEmpty().contains(text))
        }
    }
}
