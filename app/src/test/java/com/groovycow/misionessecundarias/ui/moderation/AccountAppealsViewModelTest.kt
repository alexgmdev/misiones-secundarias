package com.groovycow.misionessecundarias.ui.moderation

import com.groovycow.misionessecundarias.domain.model.AccountAppeal
import com.groovycow.misionessecundarias.domain.usecase.GetAccountAppealsUseCase
import com.groovycow.misionessecundarias.domain.usecase.ResolveAppealUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas de la bandeja de apelaciones (HU-107, 112 y 113). */
class AccountAppealsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getAppeals = mockk<GetAccountAppealsUseCase>()
    private val resolve = mockk<ResolveAppealUseCase>()

    private val pending = appeal("a1", "Pendiente")
    private val rejected = appeal("a2", "Rechazada")

    private fun appeal(
        id: String,
        status: String,
    ) = AccountAppeal(
        id = id,
        userId = "u-$id",
        nickname = "juan_88",
        reason = "Fue un malentendido.",
        status = status,
        createdAt = "2026-12-09T20:20:00+00:00",
    )

    private fun loaded(): AccountAppealsViewModel {
        coEvery { getAppeals() } returns Result.success(listOf(pending, rejected))
        return AccountAppealsViewModel(getAppeals, resolve).also { it.load() }
    }

    @Test
    fun loadSplitsPendingAndResolved() {
        val viewModel = loaded()

        assertEquals(listOf(pending), viewModel.uiState.value.visible)
        assertEquals(1, viewModel.uiState.value.pendingCount)
        assertEquals(1, viewModel.uiState.value.resolvedCount)

        viewModel.selectTab(AppealTab.RESOLVED)

        assertEquals(listOf(rejected), viewModel.uiState.value.visible)
    }

    @Test
    fun loadFailureShowsAFriendlyMessage() {
        coEvery { getAppeals() } returns Result.failure(RuntimeException("https://x Bearer abc"))
        val viewModel = AccountAppealsViewModel(getAppeals, resolve)

        viewModel.load()

        assertEquals("No se pudieron cargar las apelaciones.", viewModel.uiState.value.loadError)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun approvingAsksForConfirmationAndReloads() {
        coEvery { resolve("a1", true, "") } returns Result.success(Unit)
        val viewModel = loaded()

        viewModel.askApprove(pending)
        assertNotNull(viewModel.uiState.value.decision)
        viewModel.confirm()

        assertNull(viewModel.uiState.value.decision)
        coVerify(exactly = 1) { resolve("a1", true, "") }
        coVerify(exactly = 2) { getAppeals() }
    }

    @Test
    fun rejectingNeedsAResponseBeforeConfirming() {
        val viewModel = loaded()

        viewModel.askReject(pending)
        viewModel.onResponseChange("corta")
        assertFalse(viewModel.uiState.value.canConfirm)

        viewModel.onResponseChange("Se confirma la falta reportada.")

        assertTrue(viewModel.uiState.value.canConfirm)
    }

    @Test
    fun resolveFailureKeepsTheDialogWithTheReason() {
        coEvery { resolve("a1", true, "") } returns Result.failure(IllegalStateException("La apelación ya fue resuelta."))
        val viewModel = loaded()

        viewModel.askApprove(pending)
        viewModel.confirm()

        assertNotNull(viewModel.uiState.value.decision)
        assertEquals("La apelación ya fue resuelta.", viewModel.uiState.value.actionError)
        assertFalse(viewModel.uiState.value.isResolving)
    }

    @Test
    fun dismissClearsTheDecision() {
        val viewModel = loaded()

        viewModel.askReject(pending)
        viewModel.onResponseChange("Texto escrito")
        viewModel.dismiss()

        assertNull(viewModel.uiState.value.decision)
        assertEquals("", viewModel.uiState.value.response)
    }
}
