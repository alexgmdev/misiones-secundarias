package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.domain.usecase.AbandonMissionUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class AbandonMissionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val abandonMission = mockk<AbandonMissionUseCase>()

    private fun viewModel() = AbandonMissionViewModel(abandonMission)

    @Test
    fun requestShowsConfirmationForThatApplication() {
        val vm = viewModel()

        vm.request("app-1")

        assertEquals("app-1", vm.uiState.value.pendingApplicationId)
    }

    @Test
    fun dismissClosesDialogWithoutCallingUseCase() {
        val vm = viewModel()
        vm.request("app-1")

        vm.dismiss()

        assertNull(vm.uiState.value.pendingApplicationId)
        coVerify(exactly = 0) { abandonMission(any()) }
    }

    @Test
    fun confirmCallsUseCaseOnceAndEmitsLeft() =
        runTest {
            coEvery { abandonMission("app-1") } returns Result.success(Unit)
            val vm = viewModel()
            val event = async(start = CoroutineStart.UNDISPATCHED) { vm.events.first() }
            vm.request("app-1")

            vm.confirm()

            assertEquals(AbandonMissionEvent.Left("Abandonaste la misión"), event.await())
            assertFalse(vm.uiState.value.isAbandoning)
            coVerify(exactly = 1) { abandonMission("app-1") }
        }

    @Test
    fun confirmWithoutRequestDoesNothing() {
        val vm = viewModel()

        vm.confirm()

        coVerify(exactly = 0) { abandonMission(any()) }
    }

    @Test
    fun secondConfirmWhileInFlightIsIgnored() =
        runTest {
            val gate = CompletableDeferred<Result<Unit>>()
            coEvery { abandonMission(any()) } coAnswers { gate.await() }
            val vm = viewModel()
            vm.request("app-1")

            vm.confirm()
            assertTrue(vm.uiState.value.isAbandoning)
            vm.confirm()
            gate.complete(Result.success(Unit))

            coVerify(exactly = 1) { abandonMission(any()) }
        }

    @Test
    fun networkErrorShowsNoConnectionWithoutEvent() {
        coEvery { abandonMission(any()) } returns Result.failure(IOException("red"))
        val vm = viewModel()
        vm.request("app-1")

        vm.confirm()

        val state = vm.uiState.value
        assertEquals("Sin conexión. Intenta de nuevo", state.error)
        assertFalse(state.isAbandoning)
        assertNull(state.pendingApplicationId)
    }

    @Test
    fun businessErrorShowsServerMessage() {
        coEvery { abandonMission(any()) } returns
            Result.failure(IllegalStateException("Solo puedes abandonar una misión en progreso"))
        val vm = viewModel()
        vm.request("app-1")

        vm.confirm()

        assertEquals("Solo puedes abandonar una misión en progreso", vm.uiState.value.error)
    }

    @Test
    fun unexpectedErrorShowsGenericMessage() {
        coEvery { abandonMission(any()) } returns Result.failure(RuntimeException("boom https://x"))
        val vm = viewModel()
        vm.request("app-1")

        vm.confirm()

        assertEquals("No fue posible abandonar la misión. Intenta de nuevo.", vm.uiState.value.error)
    }

    @Test
    fun dismissErrorClearsIt() {
        coEvery { abandonMission(any()) } returns Result.failure(IOException("red"))
        val vm = viewModel()
        vm.request("app-1")
        vm.confirm()

        vm.dismissError()

        assertNull(vm.uiState.value.error)
    }
}
