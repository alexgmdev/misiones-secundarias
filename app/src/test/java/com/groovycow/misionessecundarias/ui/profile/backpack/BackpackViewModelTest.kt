package com.groovycow.misionessecundarias.ui.profile.backpack

import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.Profile
import com.groovycow.misionessecundarias.domain.usecase.EquipFrameUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.UnequipFrameUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class BackpackViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val getMyProgress = mockk<GetMyProgressUseCase>()
    private val getMyProfile = mockk<GetMyProfileUseCase>()
    private val equipFrame = mockk<EquipFrameUseCase>()
    private val unequipFrame = mockk<UnequipFrameUseCase>()

    private val level5 = PlayerProgress(xpTotal = 1400, equippedFrame = null, unseenXpBefore = null)

    private val profile =
        Profile(
            id = "u1",
            nickname = "Ana",
            gender = Gender.FEMENINO,
            description = null,
            avatarId = AvatarId.SOL,
            photoUrl = "https://x/foto.jpg",
            isComplete = true,
        )

    @Before
    fun stub() {
        coEvery { getMyProgress() } returns Result.success(level5)
        coEvery { getMyProfile() } returns Result.success(profile)
        coEvery { equipFrame(any(), any()) } returns Result.success(Unit)
        coEvery { unequipFrame() } returns Result.success(Unit)
    }

    private fun vm() = BackpackViewModel(getMyProfile, getMyProgress, equipFrame, unequipFrame)

    @Test
    fun loadShowsProgressAndFiveFrames() {
        val vm = vm()
        vm.load()
        val state = vm.uiState.value
        assertEquals(level5, state.progress)
        assertFalse(state.isLoading)
        assertNull(state.loadError)
        assertEquals(CollectibleFrame.entries, state.frames.map { it.frame })
        assertEquals(listOf(true, true, false, false, false), state.frames.map { it.unlocked })
    }

    @Test
    fun equipUpdatesEquippedFrameAndShowsMessage() {
        val vm = vm()
        vm.load()
        vm.equip(CollectibleFrame.BRONZE)
        assertEquals(CollectibleFrame.BRONZE, vm.uiState.value.progress.equippedFrame)
        assertEquals("Marco equipado", vm.uiState.value.message)
        assertTrue(vm.uiState.value.frames.first { it.frame == CollectibleFrame.BRONZE }.equipped)
    }

    @Test
    fun equipReplacesPreviousFrame() {
        val vm = vm()
        vm.load()
        vm.equip(CollectibleFrame.WOOD)
        vm.equip(CollectibleFrame.BRONZE)
        assertEquals(CollectibleFrame.BRONZE, vm.uiState.value.progress.equippedFrame)
        assertEquals(1, vm.uiState.value.frames.count { it.equipped })
    }

    @Test
    fun unequipRemovesFrame() {
        val vm = vm()
        vm.load()
        vm.equip(CollectibleFrame.WOOD)
        vm.unequip()
        assertNull(vm.uiState.value.progress.equippedFrame)
        assertEquals("Marco retirado", vm.uiState.value.message)
    }

    @Test
    fun lockedFrameShowsErrorAndKeepsState() {
        coEvery { equipFrame(any(), CollectibleFrame.GOLD) } returns
            Result.failure(IllegalStateException("Este marco aún está bloqueado"))
        val vm = vm()
        vm.load()
        vm.equip(CollectibleFrame.GOLD)
        assertEquals("Este marco aún está bloqueado", vm.uiState.value.actionError)
        assertNull(vm.uiState.value.progress.equippedFrame)
        vm.dismissError()
        assertNull(vm.uiState.value.actionError)
    }

    @Test
    fun loadFailureShowsErrorAndRetryRecovers() {
        coEvery { getMyProgress() } returns Result.failure(IllegalStateException("Sin conexión. Revisa tu internet e inténtalo de nuevo."))
        val vm = vm()
        vm.load()
        assertEquals("Sin conexión. Revisa tu internet e inténtalo de nuevo.", vm.uiState.value.loadError)
        coEvery { getMyProgress() } returns Result.success(level5)
        vm.retry()
        assertNull(vm.uiState.value.loadError)
        assertEquals(level5, vm.uiState.value.progress)
        coVerify(exactly = 2) { getMyProgress() }
    }

    @Test
    fun unequipFailureShowsError() {
        coEvery { unequipFrame() } returns Result.failure(IllegalStateException("No se pudo cargar tu progreso"))
        val vm = vm()
        vm.load()
        vm.unequip()
        assertEquals("No se pudo cargar tu progreso", vm.uiState.value.actionError)
    }

    @Test
    fun dismissMessageClearsIt() {
        val vm = vm()
        vm.load()
        vm.equip(CollectibleFrame.WOOD)
        vm.dismissMessage()
        assertNull(vm.uiState.value.message)
    }

    @Test
    fun loadExposesAvatarAndPhotoForPreview() {
        val vm = vm()
        vm.load()
        assertEquals(AvatarId.SOL, vm.uiState.value.avatarId)
        assertEquals("https://x/foto.jpg", vm.uiState.value.photoUrl)
    }

    @Test
    fun profileFailureDoesNotBreakBackpack() {
        coEvery { getMyProfile() } returns Result.failure(IllegalStateException("x"))
        val vm = vm()
        vm.load()
        assertNull(vm.uiState.value.avatarId)
        assertNull(vm.uiState.value.loadError)
        assertEquals(level5, vm.uiState.value.progress)
    }
}
