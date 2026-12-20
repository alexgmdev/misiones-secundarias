package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import kotlin.coroutines.cancellation.CancellationException

/** Obtiene las señales de progreso de una misión (vista del publicador). */
class GetProgressSignalsUseCase(private val repository: ProgressSignalRepository) {
    suspend operator fun invoke(missionId: String): Result<List<ProgressSignal>> = signalResult { repository.getSignals(missionId) }
}

/** Envía una señal de progreso del solucionador actual. */
class SendProgressSignalUseCase(private val repository: ProgressSignalRepository) {
    suspend operator fun invoke(
        missionId: String,
        kind: ProgressSignalKind,
    ): Result<Unit> = signalResult { repository.send(missionId, kind) }
}

private inline fun <T> signalResult(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (exception: Exception) {
        Result.failure(exception)
    }
