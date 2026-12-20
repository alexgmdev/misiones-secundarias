package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AccountStatus
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class GetAccountStatusUseCaseTest {
    private val repository = mockk<AccountAccessRepository>()

    private fun statusOf(remote: String): Result<AccountStatus> {
        coEvery { repository.getMyAccountStatus() } returns remote
        return kotlinx.coroutines.runBlocking { GetAccountStatusUseCase(repository)() }
    }

    @Test
    fun mapsRemoteValuesToTheEnum() {
        assertEquals(AccountStatus.ACTIVE, statusOf("Activa").getOrThrow())
        assertEquals(AccountStatus.SUSPENDED, statusOf("Suspendida").getOrThrow())
        assertEquals(AccountStatus.DEACTIVATED, statusOf("Desactivada").getOrThrow())
    }

    @Test
    fun unknownValueIsActive() {
        assertEquals(AccountStatus.ACTIVE, statusOf("Rara").getOrThrow())
    }

    @Test
    fun repositoryFailureIsReturnedAsFailure() =
        runTest {
            coEvery { repository.getMyAccountStatus() } throws IOException("sin red")

            assertTrue(GetAccountStatusUseCase(repository)().exceptionOrNull() is IOException)
        }

    @Test(expected = CancellationException::class)
    fun rethrowsCancellation() =
        runTest {
            coEvery { repository.getMyAccountStatus() } throws CancellationException("cancelado")

            GetAccountStatusUseCase(repository)()
        }
}

/** No regresión: [GetMyAccountStatusUseCase] conserva su contrato `Boolean` (true solo para suspendida). */
class GetMyAccountStatusUseCaseRegressionTest {
    private val repository = mockk<AccountAccessRepository>()

    private fun suspendedFor(remote: String): Boolean {
        coEvery { repository.getMyAccountStatus() } returns remote
        return kotlinx.coroutines.runBlocking { GetMyAccountStatusUseCase(repository)().getOrThrow() }
    }

    @Test
    fun suspendedIsTrue() = assertEquals(true, suspendedFor("Suspendida"))

    @Test
    fun suspendedIgnoresCase() = assertEquals(true, suspendedFor("suspendida"))

    @Test
    fun activeIsFalse() = assertEquals(false, suspendedFor("Activa"))

    @Test
    fun deactivatedIsFalse() = assertEquals(false, suspendedFor("Desactivada"))

    @Test
    fun failureIsPropagated() =
        runTest {
            coEvery { repository.getMyAccountStatus() } throws IOException("sin red")

            assertTrue(GetMyAccountStatusUseCase(repository)().isFailure)
        }
}
