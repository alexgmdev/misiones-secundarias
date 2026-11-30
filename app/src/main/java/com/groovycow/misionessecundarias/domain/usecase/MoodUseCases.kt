package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.SolverMood
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import kotlin.coroutines.cancellation.CancellationException

/** Obtiene los ánimos reportados en una misión (vista del publicador). */
class GetMissionMoodsUseCase(private val repository: MoodRepository) {
    suspend operator fun invoke(missionId: String): Result<List<SolverMood>> = moodResult { repository.getMoods(missionId) }
}

/** Obtiene el ánimo del usuario actual; sin registro previo se considera conforme. */
class GetMyMoodUseCase(private val repository: MoodRepository) {
    suspend operator fun invoke(missionId: String): Result<Boolean> = moodResult { repository.getMyMood(missionId) ?: true }
}

/** Guarda el ánimo del usuario actual. */
class SetMyMoodUseCase(private val repository: MoodRepository) {
    suspend operator fun invoke(
        missionId: String,
        isSatisfied: Boolean,
    ): Result<Unit> = moodResult { repository.setMyMood(missionId, isSatisfied) }
}

private inline fun <T> moodResult(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (exception: Exception) {
        Result.failure(exception)
    }
