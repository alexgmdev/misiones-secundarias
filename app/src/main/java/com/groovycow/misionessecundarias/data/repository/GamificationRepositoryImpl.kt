package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.PublicProgress
import com.groovycow.misionessecundarias.domain.repository.GamificationRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.cancellation.CancellationException

/**
 * Implementación de [GamificationRepository] sobre los RPC de Supabase (HU-081).
 *
 * Si el SQL aún no está aplicado, el progreso propio se resuelve como [PlayerProgress.EMPTY] y el
 * progreso público de otros usuarios como mapa vacío.
 *
 * @property supabase Cliente de Supabase.
 * @property errorMapper Traductor de errores a mensajes en español.
 */
class GamificationRepositoryImpl(
    private val supabase: SupabaseClient,
    private val errorMapper: GamificationErrorMapper = GamificationErrorMapper(),
) : GamificationRepository {
    @Suppress("SwallowedException")
    override suspend fun getMyProgress(): PlayerProgress =
        try {
            io {
                supabase.postgrest.rpc("get_my_progress").decodeList<ProgressDto>().firstOrNull()?.toProgress() ?: PlayerProgress.EMPTY
            }
        } catch (e: MissingBackendException) {
            PlayerProgress.EMPTY
        }

    override suspend fun markXpSeen(upToXp: Int) =
        io {
            supabase.postgrest.rpc("mark_xp_seen", buildJsonObject { put("p_up_to_xp", upToXp) })
            Unit
        }

    override suspend fun equipFrame(frame: CollectibleFrame) =
        io {
            supabase.postgrest.rpc("equip_frame", buildJsonObject { put("p_code", frame.code) })
            Unit
        }

    override suspend fun unequipFrame() =
        io {
            supabase.postgrest.rpc("unequip_frame")
            Unit
        }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun getPublicProgress(userIds: List<String>): Map<String, PublicProgress> {
        if (userIds.isEmpty()) return emptyMap()
        return try {
            io {
                supabase.from(TABLE)
                    .select(columns = Columns.raw("id,xp_total,equipped_frame")) { filter { isIn("id", userIds) } }
                    .decodeList<PublicProgressDto>()
                    .associate { it.id to it.toPublicProgress() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /** Ejecuta [block] en IO; los fallos del SDK se traducen vía [errorMapper] y el SQL ausente se señala aparte. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun <T> io(block: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: RestException) {
                val body = e.description ?: e.error
                if (errorMapper.isMissingBackend(body, e.statusCode)) throw MissingBackendException()
                throw errorMapper.mapRest(body, e.statusCode)
            } catch (e: Exception) {
                throw errorMapper.mapTransport(e)
            }
        }

    /** Señal interna: el SQL de HU-081 no está aplicado en el servidor. */
    private class MissingBackendException : RuntimeException()

    private companion object {
        const val TABLE = "profiles"
    }
}

@Serializable
private data class ProgressDto(
    @SerialName("xp_total") val xpTotal: Int = 0,
    @SerialName("equipped_frame") val equippedFrame: String? = null,
    @SerialName("unseen_xp_before") val unseenXpBefore: Int? = null,
) {
    fun toProgress() = PlayerProgress(xpTotal, CollectibleFrame.fromCode(equippedFrame), unseenXpBefore)
}

@Serializable
private data class PublicProgressDto(
    val id: String,
    @SerialName("xp_total") val xpTotal: Int = 0,
    @SerialName("equipped_frame") val equippedFrame: String? = null,
) {
    fun toPublicProgress() = PublicProgress(id, xpTotal, CollectibleFrame.fromCode(equippedFrame))
}
