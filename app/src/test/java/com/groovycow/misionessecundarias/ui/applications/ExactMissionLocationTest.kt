package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.data.repository.ApplicationStatusDto
import com.groovycow.misionessecundarias.data.repository.ExactMissionLocationRow
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocation
import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocationRepository
import com.groovycow.misionessecundarias.domain.usecase.CheckMissionOwnershipUseCase
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.domain.util.LocationValidator
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ExactMissionLocationTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val ownership = mockk<CheckMissionOwnershipUseCase>()
    private val applications = mockk<ApplicationRepository>()
    private val locations = mockk<ExactMissionLocationRepository>()
    private val model = ApplicationViewModel(mockk(), ownership, mockk(), mockk(), applications, locations)
    private val point = GeoPoint(3.4516, -76.532)
    private val exact = ExactMissionLocation(point, "Calle 5 # 10-20, Cali")

    @Test
    fun acceptedParticipantReadsOnlyTheCurrentMission() =
        runTest {
            coEvery { ownership("publisher") } returns Result.success(false)
            coEvery { applications.getMyApplicationStatus("current") } returns ApplicationStatusDto("a", "Aceptado")
            coEvery { locations.getExactLocation("current") } returns Result.success(exact)

            model.loadMission("publisher", "current")

            assertNull(model.getExactLocation("other").getOrThrow())
            assertEquals(exact, model.getExactLocation("current").getOrThrow())
            coVerify(exactly = 1) { locations.getExactLocation(any()) }
        }

    @Test
    fun pendingRejectedAndUnaffiliatedUsersDoNotQueryExactLocation() =
        runTest {
            coEvery { ownership("publisher") } returns Result.success(false)
            coEvery { applications.getMyApplicationStatus("pending") } returns ApplicationStatusDto("p", "Postulado")
            coEvery { applications.getMyApplicationStatus("rejected") } returns ApplicationStatusDto("r", "Rechazado")
            coEvery { applications.getMyApplicationStatus("visitor") } returns null

            listOf("pending", "rejected", "visitor").forEach { missionId ->
                model.loadMission("publisher", missionId)
                assertNull(model.getExactLocation(missionId).getOrThrow())
            }

            coVerify(exactly = 0) { locations.getExactLocation(any()) }
        }

    @Test
    fun publisherDoesNotUseTheParticipantEndpoint() =
        runTest {
            coEvery { ownership("publisher") } returns Result.success(true)

            model.loadMission("publisher", "current")

            assertNull(model.getExactLocation("current").getOrThrow())
            coVerify(exactly = 0) { locations.getExactLocation(any()) }
        }

    @Test
    fun rpcCoordinatesKeepLatitudeAndLongitudeInOrder() {
        val decoded = ExactMissionLocationRow(exact.meetingPoint, point.latitude, point.longitude).toExactLocation()

        assertEquals(exact, decoded)
        assertTrue(LocationValidator.isWithinRange(point.latitude, point.longitude, decoded.point))
        assertFalse(LocationValidator.isWithinRange(3.45, -76.53, decoded.point))
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedCoordinatesCannotBecomeAMapMarker() {
        ExactMissionLocationRow(null, 120.0, point.longitude).toExactLocation()
    }
}
