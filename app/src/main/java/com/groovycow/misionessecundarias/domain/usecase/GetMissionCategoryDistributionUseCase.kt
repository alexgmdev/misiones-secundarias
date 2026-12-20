package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.MissionCategoryShare
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import kotlin.coroutines.cancellation.CancellationException

/** Calcula la proporción de cada categoría a partir de los conteos autorizados por Supabase. */
class GetMissionCategoryDistributionUseCase(
    private val repository: AdminRepository,
) {
    /** Valida el total y devuelve las categorías de mayor a menor cantidad. */
    suspend operator fun invoke(): Result<List<MissionCategoryShare>> {
        return try {
            val (total, categories) = repository.getMissionCategoryDistribution()
            check(total >= 0)
            val counted =
                categories.fold(0L) { sum, group ->
                    check(group.count > 0)
                    Math.addExact(sum, group.count)
                }
            check(counted == total)
            val shares =
                categories
                    .sortedByDescending { it.count }
                    .map { group -> MissionCategoryShare(group.category, group.count, group.count.toDouble() / total) }
            Result.success(shares)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
