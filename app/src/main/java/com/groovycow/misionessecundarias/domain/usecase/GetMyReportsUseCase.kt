package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.coroutines.cancellation.CancellationException

/** Consulta los reportes enviados por el usuario actual, del más reciente al más antiguo (HU-103). */
class GetMyReportsUseCase(
    private val repository: ModerationRepository,
) {
    /**
     * @return [Result.success] con los reportes ordenados por fecha descendente; [Result.failure] si la consulta falla.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(): Result<List<MyReport>> =
        try {
            Result.success(repository.getMyReports().sortedByDescending { it.createdInstant() })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private fun MyReport.createdInstant(): Instant = runCatching { OffsetDateTime.parse(createdAt).toInstant() }.getOrDefault(Instant.MIN)
}
