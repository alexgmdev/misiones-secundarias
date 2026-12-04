package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

class GetMissionsUseCase(private val repository: MissionRepository) {
    suspend operator fun invoke(): Result<List<Mission>> {
        return try {
            Result.success(repository.getPublishedMissions())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
