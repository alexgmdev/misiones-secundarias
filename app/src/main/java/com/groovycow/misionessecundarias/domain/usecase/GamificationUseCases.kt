package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.repository.GamificationRepository
import kotlin.coroutines.cancellation.CancellationException

private suspend fun <T> gamificationCatching(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (exception: Exception) {
        Result.failure(exception)
    }

/** Obtiene el progreso (XP, nivel y marco) del usuario actual. */
class GetMyProgressUseCase(private val repository: GamificationRepository) {
    suspend operator fun invoke(): Result<PlayerProgress> = gamificationCatching { repository.getMyProgress() }
}

/** Marca como vista la XP hasta [upToXp]. */
class MarkXpSeenUseCase(private val repository: GamificationRepository) {
    suspend operator fun invoke(upToXp: Int): Result<Unit> = gamificationCatching { repository.markXpSeen(upToXp) }
}

/** Equipa un marco; si el nivel no alcanza, falla sin llamar al repositorio. */
class EquipFrameUseCase(private val repository: GamificationRepository) {
    suspend operator fun invoke(
        progress: PlayerProgress,
        frame: CollectibleFrame,
    ): Result<Unit> =
        gamificationCatching {
            check(progress.isUnlocked(frame)) { "Este marco aún está bloqueado" }
            repository.equipFrame(frame)
        }
}

/** Retira el marco equipado. */
class UnequipFrameUseCase(private val repository: GamificationRepository) {
    suspend operator fun invoke(): Result<Unit> = gamificationCatching { repository.unequipFrame() }
}

/** Obtiene el progreso público de varios usuarios. */
class GetPublicProgressUseCase(private val repository: GamificationRepository) {
    suspend operator fun invoke(userIds: List<String>): Result<Map<String, PublicProgress>> =
        gamificationCatching { repository.getPublicProgress(userIds) }
}
