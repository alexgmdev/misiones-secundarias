package com.groovycow.misionessecundarias.data.repository

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.groovycow.misionessecundarias.data.local.MissionCatalogDatabase
import com.groovycow.misionessecundarias.data.local.MissionCatalogRow
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.CachedMissionCatalog
import com.groovycow.misionessecundarias.domain.repository.OfflineMissionCatalog
import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository
import com.groovycow.misionessecundarias.domain.repository.isCatalogNetworkFailure
import com.groovycow.misionessecundarias.domain.usecase.GetMissionsUseCase
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class OfflineMissionCatalogImpl(
    private val context: Context,
    private val supabase: SupabaseClient,
    private val getMissions: GetMissionsUseCase,
    private val blocks: UserBlockRepository,
) : OfflineMissionCatalog {
    private val database by lazy { MissionCatalogDatabase.open(context) }
    private val refreshLock = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(): Flow<CachedMissionCatalog?> =
        supabase.auth.sessionStatus
            .map { (it as? SessionStatus.Authenticated)?.session?.user?.id }
            .distinctUntilChanged()
            .flatMapLatest { accountId ->
                if (accountId == null) {
                    flowOf(null)
                } else {
                    flow<CachedMissionCatalog?> {
                        database.catalog().observe(accountId).collect { entry ->
                            emit(entry?.let { CachedMissionCatalog(Json.decodeFromString(it.payload), it.updatedAtMillis) })
                        }
                    }.catch {
                        Log.w(TAG, "No se pudo abrir la copia local de misiones")
                        emit(null)
                    }
                }
            }.flowOn(Dispatchers.IO)

    override suspend fun refresh(): Result<List<Mission>> {
        val accountId = supabase.auth.currentUserOrNull()?.id
        return refreshFor(accountId).also { result ->
            if (accountId != null && result.exceptionOrNull()?.isCatalogNetworkFailure() == true) {
                scheduleRefresh(accountId)
            }
        }
    }

    internal suspend fun sync(accountId: String): Result<List<Mission>> {
        supabase.auth.awaitInitialization()
        return refreshFor(accountId)
    }

    private suspend fun refreshFor(accountId: String?): Result<List<Mission>> =
        refreshLock.withLock {
            if (supabase.auth.currentUserOrNull()?.id != accountId) return@withLock Result.failure(CatalogAccountChanged())
            val result = getMissions()
            if (supabase.auth.currentUserOrNull()?.id != accountId) return@withLock Result.failure(CatalogAccountChanged())
            if (accountId != null) result.getOrNull()?.let { saveSnapshot(accountId, it) }
            result
        }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun saveSnapshot(
        accountId: String,
        missions: List<Mission>,
    ) {
        try {
            val hiddenIds = blocks.getBlockedUserIds().getOrThrow()
            if (supabase.auth.currentUserOrNull()?.id != accountId) return
            val summaries = missions.filterNot { it.publisherId in hiddenIds }.map { it.forOfflineList() }
            withContext(Dispatchers.IO) {
                database.catalog().replace(MissionCatalogRow(accountId, System.currentTimeMillis(), Json.encodeToString(summaries)))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            Log.w(TAG, "No se pudo actualizar la copia local de misiones")
        }
    }

    private fun scheduleRefresh(accountId: String) {
        val request =
            OneTimeWorkRequestBuilder<MissionCatalogWorker>()
                .setInputData(workDataOf(MissionCatalogWorker.ACCOUNT_ID to accountId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("mission-catalog-$accountId", ExistingWorkPolicy.KEEP, request)
    }

    private companion object {
        const val TAG = "OfflineMissionCatalog"
    }
}

private class CatalogAccountChanged : IllegalStateException()

internal fun Mission.forOfflineList(): Mission =
    copy(description = "", requirements = null, location = null, meetingPoint = null, publisherProfile = null)
