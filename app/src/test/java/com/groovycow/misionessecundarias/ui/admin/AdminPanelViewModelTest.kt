package com.groovycow.misionessecundarias.ui.admin

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.usecase.GetAdminMetricsUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas unitarias para AdminPanelViewModel. */
class AdminPanelViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getAdminMetricsUseCase = mockk<GetAdminMetricsUseCase>()

    @Test
    fun loadMetricsSuccessExposesSuccessState() {
        val metrics = AdminMetrics(totalUsers = 100, publishedMissions = 20)
        coEvery { getAdminMetricsUseCase(AdminTimePeriod.ALL, null) } returns Result.success(metrics)

        val viewModel = AdminPanelViewModel(getAdminMetricsUseCase)

        val state = viewModel.uiState.value as AdminPanelUiState.Success
        assertEquals(100, state.metrics.totalUsers)
        assertEquals(20, state.metrics.publishedMissions)
    }

    @Test
    fun updatePeriodTriggersNewQuery() {
        val metrics = AdminMetrics(totalUsers = 100, publishedMissions = 5)
        coEvery { getAdminMetricsUseCase(AdminTimePeriod.ALL, null) } returns Result.success(metrics)
        coEvery { getAdminMetricsUseCase(AdminTimePeriod.MONTH, null) } returns Result.success(metrics)

        val viewModel = AdminPanelViewModel(getAdminMetricsUseCase)
        viewModel.updatePeriod(AdminTimePeriod.MONTH)

        val state = viewModel.uiState.value as AdminPanelUiState.Success
        assertEquals(AdminTimePeriod.MONTH, state.selectedPeriod)
    }

    @Test
    fun updateCategoryTriggersCategoryQuery() {
        val metrics = AdminMetrics(totalUsers = 100, publishedMissions = 3)
        coEvery { getAdminMetricsUseCase(AdminTimePeriod.ALL, null) } returns Result.success(metrics)
        coEvery { getAdminMetricsUseCase(AdminTimePeriod.ALL, "Ecológica") } returns Result.success(metrics)

        val viewModel = AdminPanelViewModel(getAdminMetricsUseCase)
        viewModel.updateCategory("Ecológica")

        val state = viewModel.uiState.value as AdminPanelUiState.Success
        assertEquals("Ecológica", state.selectedCategory)
    }

    @Test
    fun accessDeniedExposesAccessDeniedState() {
        coEvery { getAdminMetricsUseCase(any(), any()) } returns
            Result.failure(AdminValidationException(AdminError.AccessDenied))

        val viewModel = AdminPanelViewModel(getAdminMetricsUseCase)

        assertTrue(viewModel.uiState.value is AdminPanelUiState.AccessDenied)
    }
}
