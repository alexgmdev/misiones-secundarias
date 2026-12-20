package com.groovycow.misionessecundarias.ui.applications

import com.groovycow.misionessecundarias.data.repository.ApplicationStatusDto
import com.groovycow.misionessecundarias.domain.model.Application
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.usecase.ApplyToMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.CheckMissionOwnershipUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkArrivedUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkOnWayUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ApplicationLifecycleTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<ApplicationRepository>()
    private val vm =
        ApplicationViewModel(
            ApplyToMissionUseCase(repo),
            CheckMissionOwnershipUseCase(repo),
            MarkOnWayUseCase(repo),
            MarkArrivedUseCase(repo),
            repo,
        )

    @Test
    fun changingMissionClearsPreviousAttendanceAndPublisherDoesNotQueryAsSolver() {
        coEvery { repo.isCurrentUser("p") } returns false
        coEvery { repo.isCurrentUser("owner") } returns true
        coEvery { repo.getMyApplicationStatus("a") } returns ApplicationStatusDto("1", "Aceptado", true, "2026")
        coEvery { repo.getMyApplicationStatus("b") } returns ApplicationStatusDto("2", "Postulado")
        coEvery { repo.getMyApplicationStatus("c") } returns null
        vm.loadMission("p", "a")
        assertTrue(vm.uiState.value.hasArrived)
        assertTrue(vm.uiState.value.isOnWay)
        assertTrue(vm.uiState.value.isAccepted)
        vm.loadMission("p", "b")
        assertFalse(vm.uiState.value.hasArrived)
        assertFalse(vm.uiState.value.isAccepted)
        assertTrue(vm.uiState.value.wasSubmitted)
        vm.loadMission("p", "c")
        assertEquals(ApplicationUiState(isCheckingOwnership = false, missionId = "c"), vm.uiState.value)
        vm.loadMission("owner", "d")
        assertTrue(vm.uiState.value.isPublisher)
        coVerify(exactly = 0) { repo.getMyApplicationStatus("d") }
    }

    @Test
    fun failedLookupEndsOwnershipCheck() {
        coEvery { repo.isCurrentUser(any()) } throws IOException()
        vm.loadMission("p", "m")
        assertFalse(vm.uiState.value.isCheckingOwnership)
        assertFalse(vm.uiState.value.isPublisher)
    }

    @Test
    fun duplicateApplicationWhilePendingOrSavedIsIgnored() {
        val gate = CompletableDeferred<Application>()
        coEvery { repo.applyToMission("m") } coAnswers { gate.await() }
        vm.applyToMission("m")
        vm.applyToMission("m")
        assertTrue(vm.uiState.value.isSubmitting)
        gate.complete(Application("a", "m", "s", "Postulado", "2026"))
        vm.applyToMission("m")
        assertTrue(vm.uiState.value.wasSubmitted)
        assertFalse(vm.uiState.value.isSubmitting)
        assertNotNull(vm.uiState.value.message)
        vm.dismissMessage()
        assertNull(vm.uiState.value.message)
        coVerify(exactly = 1) { repo.applyToMission("m") }
    }

    @Test
    fun failedApplicationAndArrivalDoNotShowSuccess() {
        coEvery { repo.applyToMission("m") } throws IOException()
        vm.applyToMission("m")
        assertTrue(vm.uiState.value.isError)
        assertFalse(vm.uiState.value.wasSubmitted)
        assertFalse(vm.uiState.value.isSubmitting)
        coEvery { repo.markArrived("m", 3.0, -76.0) } returns Result.failure(IOException())
        vm.markArrived("m", 3.0, -76.0)
        assertTrue(vm.uiState.value.isError)
        assertFalse(vm.uiState.value.hasArrived)
        assertFalse(vm.uiState.value.isUpdatingStatus)
    }
}
