package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MyAppeal
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import com.groovycow.misionessecundarias.domain.repository.AppealRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de los casos de uso de apelaciones (HU-102, 107, 112 y 113). */
class AppealUseCasesTest {
    private val appeals = mockk<AppealRepository>(relaxUnitFun = true)
    private val access = mockk<AccountAccessRepository>(relaxUnitFun = true)

    @Test
    fun approveResolvesWithoutResponse() =
        runTest {
            val result = ResolveAppealUseCase(appeals)("a1", approve = true, response = "  ")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { appeals.resolve("a1", true, null) }
        }

    @Test
    fun rejectSendsTheTrimmedResponse() =
        runTest {
            val result = ResolveAppealUseCase(appeals)("a1", approve = false, response = "  Se confirma la falta.  ")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { appeals.resolve("a1", false, "Se confirma la falta.") }
        }

    @Test
    fun rejectWithShortResponseFailsWithoutCallingTheServer() =
        runTest {
            val result = ResolveAppealUseCase(appeals)("a1", approve = false, response = "No")

            assertEquals("La respuesta debe tener entre 10 y 500 caracteres.", result.exceptionOrNull()?.message)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            coVerify(exactly = 0) { appeals.resolve(any(), any(), any()) }
        }

    @Test
    fun listFailureIsReturnedAsFailure() =
        runTest {
            coEvery { appeals.getAppeals() } throws IllegalStateException("Sin acceso")

            assertTrue(GetAccountAppealsUseCase(appeals)().isFailure)
        }

    @Test
    fun myAppealIsNullWhenThereIsNone() =
        runTest {
            coEvery { access.getMyAppeal() } returns null

            assertNull(GetMyAppealUseCase(access)().getOrThrow())
        }

    @Test
    fun myAppealReturnsTheCurrentCase() =
        runTest {
            val appeal = MyAppeal(status = "Rechazada", reason = "Mi descargo", response = "Se confirma la falta.")
            coEvery { access.getMyAppeal() } returns appeal

            assertEquals(appeal, GetMyAppealUseCase(access)().getOrThrow())
        }

    @Test
    fun shortAppealFailsWithAMessageForTheUser() =
        runTest {
            val result = SubmitAccountAppealUseCase(access)("corto")

            assertTrue(result.exceptionOrNull() is IllegalStateException)
            coVerify(exactly = 0) { access.submitAppeal(any()) }
        }
}
