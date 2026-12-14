package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionActivityDay
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import java.time.YearMonth
import kotlin.coroutines.cancellation.CancellationException

/** Consulta y comprueba las series diarias que autoriza la RPC para moderación. */
class GetMissionActivityUseCase(
    private val repository: AdminRepository,
) {
    /** Obtiene los días del mes en orden. Un calendario incompleto se informa como error. */
    suspend operator fun invoke(month: YearMonth): Result<List<MissionActivityDay>> {
        return try {
            val days = repository.getMissionActivity(month)
            check(days.size == month.lengthOfMonth())
            days.forEachIndexed { index, day ->
                check(day.date == month.atDay(index + 1) && day.created >= 0 && day.completed >= 0)
            }
            Result.success(days)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
