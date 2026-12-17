package com.groovycow.misionessecundarias.ui.missions.live

import com.groovycow.misionessecundarias.data.repository.livePanelTopic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LivePanelRefreshTest {
    @Test
    fun topicMatchesThePrivateMissionAndPublisherContract() {
        assertEquals("hu130:mission:mission-id:publisher-id", livePanelTopic("mission-id", "publisher-id"))
    }

    @Test
    fun mergesBurstsAndWaitsForInFlightReads() =
        runTest {
            val events = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
            val firstRefresh = CompletableDeferred<Unit>()
            var refreshCount = 0
            backgroundScope.launch {
                runLivePanelRefreshes(events, initial = { emptyList() }) {
                    refreshCount++
                    if (refreshCount == 1) listOf(firstRefresh) else emptyList()
                }
            }
            runCurrent()

            repeat(5) { events.tryEmit(Unit) }
            advanceTimeBy(250)
            runCurrent()
            assertEquals(1, refreshCount)

            repeat(5) { events.tryEmit(Unit) }
            advanceTimeBy(1_000)
            assertEquals(1, refreshCount)

            firstRefresh.complete(Unit)
            advanceTimeBy(250)
            runCurrent()
            assertEquals(2, refreshCount)
        }

    @Test
    fun keepsPeriodicReadsWhenTheChannelFails() =
        runTest {
            var started = false
            var refreshed = false
            backgroundScope.launch {
                runLivePanelRefreshes(
                    changes = flow { throw IOException("offline") },
                    initial = {
                        started = true
                        emptyList()
                    },
                    refresh = {
                        refreshed = true
                        emptyList()
                    },
                )
            }
            runCurrent()

            assertTrue(started)
            advanceTimeBy(10_250)
            runCurrent()
            assertTrue(refreshed)
        }

    @Test
    fun stopsReadingAndCollectingEventsWhenThePanelCloses() =
        runTest {
            val inFlight = CompletableDeferred<Unit>()
            val events = MutableSharedFlow<Unit>()
            val loop =
                backgroundScope.launch {
                    runLivePanelRefreshes(events, initial = { listOf(inFlight) }, refresh = { emptyList() })
                }
            runCurrent()
            assertEquals(1, events.subscriptionCount.value)

            loop.cancel()
            runCurrent()

            assertTrue(inFlight.isCancelled)
            assertEquals(0, events.subscriptionCount.value)
        }
}
