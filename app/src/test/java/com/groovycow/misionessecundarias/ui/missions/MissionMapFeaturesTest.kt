package com.groovycow.misionessecundarias.ui.missions

import com.groovycow.misionessecundarias.domain.model.Mission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Point

class MissionMapFeaturesTest {
    @Test
    fun featuresPreserveMissionIdentityAndLongitudeLatitudeOrder() {
        val features =
            missionMapFeatures(
                listOf(mission("a", "SRID=4326;POINT(-76.53 3.45)"), mission("b", "POINT Z(-76.53 3.45 10)")),
            ).features().orEmpty()

        assertEquals(listOf("a", "b"), features.map { it.getStringProperty("mission_id") })
        assertEquals(listOf(Point.fromLngLat(-76.53, 3.45), Point.fromLngLat(-76.53, 3.45)), features.map { it.geometry() })
    }

    @Test
    fun missionsWithoutUsableCoordinatesAreOmitted() {
        val missions = listOf(mission("remote", null), mission("bad", "POINT(0 95)"), mission("invalid", "text"))

        assertTrue(missionMapFeatures(missions).features().orEmpty().isEmpty())
    }

    private fun mission(
        id: String,
        location: String?,
    ) = Mission(
        id = id,
        publisherId = "publisher",
        title = id,
        description = "",
        modality = "campo",
        location = location,
        maxParticipants = 1,
        status = "Publicada",
    )
}
