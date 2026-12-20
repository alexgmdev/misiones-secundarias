package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.repository.GamificationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamificationUseCasesTest {
    private val repository = mockk<GamificationRepository>()
    private val boom = IllegalStateException("fallo")

    @Test
    fun getMyProgressSuccessAndFailure() =
        runTest {
            val progress = PlayerProgress(1250, CollectibleFrame.WOOD, null)
            coEvery { repository.getMyProgress() } returns progress
            assertEquals(progress, GetMyProgressUseCase(repository)().getOrThrow())
            coEvery { repository.getMyProgress() } throws boom
            assertEquals(boom, GetMyProgressUseCase(repository)().exceptionOrNull())
        }

    @Test
    fun markXpSeenSuccessAndFailure() =
        runTest {
            coEvery { repository.markXpSeen(1250) } returns Unit
            assertTrue(MarkXpSeenUseCase(repository)(1250).isSuccess)
            coEvery { repository.markXpSeen(1250) } throws boom
            assertTrue(MarkXpSeenUseCase(repository)(1250).isFailure)
        }

    @Test
    fun equipUnlockedCallsRepository() =
        runTest {
            val progress = PlayerProgress(500, null, null)
            coEvery { repository.equipFrame(CollectibleFrame.WOOD) } returns Unit
            assertTrue(EquipFrameUseCase(repository)(progress, CollectibleFrame.WOOD).isSuccess)
            coVerify(exactly = 1) { repository.equipFrame(CollectibleFrame.WOOD) }
        }

    @Test
    fun equipLockedFailsWithoutCallingRepository() =
        runTest {
            val result = EquipFrameUseCase(repository)(PlayerProgress.EMPTY, CollectibleFrame.GOLD)
            assertTrue(result.isFailure)
            coVerify(exactly = 0) { repository.equipFrame(any()) }
        }

    @Test
    fun equipRepositoryFailureIsResult() =
        runTest {
            coEvery { repository.equipFrame(CollectibleFrame.WOOD) } throws boom
            val result = EquipFrameUseCase(repository)(PlayerProgress(500, null, null), CollectibleFrame.WOOD)
            assertEquals(boom, result.exceptionOrNull())
        }

    @Test
    fun unequipSuccessAndFailure() =
        runTest {
            coEvery { repository.unequipFrame() } returns Unit
            assertTrue(UnequipFrameUseCase(repository)().isSuccess)
            coEvery { repository.unequipFrame() } throws boom
            assertTrue(UnequipFrameUseCase(repository)().isFailure)
        }

    @Test
    fun getPublicProgressEmptyListReturnsEmptyMap() =
        runTest {
            coEvery { repository.getPublicProgress(emptyList()) } returns emptyMap()
            assertEquals(emptyMap<String, PublicProgress>(), GetPublicProgressUseCase(repository)(emptyList()).getOrThrow())
        }

    @Test
    fun getPublicProgressSuccessAndFailure() =
        runTest {
            val map = mapOf("u1" to PublicProgress("u1", 200, null))
            coEvery { repository.getPublicProgress(listOf("u1")) } returns map
            assertEquals(map, GetPublicProgressUseCase(repository)(listOf("u1")).getOrThrow())
            coEvery { repository.getPublicProgress(listOf("u1")) } throws boom
            assertTrue(GetPublicProgressUseCase(repository)(listOf("u1")).isFailure)
        }
}
