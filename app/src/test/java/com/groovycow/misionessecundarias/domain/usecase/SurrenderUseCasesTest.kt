package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.model.SurrenderStatus
import com.groovycow.misionessecundarias.domain.model.requiredApprovals
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de HU-062 y HU-063: solicitud de rendición anticipada. */
class SurrenderUseCasesTest {
    private val repository = mockk<SurrenderRepository>()

    @Test
    fun atLeastSeventyPercentOfTheGroupMustApprove() {
        val expected = mapOf(0 to 0, 1 to 1, 2 to 2, 3 to 3, 4 to 3, 7 to 5, 10 to 7)

        expected.forEach { (solvers, approvals) -> assertEquals("$solvers", approvals, requiredApprovals(solvers)) }
    }

    @Test
    fun statusesMapToDatabaseValuesAndBack() {
        assertEquals("abierta", SurrenderStatus.OPEN.databaseValue)
        SurrenderStatus.entries.forEach { assertEquals(it, SurrenderStatus.fromDatabaseValue(it.databaseValue)) }
        assertNull(SurrenderStatus.fromDatabaseValue("otro"))
    }

    @Test
    fun theLatestRequestComesFromTheRepository() =
        runTest {
            val request = SurrenderRequest("r1", SurrenderStatus.OPEN)
            coEvery { repository.getLatest("m1") } returns request

            assertEquals(request, GetSurrenderRequestUseCase(repository)("m1").getOrThrow())
        }

    @Test
    fun requestingUsesTheRepository() =
        runTest {
            coEvery { repository.request("m1") } returns Unit

            assertTrue(RequestSurrenderUseCase(repository)("m1").isSuccess)
            coVerify(exactly = 1) { repository.request("m1") }
        }

    @Test
    fun onlyAnOpenRequestWithoutMyVoteAcceptsOne() {
        val open = SurrenderRequest("r1", SurrenderStatus.OPEN)

        assertTrue(open.canVote)
        assertEquals(false, open.copy(myVote = false).canVote)
        assertEquals(false, open.copy(status = SurrenderStatus.REJECTED).canVote)
    }

    @Test
    fun votingUsesTheRepository() =
        runTest {
            coEvery { repository.vote("r1", false) } returns Unit

            assertTrue(CastSurrenderVoteUseCase(repository)("r1", false).isSuccess)
            coVerify(exactly = 1) { repository.vote("r1", false) }
        }

    @Test
    fun repositoryFailuresAreReturnedAsResult() =
        runTest {
            coEvery { repository.request("m1") } throws IllegalStateException("sin red")

            assertTrue(RequestSurrenderUseCase(repository)("m1").isFailure)
        }
}
