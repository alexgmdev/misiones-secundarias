package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.model.AuthException
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import com.groovycow.misionessecundarias.domain.repository.AuthRepository
import com.groovycow.misionessecundarias.domain.repository.ProfileRepository
import com.groovycow.misionessecundarias.domain.validation.FieldError
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class DeactivateAccountUseCaseTest {
    private val auth = mockk<AuthRepository>()
    private val profile = mockk<ProfileRepository>()
    private val account = mockk<AccountAccessRepository>()
    private val useCase = DeactivateAccountUseCase(auth, profile, account)

    private fun stubHappyPath() {
        every { auth.currentUserEmail() } returns "ana@correo.com"
        coEvery { auth.signIn(any(), any()) } returns Unit
        coEvery { profile.deleteMyPhoto() } returns Unit
        coEvery { account.deactivateMyAccount() } returns Unit
        coEvery { auth.signOut() } returns Unit
    }

    private fun verifyNoBackendCalls() {
        coVerify(exactly = 0) { auth.signIn(any(), any()) }
        coVerify(exactly = 0) { profile.deleteMyPhoto() }
        coVerify(exactly = 0) { account.deactivateMyAccount() }
        coVerify(exactly = 0) { auth.signOut() }
    }

    @Test
    fun emptyPasswordFailsWithRequiredAndDoesNotCallTheBackend() =
        runTest {
            val result = useCase("")

            val error = result.exceptionOrNull() as DeactivateAccountValidationException
            assertEquals(FieldError.Required, error.error)
            verifyNoBackendCalls()
        }

    @Test
    fun incorrectPasswordFailsWithoutCallingTheRpc() =
        runTest {
            every { auth.currentUserEmail() } returns "ana@correo.com"
            coEvery { auth.signIn(any(), any()) } throws AuthException(AuthError.InvalidCredentials)

            val result = useCase("Otra12345")

            assertEquals(AuthError.IncorrectCurrentPassword, (result.exceptionOrNull() as AuthException).error)
            coVerify(exactly = 0) { profile.deleteMyPhoto() }
            coVerify(exactly = 0) { account.deactivateMyAccount() }
            coVerify(exactly = 0) { auth.signOut() }
        }

    @Test
    fun noConnectionOnReauthenticationIsReported() =
        runTest {
            every { auth.currentUserEmail() } returns "ana@correo.com"
            coEvery { auth.signIn(any(), any()) } throws AuthException(AuthError.NoConnection)

            val result = useCase("Actual123")

            assertEquals(AuthError.NoConnection, (result.exceptionOrNull() as AuthException).error)
            coVerify(exactly = 0) { account.deactivateMyAccount() }
        }

    @Test
    fun missingEmailFailsWithServerErrorWithoutRpc() =
        runTest {
            every { auth.currentUserEmail() } returns null

            val result = useCase("Actual123")

            assertEquals(AuthError.ServerError, (result.exceptionOrNull() as AuthException).error)
            coVerify(exactly = 0) { account.deactivateMyAccount() }
        }

    @Test
    fun successRunsReauthDeletePhotoRpcAndSignOutInOrder() =
        runTest {
            stubHappyPath()

            val result = useCase("Actual123")

            assertTrue(result.isSuccess)
            coVerifyOrder {
                auth.signIn("ana@correo.com", "Actual123")
                profile.deleteMyPhoto()
                account.deactivateMyAccount()
                auth.signOut()
            }
        }

    @Test
    fun photoDeletionFailureIsIgnored() =
        runTest {
            stubHappyPath()
            coEvery { profile.deleteMyPhoto() } throws IOException("sin red")

            val result = useCase("Actual123")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { account.deactivateMyAccount() }
            coVerify(exactly = 1) { auth.signOut() }
        }

    @Test
    fun activeMissionBlockKeepsTheSessionAndPropagatesTheMessage() =
        runTest {
            stubHappyPath()
            val message = "No puedes desactivar tu cuenta mientras tengas misiones en progreso"
            coEvery { account.deactivateMyAccount() } throws IllegalStateException(message)

            val result = useCase("Actual123")

            assertEquals(message, result.exceptionOrNull()?.message)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            coVerify(exactly = 0) { auth.signOut() }
        }

    @Test
    fun networkFailureOnRpcKeepsTheSession() =
        runTest {
            stubHappyPath()
            coEvery { account.deactivateMyAccount() } throws IOException("sin red")

            val result = useCase("Actual123")

            assertTrue(result.exceptionOrNull() is IOException)
            coVerify(exactly = 0) { auth.signOut() }
        }

    @Test
    fun signOutFailureAfterDeactivationStillSucceeds() =
        runTest {
            stubHappyPath()
            coEvery { auth.signOut() } throws IOException("sin red")

            assertTrue(useCase("Actual123").isSuccess)
        }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellationFromTheRpc() =
        runTest {
            stubHappyPath()
            coEvery { account.deactivateMyAccount() } throws CancellationException("cancelado")

            useCase("Actual123")
        }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellationFromPhotoDeletion() =
        runTest {
            stubHappyPath()
            coEvery { profile.deleteMyPhoto() } throws CancellationException("cancelado")

            useCase("Actual123")
        }
}
