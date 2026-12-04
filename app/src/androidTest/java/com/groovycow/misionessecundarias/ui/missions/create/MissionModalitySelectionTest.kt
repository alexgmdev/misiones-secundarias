package com.groovycow.misionessecundarias.ui.missions.create

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.groovycow.misionessecundarias.domain.model.CreateMissionDraft
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeleteMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyDraftsUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.validation.MissionDraftValidator
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class MissionModalitySelectionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsModalityChoicesBeforeAnyMissionForm() {
        setMissionScreen()

        composeTestRule.onNodeWithText("¿Qué tipo de misión quieres crear?").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Punto de encuentro").assertCountEquals(0)
    }

    @Test
    fun selectingFieldMissionShowsMeetingPointAndCoordinates() {
        setMissionScreen()

        composeTestRule.onNodeWithText("Misión de Campo").performClick()
        composeTestRule.onNodeWithText("Punto de encuentro").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Latitud").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Longitud").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectingRemoteMissionHidesPhysicalLocationFields() {
        setMissionScreen()

        composeTestRule.onNodeWithText("Misión Remota").performClick()

        composeTestRule.onNodeWithText("Misión Remota").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Punto de encuentro").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Latitud").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Longitud").assertCountEquals(0)
    }

    @Test
    fun showsTheAccountDraftsBelowTheModalitySelector() {
        setMissionScreen(UnusedMissionRepository(mutableListOf(draft)))

        composeTestRule.onNodeWithText("Tus borradores").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(draft.title).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectingADraftPrefillsTheFormForEditing() {
        setMissionScreen(UnusedMissionRepository(mutableListOf(draft)))

        composeTestRule.onNodeWithText(draft.title).performScrollTo().performClick()

        composeTestRule.onNodeWithText("Editar borrador").assertIsDisplayed()
        composeTestRule.onNodeWithText("Guardar cambios").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun deletingADraftRequiresConfirmationAndRemovesIt() {
        setMissionScreen(UnusedMissionRepository(mutableListOf(draft)))

        composeTestRule.onNodeWithContentDescription("Eliminar borrador").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Eliminar borrador").assertIsDisplayed()
        composeTestRule.onNodeWithText("Eliminar").performClick()

        composeTestRule.onAllNodesWithText(draft.title).assertCountEquals(0)
    }

    private fun setMissionScreen(repository: MissionRepository = UnusedMissionRepository()) {
        val clock = Clock.fixed(Instant.parse("2026-11-05T17:00:00Z"), ZoneId.of("America/Bogota"))
        val createMissionViewModel =
            CreateMissionViewModel(
                CreateMissionUseCase(repository),
                UpdateMissionDraftUseCase(repository),
                GetMyDraftsUseCase(repository),
                DeleteMissionDraftUseCase(repository),
                MissionDraftValidator(clock),
            )
        composeTestRule.setContent {
            MaterialTheme {
                CreateMissionScreen(
                    onBack = {},
                    onDraftSaved = {},
                    viewModel = createMissionViewModel,
                )
            }
        }
    }

    private companion object {
        val draft =
            Mission(
                id = "draft-1",
                publisherId = "publisher-id",
                title = "Siembra en Parque Dog",
                description = "Jornada de siembra comunitaria",
                category = null,
                requirements = "Guantes",
                modality = "campo",
                dateTime = "2026-12-15T10:00:00-05:00",
                location = "POINT(-76.53 3.45)",
                meetingPoint = "Parque Dog Cali",
                reward = null,
                maxParticipants = 2,
                status = "Borrador",
                publisherProfile = null,
            )
    }
}

private class UnusedMissionRepository(
    private val drafts: MutableList<Mission> = mutableListOf(),
) : MissionRepository {
    override suspend fun createMission(draft: CreateMissionDraft): Mission = error("No se espera guardar misiones en esta prueba")

    override suspend fun updateMissionDraft(
        id: String,
        draft: CreateMissionDraft,
    ): Mission = error("No se espera actualizar borradores en esta prueba")

    override suspend fun deleteMissionDraft(id: String) {
        drafts.removeAll { it.id == id }
    }

    override suspend fun getMyDrafts(): List<Mission> = drafts.toList()

    override suspend fun publishMission(id: String): Mission = error("No se espera publicar misiones en esta prueba")

    override suspend fun startMission(id: String): Mission = error("No se espera iniciar misiones en esta prueba")

    override suspend fun completeMission(id: String): Mission = error("No se espera completar misiones en esta prueba")

    override suspend fun updateMissionDetails(
        id: String,
        update: com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate,
    ): Mission = error("No se espera editar misiones en esta prueba")

    override suspend fun updateMissionDate(
        id: String,
        dateTime: String,
    ): Mission = error("No se espera cambiar la fecha en esta prueba")

    override suspend fun getMyMissions(): List<Mission> = emptyList()

    override suspend fun getPublishedMissions(): List<Mission> = emptyList()

    override suspend fun getMissionById(id: String): Mission? = null

    override suspend fun generateVerificationCode(id: String): String = error("No se espera generar códigos en esta prueba")
}
