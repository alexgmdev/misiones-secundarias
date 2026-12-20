package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import kotlin.coroutines.cancellation.CancellationException

/** Consulta la solicitud de rendición más reciente (HU-062). */
class GetSurrenderRequestUseCase(
    private val repository: SurrenderRepository,
) {
    suspend operator fun invoke(missionId: String): Result<SurrenderRequest?> =
        runCatching { repository.getLatest(missionId) }.onFailure { if (it is CancellationException) throw it }
}

/** Solicita la rendición anticipada de una misión (HU-062). */
class RequestSurrenderUseCase(
    private val repository: SurrenderRepository,
) {
    suspend operator fun invoke(missionId: String): Result<Unit> =
        runCatching { repository.request(missionId) }.onFailure { if (it is CancellationException) throw it }
}

/** Registra el voto de un solucionador en la rendición (HU-063). */
class CastSurrenderVoteUseCase(
    private val repository: SurrenderRepository,
) {
    suspend operator fun invoke(
        requestId: String,
        approves: Boolean,
    ): Result<Unit> = runCatching { repository.vote(requestId, approves) }.onFailure { if (it is CancellationException) throw it }
}
