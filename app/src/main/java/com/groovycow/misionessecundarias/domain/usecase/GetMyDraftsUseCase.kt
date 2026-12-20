package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import kotlin.coroutines.cancellation.CancellationException

/** Obtiene los borradores creados por el usuario actual. */
class GetMyDraftsUseCase(private val repository: MissionRepository) {
    /**
     * Consulta los borradores propios ordenados por fecha de creación.
     *
     * @return Lista de borradores o el error de repositorio.
     */
    suspend operator fun invoke(): Result<List<Mission>> {
        return try {
            Result.success(repository.getMyDrafts())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }
}
