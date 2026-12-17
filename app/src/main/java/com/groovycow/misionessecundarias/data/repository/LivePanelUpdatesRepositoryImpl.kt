package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.LivePanelUpdatesRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject

internal class LivePanelUpdatesRepositoryImpl(private val supabase: SupabaseClient) : LivePanelUpdatesRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(missionId: String): Flow<Unit> =
        supabase.auth.sessionStatus
            .map { (it as? SessionStatus.Authenticated)?.session?.user?.id }
            .distinctUntilChanged()
            .flatMapLatest { publisherId ->
                if (publisherId == null) {
                    emptyFlow()
                } else {
                    observeChannel(livePanelTopic(missionId, publisherId)).retryWhen { cause, _ ->
                        if (cause !is Exception || cause is CancellationException) return@retryWhen false
                        delay(RETRY_INTERVAL_MILLIS)
                        true
                    }
                }
            }

    private fun observeChannel(topic: String): Flow<Unit> =
        callbackFlow {
            val realtime = supabase.realtime
            val channel = supabase.channel(topic) { isPrivate = true }
            try {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    channel.broadcastFlow<JsonObject>(PANEL_CHANGED_EVENT).collect { send(Unit) }
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    channel.status.collect { status ->
                        if (status == RealtimeChannel.Status.SUBSCRIBED) send(Unit)
                    }
                }
                val subscribed = withTimeoutOrNull(JOIN_TIMEOUT_MILLIS) { channel.subscribe(blockUntilSubscribed = true) }
                check(subscribed != null) { "The live panel channel did not acknowledge the subscription" }
                awaitClose()
            } finally {
                withContext(NonCancellable) { realtime.removeChannel(channel) }
            }
        }

    private companion object {
        const val PANEL_CHANGED_EVENT = "panel_changed"
        const val RETRY_INTERVAL_MILLIS = 7_000L
        const val JOIN_TIMEOUT_MILLIS = 20_000L
    }
}

internal fun livePanelTopic(
    missionId: String,
    publisherId: String,
): String = "hu130:mission:$missionId:$publisherId"
