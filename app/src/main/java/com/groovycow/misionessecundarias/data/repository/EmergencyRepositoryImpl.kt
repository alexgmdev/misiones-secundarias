package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.model.PanicAlert
import com.groovycow.misionessecundarias.domain.repository.EmergencyRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Alertas de pánico sobre los RPC `send_panic_alert` y `get_open_panic_alerts` de Supabase. */
class EmergencyRepositoryImpl(
    private val supabase: SupabaseClient,
) : EmergencyRepository {
    override suspend fun sendPanicAlert(
        missionId: String,
        location: DeviceLocation?,
    ): String =
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc(
                    "send_panic_alert",
                    buildJsonObject {
                        put("p_mission_id", missionId)
                        put("p_latitude", location?.latitude)
                        put("p_longitude", location?.longitude)
                        put("p_accuracy_m", location?.accuracyMeters)
                    },
                ).decodeAs<String>()
            } catch (exception: RestException) {
                throw PanicErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }

    override suspend fun getOpenPanicAlerts(): List<PanicAlert> =
        withContext(Dispatchers.IO) {
            try {
                supabase.postgrest.rpc("get_open_panic_alerts").decodeList<PanicAlertDto>().map { it.toDomain() }
            } catch (exception: RestException) {
                throw PanicErrorMapper.map("${exception.error} ${exception.description.orEmpty()}", exception)
            }
        }
}

/** Fila que devuelve `get_open_panic_alerts()`. */
@Serializable
private data class PanicAlertDto(
    val id: String,
    @SerialName("mission_id") val missionId: String,
    @SerialName("mission_title") val missionTitle: String,
    @SerialName("user_id") val userId: String,
    @SerialName("user_name") val userName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("accuracy_m") val accuracyM: Float? = null,
    @SerialName("created_at") val createdAt: String,
) {
    fun toDomain() = PanicAlert(id, missionId, missionTitle, userId, userName, latitude, longitude, accuracyM, createdAt)
}
