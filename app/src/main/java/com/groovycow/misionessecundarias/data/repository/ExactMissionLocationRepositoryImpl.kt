package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocation
import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocationRepository
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class ExactMissionLocationRepositoryImpl(private val supabase: SupabaseClient) : ExactMissionLocationRepository {
    override suspend fun getExactLocation(missionId: String): Result<ExactMissionLocation?> =
        try {
            val row =
                supabase.postgrest
                    .rpc("get_mission_exact_location", buildJsonObject { put("p_mission_id", missionId) })
                    .decodeSingleOrNull<ExactMissionLocationRow>()
            Result.success(row?.toExactLocation())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
}

@Serializable
internal data class ExactMissionLocationRow(
    @SerialName("meeting_point") val meetingPoint: String?,
    val latitude: Double,
    val longitude: Double,
) {
    fun toExactLocation(): ExactMissionLocation {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
        return ExactMissionLocation(GeoPoint(latitude, longitude), meetingPoint)
    }
}
