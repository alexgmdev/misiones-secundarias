package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MetricComparison
import com.groovycow.misionessecundarias.domain.model.OperationalMetricsComparison
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException

/** Compara los volúmenes mensuales autorizados por Supabase. */
class CompareOperationalMetricsUseCase(
    private val repository: AdminRepository,
) {
    /** Usa A como base de la variación. Una base cero entrega una variación nula. */
    suspend operator fun invoke(
        periodA: YearMonth,
        periodB: YearMonth,
    ): Result<OperationalMetricsComparison> {
        return try {
            val counts = repository.getOperationalMetricsComparison(periodA, periodB)
            Result.success(
                OperationalMetricsComparison(
                    missions = compare(counts.missionsA, counts.missionsB),
                    users = compare(counts.usersA, counts.usersB),
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun compare(
        a: Long,
        b: Long,
    ): MetricComparison {
        check(a >= 0 && b >= 0)
        val percentage = if (a == 0L) null else (b - a).toDouble() / a * 100
        return MetricComparison(a, b, percentage)
    }
}
