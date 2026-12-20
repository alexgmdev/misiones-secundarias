package com.groovycow.misionessecundarias.domain.util

object LocationValidator {
    private const val MAX_DISTANCE_METERS = 50.0

    fun isWithinRange(
        userLat: Double,
        userLon: Double,
        missionWkt: String?,
        maxDistanceMeters: Double = MAX_DISTANCE_METERS,
    ): Boolean {
        val missionPoint = GeoUtils.parseWktPoint(missionWkt) ?: return false
        return isWithinRange(userLat, userLon, missionPoint, maxDistanceMeters)
    }

    fun isWithinRange(
        userLat: Double,
        userLon: Double,
        missionPoint: GeoPoint,
        maxDistanceMeters: Double = MAX_DISTANCE_METERS,
    ): Boolean {
        val distanceKm = GeoUtils.calculateDistanceInKm(userLat, userLon, missionPoint.latitude, missionPoint.longitude)
        return distanceKm * 1000.0 <= maxDistanceMeters
    }
}
