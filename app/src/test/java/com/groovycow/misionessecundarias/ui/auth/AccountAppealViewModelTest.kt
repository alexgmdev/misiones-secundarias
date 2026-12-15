package com.groovycow.misionessecundarias.ui.auth

import com.groovycow.misionessecundarias.domain.model.MyAppeal
import com.groovycow.misionessecundarias.domain.usecase.GetMyAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitAccountAppealUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Pruebas de la pantalla de cuenta suspendida (HU-102). */
class AccountAppealViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val submit = mockk<SubmitAccountAppealUseCase>()
    private val getMyAppeal = mockk<GetMyAppealUseCase>()

    private fun loadedWith(result: Result<MyAppeal?>): AccountAppealViewModel {
        coEvery { getMyAppeal() } returns result
        return AccountAppealViewModel(submit, getMyAppeal).also { it.load() }
    }

    private fun appeal(status: String) = MyAppeal(status = status, reason = "Mi descargo completo")

    @Test
    fun withoutAppealShowsTheForm() {
        assertEquals(AppealStage.FORM, loadedWith(Result.success(null)).uiState.value.stage)
    }

    @Test
    fun pendingAppealShowsInReview() {
        assertEquals(AppealStage.IN_REVIEW, loadedWith(Result.success(appeal("Pendiente"))).uiState.value.stage)
    }

    @Test
    fun rejectedAppealIsFinal() {
        assertEquals(AppealStage.REJECTED, loadedWith(Result.success(appeal("Rechazada"))).uiState.value.stage)
    }

    @Test
    fun loadFailureStillAllowsAppealing() {
        val viewModel = loadedWith(Result.failure(RuntimeException("sin red")))

        assertEquals(AppealStage.FORM, viewModel.uiState.value.stage)
    }

    @Test
    fun submitMovesToInReviewWithTheSentText() {
        coEvery { submit("Mi descargo completo") } returns Result.success(Unit)
        val viewModel = loadedWith(Result.success(null))

        viewModel.submit("Mi descargo completo")

        assertEquals(AppealStage.IN_REVIEW, viewModel.uiState.value.stage)
        assertEquals("Mi descargo completo", viewModel.uiState.value.appeal?.reason)
    }

    @Test
    fun submitFailureHidesTechnicalDetails() {
        coEvery { submit(any()) } returns Result.failure(RuntimeException("https://x Bearer abc"))
        val viewModel = loadedWith(Result.success(null))

        viewModel.submit("Mi descargo completo")

        assertEquals(AppealStage.FORM, viewModel.uiState.value.stage)
        assertEquals("No se pudo enviar la apelación. Intenta nuevamente.", viewModel.uiState.value.message)
    }
}
