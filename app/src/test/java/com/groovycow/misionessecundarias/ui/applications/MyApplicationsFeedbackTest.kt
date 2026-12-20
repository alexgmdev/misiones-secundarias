package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.domain.usecase.CancelApplicationUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetActivePausesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyApplicationsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class MyApplicationsFeedbackTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getApplications = mockk<GetMyApplicationsUseCase>()
    private val cancelApplication = mockk<CancelApplicationUseCase>()
    private val getPauses = mockk<GetActivePausesUseCase>()
    private val viewModel = MyApplicationsViewModel(getApplications, cancelApplication, getPauses, mockk())

    @Test
    fun failedLoadCanBeRetriedAndClearsTheErrorOnSuccess() {
        coEvery { getApplications() } returnsMany listOf(Result.failure(IOException("offline")), Result.success(emptyList()))
        coEvery { getPauses(emptyList()) } returns Result.success(emptyMap())

        viewModel.loadApplications()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.loadApplications()

        assertNull(viewModel.uiState.value.error)
        assertEquals(emptyList<Any>(), viewModel.uiState.value.applications)
    }

    @Test
    fun failedCancellationCanBeConsumedAndFollowedByAConfirmation() {
        coEvery { cancelApplication("application") } returnsMany listOf(Result.failure(IOException("offline")), Result.success(Unit))

        viewModel.cancelApplication("application")

        assertNotNull(viewModel.uiState.value.actionMessage)
        assertTrue(viewModel.uiState.value.isActionError)
        viewModel.dismissNotice()
        assertNull(viewModel.uiState.value.actionMessage)

        viewModel.cancelApplication("application")

        assertNotNull(viewModel.uiState.value.actionMessage)
        assertFalse(viewModel.uiState.value.isActionError)
        assertNull(viewModel.uiState.value.cancellingApplicationId)
    }
}
