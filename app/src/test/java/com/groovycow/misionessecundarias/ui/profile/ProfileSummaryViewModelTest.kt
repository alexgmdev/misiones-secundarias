package com.groovycow.misionessecundarias.ui.profile

import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.Profile
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.domain.model.ProfileException
import com.groovycow.misionessecundarias.domain.usecase.GetMyProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkXpSeenUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ProfileSummaryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getMyProfile = mockk<GetMyProfileUseCase>()
    private val getMyProgress = mockk<GetMyProgressUseCase>()
    private val markXpSeen = mockk<MarkXpSeenUseCase>()

    @Before
    fun stubProgress() {
        coEvery { getMyProgress() } returns Result.success(PlayerProgress.EMPTY)
    }

    private fun newVm() = ProfileSummaryViewModel(getMyProfile, getMyProgress, markXpSeen)

    private fun profile(
        nickname: String,
        avatar: AvatarId,
        photo: String?,
    ) = Profile("u1", nickname, Gender.MASCULINO, null, avatar, photo, true)

    @Test
    fun startsEmpty() {
        val vm = newVm()

        assertNull(vm.uiState.value.nickname)
        assertNull(vm.uiState.value.avatarId)
        assertNull(vm.uiState.value.photoUrl)
    }

    @Test
    fun refreshUpdatesNicknameAvatarAndPhoto() {
        coEvery { getMyProfile() } returns Result.success(profile("AventureroCali", AvatarId.SOL, "https://x/a.jpg"))
        val vm = newVm()
        vm.refresh()
        assertEquals("AventureroCali", vm.uiState.value.nickname)

        coEvery { getMyProfile() } returns Result.success(profile("ExplorerCali", AvatarId.RIO, "https://x/b.jpg"))
        vm.refresh()

        val state = vm.uiState.value
        assertEquals("ExplorerCali", state.nickname)
        assertEquals(AvatarId.RIO, state.avatarId)
        assertEquals("https://x/b.jpg", state.photoUrl)
    }

    @Test
    fun refreshFailureKeepsPreviousSummary() {
        coEvery { getMyProfile() } returns Result.success(profile("AventureroCali", AvatarId.SOL, null))
        val vm = newVm()
        vm.refresh()

        coEvery { getMyProfile() } returns Result.failure(ProfileException(ProfileError.NoConnection))
        vm.refresh()

        assertEquals("AventureroCali", vm.uiState.value.nickname)
    }

    @Test
    fun startsWithEmptyProgress() {
        assertEquals(PlayerProgress.EMPTY, newVm().uiState.value.progress)
    }

    @Test
    fun refreshLoadsProgress() {
        coEvery { getMyProfile() } returns Result.success(profile("A", AvatarId.SOL, null))
        val progress = PlayerProgress(xpTotal = 230, equippedFrame = null, unseenXpBefore = 100)
        coEvery { getMyProgress() } returns Result.success(progress)
        val vm = newVm()

        vm.refresh()

        assertEquals(progress, vm.uiState.value.progress)
        assertEquals("A", vm.uiState.value.nickname)
    }

    @Test
    fun progressFailureFallsBackToEmpty() {
        coEvery { getMyProfile() } returns Result.success(profile("A", AvatarId.SOL, null))
        coEvery { getMyProgress() } returns Result.failure(IllegalStateException("sin red"))
        val vm = newVm()

        vm.refresh()

        assertEquals(PlayerProgress.EMPTY, vm.uiState.value.progress)
        assertEquals("A", vm.uiState.value.nickname)
    }

    @Test
    fun progressFailureKeepsLastLoadedProgress() {
        coEvery { getMyProfile() } returns Result.success(profile("A", AvatarId.SOL, null))
        val loaded = PlayerProgress(1250, null, null)
        coEvery { getMyProgress() } returns Result.success(loaded)
        val vm = newVm()
        vm.refresh()

        coEvery { getMyProgress() } returns Result.failure(IllegalStateException("sin red"))
        vm.refresh()

        assertEquals(loaded, vm.uiState.value.progress)
    }

    @Test
    fun markXpSeenClearsUnseenXpBefore() {
        coEvery { getMyProfile() } returns Result.success(profile("A", AvatarId.SOL, null))
        coEvery { getMyProgress() } returns Result.success(PlayerProgress(230, null, 100))
        coEvery { markXpSeen(230) } returns Result.success(Unit)
        val vm = newVm()
        vm.refresh()

        vm.markXpSeen(230)

        coVerify(exactly = 1) { markXpSeen(230) }
        assertNull(vm.uiState.value.progress.unseenXpBefore)
        assertEquals(230, vm.uiState.value.progress.xpTotal)
    }

    @Test
    fun markXpSeenFailureIsSilentAndKeepsUnseen() {
        coEvery { getMyProfile() } returns Result.success(profile("A", AvatarId.SOL, null))
        coEvery { getMyProgress() } returns Result.success(PlayerProgress(230, null, 100))
        coEvery { markXpSeen(230) } returns Result.failure(IllegalStateException("sin red"))
        val vm = newVm()
        vm.refresh()

        vm.markXpSeen(230)

        assertEquals(100, vm.uiState.value.progress.unseenXpBefore)
    }
}
