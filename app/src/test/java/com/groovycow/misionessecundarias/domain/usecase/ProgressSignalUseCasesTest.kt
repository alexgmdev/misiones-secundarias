package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.model.progressMessages
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de HU-058 y HU-059: señales de progreso del solucionador. */
class ProgressSignalUseCasesTest {
    private val repository = mockk<ProgressSignalRepository>()

    private fun participant(
        solverId: String,
        nickname: String,
    ) = MissionApplicant(
        id = "a-$solverId",
        missionId = "m1",
        solverId = solverId,
        status = "Aceptado",
        appliedAt = "2026-11-30T10:00:00Z",
        profile = ApplicantProfile(fullName = "Nombre $solverId", nickname = nickname),
    )

    @Test
    fun kindsMapToDatabaseValuesAndBack() {
        assertEquals("positivo", ProgressSignalKind.POSITIVE.databaseValue)
        assertEquals("negativo", ProgressSignalKind.NEGATIVE.databaseValue)
        ProgressSignalKind.entries.forEach { assertEquals(it, ProgressSignalKind.fromDatabaseValue(it.databaseValue)) }
        assertNull(ProgressSignalKind.fromDatabaseValue("otro"))
    }

    @Test
    fun messagesNameTheSenderKeepTheOrderAndSkipOutsiders() {
        val signals =
            listOf(
                ProgressSignal("2", "s2", ProgressSignalKind.POSITIVE),
                ProgressSignal("x", "fuera", ProgressSignalKind.POSITIVE),
                ProgressSignal("1", "s1", ProgressSignalKind.POSITIVE),
            )

        val messages = progressMessages(signals, listOf(participant("s1", "ana"), participant("s2", "luis")))

        assertEquals(listOf("luis reportó un avance", "ana reportó un avance"), messages.map { it.text })
    }

    @Test
    fun setbacksAreNamedAndMarkedApartFromAdvances() {
        val signals =
            listOf(
                ProgressSignal("2", "s1", ProgressSignalKind.NEGATIVE),
                ProgressSignal("1", "s1", ProgressSignalKind.POSITIVE),
            )

        val notices = progressMessages(signals, listOf(participant("s1", "ana")))

        assertEquals(listOf("ana reportó un contratiempo", "ana reportó un avance"), notices.map { it.text })
        assertEquals(listOf(true, false), notices.map { it.isSetback })
    }

    @Test
    fun onlyTheMostRecentSignalsAreShown() {
        val signals = (1..8).map { ProgressSignal("$it", "s1", ProgressSignalKind.POSITIVE) }

        assertEquals(5, progressMessages(signals, listOf(participant("s1", "ana"))).size)
    }

    @Test
    fun sendingASignalUsesTheRepository() =
        runTest {
            coEvery { repository.send("m1", ProgressSignalKind.POSITIVE) } returns Unit

            assertTrue(SendProgressSignalUseCase(repository)("m1", ProgressSignalKind.POSITIVE).isSuccess)
            coVerify(exactly = 1) { repository.send("m1", ProgressSignalKind.POSITIVE) }
        }

    @Test
    fun repositoryFailuresAreReturnedAsResult() =
        runTest {
            coEvery { repository.getSignals("m1") } throws IllegalStateException("sin red")

            assertTrue(GetProgressSignalsUseCase(repository)("m1").isFailure)
        }
}
