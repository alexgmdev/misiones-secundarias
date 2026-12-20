package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.Mission
import kotlinx.coroutines.flow.Flow
import java.io.IOException

interface OfflineMissionCatalog {
    suspend fun refresh(): Result<List<Mission>>

    fun observe(): Flow<CachedMissionCatalog?>
}

data class CachedMissionCatalog(
    val missions: List<Mission>,
    val updatedAtMillis: Long,
)

internal fun Throwable.isCatalogNetworkFailure(): Boolean = generateSequence(this, Throwable::cause).take(8).any { it is IOException }
