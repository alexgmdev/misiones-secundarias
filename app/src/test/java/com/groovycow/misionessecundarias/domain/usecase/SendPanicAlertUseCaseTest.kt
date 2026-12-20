package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.repository.EmergencyRepository
import com.groovycow.misionessecundarias.domain.repository.LocationProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SendPanicAlertUseCaseTest {
    private val repository = mockk<EmergencyRepository>()
    private val locationProvider = mockk<LocationProvider>()
    private val useCase = SendPanicAlertUseCase(repository, locationProvider)

    private val fix = DeviceLocation(3.4516, -76.532, 12.5f)

    @Test
    fun sendsCoordinatesWhenLocationIsAvailable() =
        runTest {
            coEvery { locationProvider.currentLocation() } returns fix
            coEvery { repository.sendPanicAlert("m-1", fix) } returns "alert-1"

            val result = useCase("m-1")

            assertTrue(result.getOrThrow().sentWithLocation)
            coVerify(exactly = 1) { repository.sendPanicAlert("m-1", fix) }
        }

    @Test
    fun sendsWithoutCoordinatesWhenProviderReturnsNull() =
        runTest {
            coEvery { locationProvider.currentLocation() } returns null
            coEvery { repository.sendPanicAlert("m-1", null) } returns "alert-1"

            val result = useCase("m-1")

            assertFalse(result.getOrThrow().sentWithLocation)
            coVerify(exactly = 1) { repository.sendPanicAlert("m-1", null) }
        }

    @Test
    fun sendsWithoutCoordinatesAfterFiveVirtualSecondsWhenProviderHangs() =
        runTest {
            coEvery { locationProvider.currentLocation() } coAnswers {
                delay(60_000)
                fix
            }
            coEvery { repository.sendPanicAlert("m-1", null) } returns "alert-1"

            val result = useCase("m-1")

            assertFalse(result.getOrThrow().sentWithLocation)
            assertEquals(5_000L, testScheduler.currentTime)
        }

    @Test
    fun providerFailureStillSendsWithoutCoordinates() =
        runTest {
            coEvery { locationProvider.currentLocation() } throws IllegalArgumentException("sin gps")
            coEvery { repository.sendPanicAlert("m-1", null) } returns "alert-1"

            assertFalse(useCase("m-1").getOrThrow().sentWithLocation)
        }

    @Test
    fun repositoryErrorBecomesFailure() =
        runTest {
            val error = IllegalStateException("La misión no está en progreso")
            coEvery { locationProvider.currentLocation() } returns null
            coEvery { repository.sendPanicAlert(any(), any()) } throws error

            assertEquals(error, useCase("m-1").exceptionOrNull())
        }

    @Test
    fun cancellationIsRethrown() =
        runTest {
            coEvery { locationProvider.currentLocation() } returns null
            coEvery { repository.sendPanicAlert(any(), any()) } throws CancellationException("cancelada")

            try {
                useCase("m-1")
                fail("Debía relanzar CancellationException")
            } catch (expected: CancellationException) {
                assertEquals("cancelada", expected.message)
            }
        }
}
