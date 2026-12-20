package com.groovycow.misionessecundarias.ui.settings

import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.model.AuthException
import com.groovycow.misionessecundarias.domain.usecase.DeactivateAccountUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeactivateAccountValidationException
import com.groovycow.misionessecundarias.domain.validation.FieldError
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

class DeactivateAccountViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val deactivateAccount = mockk<DeactivateAccountUseCase>()
    private val viewModel = DeactivateAccountViewModel(deactivateAccount)

    @Test
    fun openShowsTheDialogAndCancelClosesItWithoutCallingTheBackend() {
        viewModel.open()
        viewModel.onPasswordChange("Actual123")
        assertTrue(viewModel.uiState.value.isDialogVisible)

        viewModel.dismiss()

        assertFalse(viewModel.uiState.value.isDialogVisible)
        assertEquals("", viewModel.uiState.value.password)
        coVerify(exactly = 0) { deactivateAccount(any()) }
    }

    @Test
    fun confirmIsDisabledUntilThePasswordIsTyped() {
        viewModel.open()
        assertFalse(viewModel.uiState.value.canConfirm)

        viewModel.onPasswordChange("a")

        assertTrue(viewModel.uiState.value.canConfirm)
    }

    @Test
    fun emptyPasswordShowsRequiredWithoutCallingTheBackend() {
        coEvery { deactivateAccount("") } returns Result.failure(DeactivateAccountValidationException(FieldError.Required))
        viewModel.open()

        viewModel.confirm()

        assertEquals("Este campo es obligatorio", viewModel.uiState.value.passwordError)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun incorrectPasswordIsShownUnderTheFieldAndKeepsTheDialog() {
        coEvery { deactivateAccount(any()) } returns Result.failure(AuthException(AuthError.IncorrectCurrentPassword))
        viewModel.open()
        viewModel.onPasswordChange("Otra12345")

        viewModel.confirm()

        assertEquals("La contraseña actual es incorrecta", viewModel.uiState.value.passwordError)
        assertTrue(viewModel.uiState.value.isDialogVisible)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun successEmitsDeactivatedOnceAndClosesTheDialog() =
        runTest {
            coEvery { deactivateAccount("Actual123") } returns Result.success(Unit)
            viewModel.open()
            viewModel.onPasswordChange("Actual123")
            val event = async(start = CoroutineStart.UNDISPATCHED) { viewModel.events.first() }

            viewModel.confirm()

            assertEquals(DeactivateAccountEvent.Deactivated, event.await())
            assertFalse(viewModel.uiState.value.isDialogVisible)
            assertEquals("", viewModel.uiState.value.password)
            assertTrue(viewModel.events.replayCache.isEmpty())
        }

    @Test
    fun secondTapWhileLoadingIsIgnored() {
        val gate = CompletableDeferred<Result<Unit>>()
        coEvery { deactivateAccount(any()) } coAnswers { gate.await() }
        viewModel.open()
        viewModel.onPasswordChange("Actual123")

        viewModel.confirm()
        viewModel.confirm()

        assertTrue(viewModel.uiState.value.isLoading)
        coVerify(exactly = 1) { deactivateAccount(any()) }
        gate.complete(Result.success(Unit))
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun noConnectionShowsTheMessageAndKeepsTheSession() {
        coEvery { deactivateAccount(any()) } returns Result.failure(IOException("sin red"))
        viewModel.open()
        viewModel.onPasswordChange("Actual123")

        viewModel.confirm()

        assertEquals("Sin conexión. Intenta de nuevo", viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.isDialogVisible)
        assertTrue(viewModel.events.replayCache.isEmpty())
    }

    @Test
    fun authNoConnectionShowsTheNoConnectionMessage() {
        coEvery { deactivateAccount(any()) } returns Result.failure(AuthException(AuthError.NoConnection))
        viewModel.open()
        viewModel.onPasswordChange("Actual123")

        viewModel.confirm()

        assertEquals("Sin conexión. Intenta de nuevo", viewModel.uiState.value.error)
    }

    @Test
    fun businessMessageFromTheServerIsShown() {
        val message = "No puedes desactivar tu cuenta mientras tengas misiones en progreso"
        coEvery { deactivateAccount(any()) } returns Result.failure(IllegalStateException(message))
        viewModel.open()
        viewModel.onPasswordChange("Actual123")

        viewModel.confirm()

        assertEquals(message, viewModel.uiState.value.error)
    }

    @Test
    fun unexpectedErrorShowsTheGenericMessage() {
        coEvery { deactivateAccount(any()) } returns Result.failure(RuntimeException("boom https://x"))
        viewModel.open()
        viewModel.onPasswordChange("Actual123")

        viewModel.confirm()

        assertEquals("No fue posible desactivar la cuenta. Intenta de nuevo.", viewModel.uiState.value.error)
    }

    @Test
    fun editingThePasswordClearsPreviousErrors() {
        coEvery { deactivateAccount(any()) } returns Result.failure(AuthException(AuthError.IncorrectCurrentPassword))
        viewModel.open()
        viewModel.onPasswordChange("Otra12345")
        viewModel.confirm()

        viewModel.onPasswordChange("Otra123456")

        assertNull(viewModel.uiState.value.passwordError)
        assertNull(viewModel.uiState.value.error)
    }
}
