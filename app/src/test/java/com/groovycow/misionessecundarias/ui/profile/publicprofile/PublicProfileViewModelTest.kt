package com.groovycow.misionessecundarias.ui.profile.publicprofile

import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.domain.model.ProfileException
import com.groovycow.misionessecundarias.domain.model.PublicProfile
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import com.groovycow.misionessecundarias.domain.usecase.BlockUserUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetCurrentUserIdUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProgressUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PublicProfileViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getPublicProfile = mockk<GetPublicProfileUseCase>()
    private val getCurrentUserId = mockk<GetCurrentUserIdUseCase>().also { every { it() } returns "me" }
    private val userBlockRepository =
        mockk<UserBlockRepository> {
            coEvery { getBlockedUserIds() } returns Result.success(emptySet())
            coEvery { blockUser(any()) } returns Result.success(Unit)
            coEvery { unblockUser(any()) } returns Result.success(Unit)
        }

    private fun profile(photoUrl: String? = "https://x/foto.jpg") =
        PublicProfile(
            id = "u2",
            nickname = "CarlosM",
            gender = Gender.MASCULINO,
            description = "Me gusta ayudar",
            avatarId = AvatarId.RIO,
            photoUrl = photoUrl,
        )

    @Test
    fun loadShowsPublicProfile() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals("CarlosM", state.profile?.nickname)
        assertEquals(Gender.MASCULINO, state.profile?.gender)
        assertEquals(AvatarId.RIO, state.profile?.avatarId)
    }

    @Test
    fun profileWithoutPhotoLoadsWithoutFailing() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile(photoUrl = null))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        assertNull(vm.uiState.value.profile?.photoUrl)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun loadFailureShowsErrorAndRetryRecovers() {
        coEvery { getPublicProfile("u2") } returns Result.failure(ProfileException(ProfileError.ServerError))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")
        assertEquals(ProfileError.ServerError, vm.uiState.value.error)
        assertNull(vm.uiState.value.profile)

        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        vm.retry()

        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.profile != null)
        coVerify(exactly = 2) { getPublicProfile("u2") }
    }

    @Test
    fun noConnectionIsReported() {
        coEvery { getPublicProfile("u2") } returns Result.failure(ProfileException(ProfileError.NoConnection))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        assertEquals(ProfileError.NoConnection, vm.uiState.value.error)
    }

    @Test
    fun unknownFailureMapsToServerError() {
        coEvery { getPublicProfile("u2") } returns Result.failure(IllegalStateException("boom"))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        assertEquals(ProfileError.ServerError, vm.uiState.value.error)
    }

    @Test
    fun loadingAnotherUserReplacesPreviousProfile() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        coEvery { getPublicProfile("u3") } returns Result.success(profile().copy(id = "u3", nickname = "LauraP"))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)
        vm.load("u2")

        vm.load("u3")

        assertEquals("LauraP", vm.uiState.value.profile?.nickname)
    }

    @Test
    fun loadingSameUserTwiceDoesNotRefetch() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")
        vm.load("u2")

        coVerify(exactly = 1) { getPublicProfile("u2") }
    }

    @Test
    fun otherMemberProfileIsNotOwn() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        assertFalse(vm.uiState.value.isOwnProfile)
    }

    @Test
    fun sessionUserProfileIsOwn() {
        coEvery { getPublicProfile("me") } returns Result.success(profile().copy(id = "me"))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("me")

        assertTrue(vm.uiState.value.isOwnProfile)
    }

    @Test
    fun withoutSessionProfileIsNotOwn() {
        every { getCurrentUserId() } returns null
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, io.mockk.mockk(relaxed = true), userBlockRepository)

        vm.load("u2")

        assertFalse(vm.uiState.value.isOwnProfile)
    }

    @Test
    fun loadExposesPublicProgressOfTheUser() {
        val getProgress = mockk<GetPublicProgressUseCase>()
        val progress = PublicProgress("u2", 350, CollectibleFrame.WOOD)
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        coEvery { getProgress(listOf("u2")) } returns Result.success(mapOf("u2" to progress))
        val vm =
            PublicProfileViewModel(
                getPublicProfile,
                getCurrentUserId,
                io.mockk.mockk(relaxed = true),
                userBlockRepository,
                getProgress,
            )

        vm.load("u2")

        assertEquals(progress, vm.uiState.value.progress)
    }

    @Test
    fun progressFailureKeepsProfileWithoutProgress() {
        val getProgress = mockk<GetPublicProgressUseCase>()
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        coEvery { getProgress(listOf("u2")) } returns Result.failure(IllegalStateException("sin sql"))
        val vm =
            PublicProfileViewModel(
                getPublicProfile,
                getCurrentUserId,
                io.mockk.mockk(relaxed = true),
                userBlockRepository,
                getProgress,
            )

        vm.load("u2")

        assertNull(vm.uiState.value.progress)
        assertNull(vm.uiState.value.error)
        assertEquals("CarlosM", vm.uiState.value.profile?.nickname)
    }

    @Test
    fun blockingMarksTheProfileAsBlocked() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, BlockUserUseCase(userBlockRepository), userBlockRepository)
        vm.load("u2")

        vm.blockCurrentUser()

        assertTrue(vm.uiState.value.isBlocked)
        coVerify(exactly = 1) { userBlockRepository.blockUser("u2") }
    }

    @Test
    fun onlyMyOwnBlocksMarkTheProfileAsBlocked() {
        coEvery { getPublicProfile("u2") } returns Result.success(profile())
        coEvery { userBlockRepository.getBlockedUserIds() } returns Result.success(setOf("u2"))
        val vm = PublicProfileViewModel(getPublicProfile, getCurrentUserId, BlockUserUseCase(userBlockRepository), userBlockRepository)

        vm.load("u2")

        assertTrue(vm.uiState.value.isBlocked)
    }
}
