package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.usecase.SignOutUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModeratorSignOutViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val signOutUseCase = mockk<SignOutUseCase>()

    @Test
    fun requestSignOutShowsConfirmation() {
        val viewModel = ModeratorSignOutViewModel(signOutUseCase)

        viewModel.requestSignOut()

        assertTrue(viewModel.uiState.value.showConfirm)
    }

    @Test
    fun dismissHidesConfirmationWithoutSigningOut() {
        val viewModel = ModeratorSignOutViewModel(signOutUseCase)
        viewModel.requestSignOut()

        viewModel.dismiss()

        assertFalse(viewModel.uiState.value.showConfirm)
        coVerify(exactly = 0) { signOutUseCase() }
    }

    @Test
    fun confirmSuccessEmitsSignedOut() =
        runTest {
            coEvery { signOutUseCase() } returns Result.success(Unit)
            val viewModel = ModeratorSignOutViewModel(signOutUseCase)
            val event = async(start = CoroutineStart.UNDISPATCHED) { viewModel.events.first() }
            viewModel.requestSignOut()

            viewModel.confirm()

            assertEquals(ModeratorSignOutEvent.SignedOut, event.await())
            assertFalse(viewModel.uiState.value.showConfirm)
            assertFalse(viewModel.uiState.value.isSigningOut)
            coVerify(exactly = 1) { signOutUseCase() }
        }

    @Test
    fun confirmFailureShowsErrorAndStays() {
        coEvery { signOutUseCase() } returns Result.failure(IllegalStateException("falló"))
        val viewModel = ModeratorSignOutViewModel(signOutUseCase)
        viewModel.requestSignOut()

        viewModel.confirm()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSigningOut)
        assertFalse(viewModel.uiState.value.showConfirm)
        viewModel.dismissError()
        assertNull(viewModel.uiState.value.error)
    }
}
