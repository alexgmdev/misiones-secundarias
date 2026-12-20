package com.groovycow.misionessecundarias.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class GamificationErrorMapperTest {
    private val mapper = GamificationErrorMapper()

    @Test
    fun lockedFrameMessageSurfacesFromP0001() {
        val body = """{"code":"P0001","message":"Este marco aún está bloqueado"}"""
        assertEquals("Este marco aún está bloqueado", mapper.mapRest(body, 400).message)
    }

    @Test
    fun unknownFrameMessageSurfacesFromP0001() {
        val body = """{"code":"P0001","message":"Marco no disponible"}"""
        assertEquals("Marco no disponible", mapper.mapRest(body, 400).message)
    }

    @Test
    fun unknownP0001MapsToGenericMessage() {
        val body = """{"code":"P0001","message":"otra cosa interna"}"""
        assertEquals(GamificationErrorMapper.GENERIC_MESSAGE, mapper.mapRest(body, 400).message)
    }

    @Test
    fun forbiddenMapsToSessionMessage() {
        assertEquals(GamificationErrorMapper.SESSION_MESSAGE, mapper.mapRest("""{"code":"42501"}""", 403).message)
        assertEquals(GamificationErrorMapper.SESSION_MESSAGE, mapper.mapRest(null, 401).message)
    }

    @Test
    fun missingFunctionMapsToGenericMessage() {
        val body = """{"code":"PGRST202","message":"Could not find the function public.get_my_progress"}"""
        assertEquals(GamificationErrorMapper.GENERIC_MESSAGE, mapper.mapRest(body, 404).message)
    }

    @Test
    fun missingBackendIsDetected() {
        assertTrue(mapper.isMissingBackend("""{"code":"PGRST202"}""", 404))
        assertTrue(mapper.isMissingBackend("""{"code":"42883"}""", 404))
        assertTrue(mapper.isMissingBackend("""{"code":"42703","message":"column xp_total does not exist"}""", 400))
        assertTrue(mapper.isMissingBackend(null, 404))
        assertFalse(mapper.isMissingBackend("""{"code":"P0001"}""", 400))
        assertFalse(mapper.isMissingBackend(null, 500))
    }

    @Test
    fun networkFailuresMapToConnectionMessage() {
        assertEquals(GamificationErrorMapper.NO_CONNECTION_MESSAGE, mapper.mapTransport(IOException("x")).message)
        assertEquals(
            GamificationErrorMapper.NO_CONNECTION_MESSAGE,
            mapper.mapTransport(RuntimeException(SocketTimeoutException())).message,
        )
    }

    @Test
    fun unknownTransportFailureMapsToGenericMessage() {
        assertEquals(GamificationErrorMapper.GENERIC_MESSAGE, mapper.mapTransport(IllegalStateException("x")).message)
    }
}
