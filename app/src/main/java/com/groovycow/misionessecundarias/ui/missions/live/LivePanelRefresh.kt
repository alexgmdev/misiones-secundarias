package com.groovycow.misionessecundarias.ui.missions.live

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

private const val REFRESH_INTERVAL_MILLIS = 10_000L
private const val REFRESH_BATCH_WINDOW_MILLIS = 250L

/** Reúne los avisos del canal y la consulta periódica sin solapar lotes de lectura. */
internal suspend fun runLivePanelRefreshes(
    changes: Flow<Unit>,
    initial: () -> List<Job>,
    refresh: () -> List<Job>,
): Unit =
    coroutineScope {
        val requests = Channel<Unit>(Channel.CONFLATED)
        launch {
            changes.catch { /* El refresco periódico sigue activo. */ }.collect { requests.trySend(Unit) }
        }
        launch {
            while (isActive) {
                delay(REFRESH_INTERVAL_MILLIS)
                requests.trySend(Unit)
            }
        }
        awaitPanelReads(initial())
        for (request in requests) {
            delay(REFRESH_BATCH_WINDOW_MILLIS)
            requests.tryReceive()
            awaitPanelReads(refresh())
        }
    }

private suspend fun awaitPanelReads(reads: List<Job>) {
    try {
        reads.joinAll()
    } finally {
        reads.forEach { if (it.isActive) it.cancel() }
    }
}
