package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import kotlin.coroutines.cancellation.CancellationException

class GetMissionsUseCase(
    private val repository: MissionRepository,
    private val blocks: UserBlockRepository? = null,
) {
    suspend operator fun invoke(): Result<List<Mission>> {
        return try {
            val hidden = blocks.hiddenUserIds()
            Result.success(repository.getPublishedMissions().filterNot { it.publisherId in hidden })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
