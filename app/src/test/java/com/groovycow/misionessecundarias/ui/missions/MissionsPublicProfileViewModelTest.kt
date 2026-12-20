package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.ApplicantPublicProfile
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.usecase.GetApplicantPublicProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProgressUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class MissionsPublicProfileViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getProfile = mockk<GetApplicantPublicProfileUseCase>()
    private val getProgress = mockk<GetPublicProgressUseCase>()
    private val profile = ApplicantPublicProfile(id = "u2", fullName = "Carlos M")

    @Test
    fun loadExposesProgressOfTheUser() {
        val progress = PublicProgress("u2", 500, CollectibleFrame.SILVER)
        coEvery { getProfile("u2") } returns Result.success(profile)
        coEvery { getProgress(listOf("u2")) } returns Result.success(mapOf("u2" to progress))
        val vm = PublicProfileViewModel(getProfile, getProgress)

        vm.loadProfile("u2")

        assertEquals(progress, vm.uiState.value.progress)
    }

    @Test
    fun progressFailureKeepsProfile() {
        coEvery { getProfile("u2") } returns Result.success(profile)
        coEvery { getProgress(any()) } returns Result.failure(IllegalStateException("sin sql"))
        val vm = PublicProfileViewModel(getProfile, getProgress)

        vm.loadProfile("u2")

        assertNull(vm.uiState.value.progress)
        assertNull(vm.uiState.value.error)
        assertEquals(profile, vm.uiState.value.profile)
    }
}
