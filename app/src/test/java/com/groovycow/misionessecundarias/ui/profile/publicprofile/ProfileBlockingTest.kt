package com.groovycow.misionessecundarias.ui.profile.publicprofile

import com.groovycow.misionessecundarias.domain.model.PublicProfile
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import com.groovycow.misionessecundarias.domain.usecase.BlockUserUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetCurrentUserIdUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProfileUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ProfileBlockingTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<UserBlockRepository>()
    private val profile = mockk<GetPublicProfileUseCase>()
    private val current = mockk<GetCurrentUserIdUseCase>().also { every { it() } returns "me" }
    private val vm = PublicProfileViewModel(profile, current, BlockUserUseCase(repo), repo)
    private val other = PublicProfile("other", "Ana", null, null, null, null)

    @Test
    fun missingOrOwnProfileCannotBeBlocked() {
        vm.retry()
        vm.blockCurrentUser()
        vm.unblockCurrentUser()
        coEvery { profile("me") } returns Result.success(other.copy(id = "me"))
        vm.load("me")
        vm.blockCurrentUser()
        assertTrue(vm.uiState.value.isOwnProfile)
        assertFalse(vm.uiState.value.isBlocked)
        coVerify(exactly = 0) { repo.blockUser(any()) }
        coVerify(exactly = 0) { repo.unblockUser(any()) }
    }

    @Test
    fun blockingCannotBeSubmittedTwiceWhileInFlight() {
        val gate = CompletableDeferred<Result<Unit>>()
        coEvery { profile("other") } returns Result.success(other)
        coEvery { repo.isUserBlocked("other") } returns Result.success(false)
        coEvery { repo.blockUser("other") } coAnswers { gate.await() }
        coEvery { repo.unblockUser("other") } returns Result.success(Unit)
        vm.load("other")
        vm.blockCurrentUser()
        vm.blockCurrentUser()
        assertTrue(vm.uiState.value.isBlocking)
        gate.complete(Result.success(Unit))
        assertTrue(vm.uiState.value.isBlocked)
        assertTrue(vm.uiState.value.blockCompleted)
        vm.clearBlockResult()
        assertFalse(vm.uiState.value.blockCompleted)
        vm.unblockCurrentUser()
        assertFalse(vm.uiState.value.isBlocked)
        coVerify(exactly = 1) { repo.blockUser("other") }
    }

    @Test
    fun failedActionsKeepPreviousBlockState() {
        coEvery { profile("other") } returns Result.success(other)
        coEvery { repo.isUserBlocked("other") } returns Result.success(false)
        vm.load("other")
        listOf(IOException(), IOException("error")).forEach { error ->
            coEvery { repo.blockUser("other") } returns Result.failure(error)
            vm.blockCurrentUser()
            assertNotNull(vm.uiState.value.blockError)
            assertFalse(vm.uiState.value.isBlocked)
        }
        coEvery { repo.isUserBlocked("other") } returns Result.success(true)
        vm.retry()
        listOf(IOException(), IOException("error")).forEach { error ->
            coEvery { repo.unblockUser("other") } returns Result.failure(error)
            vm.unblockCurrentUser()
            assertTrue(vm.uiState.value.isBlocked)
            assertNotNull(vm.uiState.value.blockError)
        }
    }
}
