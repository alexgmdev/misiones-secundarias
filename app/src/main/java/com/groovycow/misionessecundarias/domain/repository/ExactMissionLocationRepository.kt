package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.util.GeoPoint

data class ExactMissionLocation(
    val point: GeoPoint,
    val meetingPoint: String?,
)

fun interface ExactMissionLocationRepository {
    suspend fun getExactLocation(missionId: String): Result<ExactMissionLocation?>
}
