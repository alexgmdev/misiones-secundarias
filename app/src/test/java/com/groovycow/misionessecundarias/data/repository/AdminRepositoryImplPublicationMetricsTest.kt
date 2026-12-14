package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.util.InternalAPI
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

class AdminRepositoryImplPublicationMetricsTest {
    @Test
    fun requestsExactTotalsWithoutDownloadingRows() =
        runTest {
            val engine = MetricsEngine(COUNTS)
            val totals = withRepository(engine) { it.getPublicationMetrics() }

            assertEquals(PublicationMetrics(2_500L, 420L, 3_100L, 14L), totals)
            assertEquals(COUNTS.keys, engine.requests.map(::metricKey).toSet())
            assertEquals(COUNTS.size, engine.requests.size)
            engine.requests.forEach { request ->
                assertEquals(HttpMethod.Head, request.method)
                assertEquals("count=exact", request.headers["Prefer"])
                assertEquals("id", request.url.parameters["select"])
            }
        }

    @Test
    fun acceptsZeroExactCounts() =
        runTest {
            val engine = MetricsEngine(COUNTS.mapValues { 0L })

            val totals = withRepository(engine) { it.getPublicationMetrics() }

            assertEquals(PublicationMetrics(0L, 0L, 0L, 0L), totals)
        }

    @Test
    fun failsInsteadOfReportingZeroWhenAnExactCountIsMissing() =
        runTest {
            val engine = MetricsEngine(COUNTS - REPORTS)
            val failure =
                runCatching { withRepository(engine) { it.getPublicationMetrics() } }
                    .exceptionOrNull()

            assertTrue(failure is IllegalStateException)
            assertEquals("El servidor no devolvió el total de reportes.", failure?.message)
        }

    @Test
    fun failsWhenAMissionCountIsMissing() =
        runTest {
            val engine = MetricsEngine(COUNTS - ("/rest/v1/missions" to "in.(Publicada)"))
            val failure =
                runCatching { withRepository(engine) { it.getPublicationMetrics() } }
                    .exceptionOrNull()

            assertTrue(failure is IllegalStateException)
            assertEquals("El servidor no devolvió el total de misiones.", failure?.message)
        }

    private suspend fun <T> withRepository(
        engine: MetricsEngine,
        run: suspend (AdminRepositoryImpl) -> T,
    ): T {
        val client =
            createSupabaseClient("https://example.invalid", "test-key") {
                httpEngine = engine
                install(Postgrest)
            }
        return try {
            run(AdminRepositoryImpl(client))
        } finally {
            client.close()
            engine.close()
        }
    }

    private class MetricsEngine(private val counts: Map<Pair<String, String?>, Long>) :
        HttpClientEngineBase("publication-metrics-test") {
        override val config = HttpClientEngineConfig()
        override val supportedCapabilities = setOf(HttpTimeout)

        @OptIn(InternalAPI::class)
        override suspend fun execute(data: HttpRequestData): HttpResponseData {
            requests.add(data)
            val count = counts[metricKey(data)]
            return HttpResponseData(
                statusCode = HttpStatusCode.OK,
                requestTime = GMTDate(),
                headers = Headers.build { count?.let { append("Content-Range", "*/$it") } },
                version = HttpProtocolVersion.HTTP_1_1,
                body = ByteReadChannel(""),
                callContext = callContext(),
            )
        }

        val requests = ConcurrentLinkedQueue<HttpRequestData>()
    }

    private companion object {
        val REPORTS = "/rest/v1/moderation_reports" to null
        val COUNTS =
            mapOf(
                ("/rest/v1/missions" to "in.(Publicada)") to 2_500L,
                ("/rest/v1/missions" to "in.(Completada)") to 420L,
                ("/rest/v1/missions" to "in.(Publicada,Asignada,En progreso)") to 3_100L,
                REPORTS to 14L,
            )

        fun metricKey(request: HttpRequestData): Pair<String, String?> {
            return request.url.encodedPath to request.url.parameters["status"]
        }
    }
}
