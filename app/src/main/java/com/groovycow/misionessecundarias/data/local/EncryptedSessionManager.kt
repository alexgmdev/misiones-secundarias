package com.groovycow.misionessecundarias.data.local

import android.content.Context
import android.util.Log
import io.github.jan.supabase.gotrue.SessionManager
import io.github.jan.supabase.gotrue.user.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.UUID

internal class EncryptedSessionManager(
    context: Context,
    private val previous: SessionManager,
    endpoint: String,
) : SessionManager {
    private val projectId = UUID.nameUUIDFromBytes(endpoint.trimEnd('/').encodeToByteArray())
    private val file = EncryptedLocalFile(File(context.noBackupFilesDir, "supabase-session-$projectId"), "misiones.auth.session.$projectId")
    private val mutex = Mutex()
    private val json = Json { encodeDefaults = true }

    override suspend fun saveSession(session: UserSession) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                persist(session)
                previous.deleteSession()
            }
        }

    override suspend fun loadSession(): UserSession? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val stored = file.read()?.let { json.decodeFromString<UserSession>(it.decodeToString()) }
                    val session = stored ?: previous.loadSession()?.also { persist(it) }
                    if (session != null) previous.deleteSession()
                    session
                } catch (_: GeneralSecurityException) {
                    unreadableSession()
                } catch (_: IOException) {
                    unreadableSession()
                } catch (_: IllegalArgumentException) {
                    unreadableSession()
                }
            }
        }

    override suspend fun deleteSession() =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                previous.deleteSession()
                file.delete()
            }
        }

    private fun persist(session: UserSession) {
        val bytes = json.encodeToString(session).encodeToByteArray()
        try {
            file.write(bytes)
            if (file.read()?.contentEquals(bytes) != true) throw IOException("Unable to verify encrypted session")
        } finally {
            bytes.fill(0)
        }
    }

    private fun unreadableSession(): UserSession? {
        Log.w("EncryptedSession", "No se pudo restaurar la sesión local")
        return null
    }
}
