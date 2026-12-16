package com.groovycow.misionessecundarias.testutil

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.user.UserSession
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.util.InternalAPI
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.concurrent.ConcurrentLinkedQueue

/** Transporte en memoria. Ninguna solicitud puede salir a la red. */
internal class LocalSupabase : HttpClientEngineBase("supabase-unit") {
    override val config = HttpClientEngineConfig()
    override val supportedCapabilities = setOf(HttpTimeout)
    private val responses = ConcurrentLinkedQueue<Pair<HttpStatusCode, String>>()
    val requests = mutableListOf<HttpRequestData>()
    val client =
        createSupabaseClient("https://example.invalid", "test-key") {
            httpEngine = this@LocalSupabase
            install(Postgrest)
            install(Functions)
            install(Auth) {
                autoLoadFromStorage = false
                autoSaveToStorage = false
                alwaysAutoRefresh = false
                enableLifecycleCallbacks = false
                sessionManager = mockk(relaxed = true)
                codeVerifierCache = mockk(relaxed = true)
            }
        }

    fun reply(vararg bodies: String) {
        bodies.forEach { responses.add(HttpStatusCode.OK to it) }
    }

    fun deny(message: String) {
        responses.add(HttpStatusCode.Forbidden to """{"code":"42501","message":"$message"}""")
    }

    fun checkRequest(
        method: String,
        resource: String,
        vararg filters: Pair<String, String>,
    ) {
        val request = requests.last()
        assertEquals(method, request.method.value)
        assertEquals("/rest/v1/$resource", request.url.encodedPath)
        filters.forEach { (key, value) -> assertEquals(key, value, request.url.parameters[key]) }
    }

    fun body() = Json.parseToJsonElement((requests.last().body as OutgoingContent.ByteArrayContent).bytes().decodeToString())

    fun verifyConsumed() = assertTrue("Faltaron solicitudes previstas", responses.isEmpty())

    @OptIn(InternalAPI::class)
    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        requests.add(data)
        val (status, content) = checkNotNull(responses.poll()) { "Solicitud inesperada: ${data.url.encodedPath}" }
        return HttpResponseData(
            statusCode = status,
            requestTime = GMTDate(),
            headers = Headers.build { append(HttpHeaders.ContentType, "application/json") },
            version = HttpProtocolVersion.HTTP_1_1,
            body = ByteReadChannel(content),
            callContext = callContext(),
        )
    }
}

internal fun repositoryTest(
    user: String? = "owner",
    block: suspend LocalSupabase.(SupabaseClient) -> Unit,
) = runTest {
    val server = LocalSupabase()
    try {
        val client = server.client
        if (user != null) {
            val session =
                Json.decodeFromString<UserSession>(
                    """{"access_token":"local","refresh_token":"local","token_type":"bearer","expires_in":3600,
                       "user":{"id":"$user","aud":"authenticated","app_metadata":{},"user_metadata":{}}}""",
                )
            client.auth.importSession(session)
        }
        server.block(client)
        server.verifyConsumed()
    } finally {
        server.client.close()
        server.close()
    }
}
