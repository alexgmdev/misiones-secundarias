package com.groovycow.misionessecundarias.data.repository

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.groovycow.misionessecundarias.domain.repository.isCatalogNetworkFailure
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MissionCatalogWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters), KoinComponent {
    private val catalog: OfflineMissionCatalogImpl by inject()

    override suspend fun doWork(): Result {
        val owner = inputData.getString(ACCOUNT_ID) ?: return Result.failure()
        val error = catalog.sync(owner).exceptionOrNull()
        return if (error?.isCatalogNetworkFailure() == true) Result.retry() else Result.success()
    }

    internal companion object {
        const val ACCOUNT_ID = "account_id"
    }
}
