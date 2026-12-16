package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CapacityPolicy
import com.groovycow.misionessecundarias.domain.model.CreateMissionDraft
import com.groovycow.misionessecundarias.domain.model.MissionDetailsUpdate
import com.groovycow.misionessecundarias.domain.model.MissionModality
import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class MissionPersistenceTest {
    @Test
    fun deletionIsScopedToOwnedDrafts() =
        repositoryTest { client ->
            reply("""[{"id":"m"}]""")
            MissionRepositoryImpl(client).deleteMissionDraft("m")
            checkRequest("DELETE", "missions", "id" to "eq.m", "publisher_id" to "eq.owner", "status" to "eq.Borrador")
            assertEquals(1, requests.size)
        }

    @Test
    fun fieldDraftNormalizesInputsAndKeepsLongitudeFirst() =
        repositoryTest { client ->
            reply("""[{"id":"m"}]""")
            val result = MissionRepositoryImpl(client).createMission(fieldDraft)
            checkRequest("POST", "missions", "select" to "id")
            assertEquals("m", result.id)
            assertEquals("owner", result.publisherId)
            assertEquals("Borrador", result.status)
            assertEquals("Encuentro", result.title)
            assertEquals("SRID=4326;POINT(-76.5 3.4)", result.location)
            assertEquals("Parque", result.meetingPoint)
            assertEquals("lista_espera", result.capacityPolicy)
            assertEquals("Cultura", result.category)
            assertEquals("Agua", result.reward)
            assertNotNull(result.dateTime)
        }

    @Test
    fun remoteConsensusDoesNotLeakOldLocationOrDate() =
        repositoryTest { client ->
            reply("""[{"id":"m"}]""")
            val draft = fieldDraft.copy(modality = MissionModality.REMOTA, consensusDate = true, category = " ", reward = "")
            val result = MissionRepositoryImpl(client).createMission(draft)
            assertTrue(result.consensusDate)
            assertNull(result.reward)
            assertNull(result.category)
            assertNull(result.meetingPoint)
            assertNull(result.location)
            assertNull(result.dateTime)
        }

    @Test
    fun incompleteFieldDraftDoesNotSendRequests() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            listOf(
                fieldDraft.copy(latitude = null),
                fieldDraft.copy(longitude = null),
                fieldDraft.copy(date = null),
                fieldDraft.copy(time = null),
            ).forEach { draft ->
                assertTrue(runCatching { repo.createMission(draft) }.exceptionOrNull() is IllegalArgumentException)
            }
            assertTrue(requests.isEmpty())
        }

    @Test
    fun draftUpdatePreservesOwnershipAndPolicy() =
        repositoryTest { client ->
            reply(mission("Borrador"))
            val result = MissionRepositoryImpl(client).updateMissionDraft("m", fieldDraft)
            assertEquals("m", result.id)
            checkRequest("PATCH", "missions", "id" to "eq.m", "status" to "eq.Borrador", "publisher_id" to "eq.owner")
            val fields = body().jsonObject
            assertFalse("publisher_id" in fields)
            assertEquals("lista_espera", fields.getValue("capacity_policy").jsonPrimitive.content)
            assertEquals("false", fields.getValue("consensus_date").jsonPrimitive.content)
        }

    @Test
    fun missingDraftRefusesUpdateAndDelete() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply("[]", "[]")
            assertTrue(runCatching { repo.updateMissionDraft("m", fieldDraft) }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.deleteMissionDraft("m") }.exceptionOrNull() is IllegalStateException)
        }

    @Test
    fun publishedAndPersonalListsUseDistinctFilters() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply(mission("Publicada"), mission("Borrador"), "[]", mission("Publicada"), "[]")
            assertEquals("m", repo.getPublishedMissions().single().id)
            checkRequest("GET", "public_missions", "status" to "eq.Publicada")
            assertEquals("Borrador", repo.getMyDrafts().single().status)
            checkRequest("GET", "public_missions", "publisher_id" to "eq.owner", "status" to "eq.Borrador")
            assertTrue(repo.getMyMissions().isEmpty())
            checkRequest("GET", "missions", "publisher_id" to "eq.owner")
            assertEquals("Taller", repo.getMissionById("m")?.title)
            checkRequest("GET", "public_missions", "id" to "eq.m")
            assertNull(repo.getMissionById("missing"))
        }

    @Test
    fun publishedEditsAreLimitedToOwnerAndConfirmDate() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            val update = MissionDetailsUpdate("Taller", "Texto", "Materiales")
            reply(mission("Publicada"), mission("Publicada"), "[]", "[]")
            assertEquals("Taller", repo.updateMissionDetails("m", update).title)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "eq.Publicada")
            assertEquals("Materiales", body().jsonObject.getValue("requirements").jsonPrimitive.content)
            val date = "2030-02-01T15:00:00Z"
            assertEquals("m", repo.updateMissionDate("m", date).id)
            assertEquals("false", body().jsonObject.getValue("consensus_date").jsonPrimitive.content)
            assertEquals(date, body().jsonObject.getValue("date_time").jsonPrimitive.content)
            assertTrue(runCatching { repo.updateMissionDate("missing", date) }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.updateMissionDetails("missing", update) }.exceptionOrNull() is IllegalStateException)
        }

    @Test
    fun codeIsRequestedForSelectedMission() =
        repositoryTest { client ->
            reply("\"ABCD\"")
            assertEquals("ABCD", MissionRepositoryImpl(client).generateVerificationCode("m"))
            checkRequest("POST", "rpc/issue_mission_completion_code")
            assertEquals("m", body().jsonObject.getValue("p_mission_id").jsonPrimitive.content)
        }

    @Test
    fun ownerActionsRequireSession() =
        repositoryTest(user = null) { client ->
            val failure = runCatching { MissionRepositoryImpl(client).getMyMissions() }.exceptionOrNull()
            assertTrue(failure is MissionSessionRequiredException)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun publishChecksSourceAndAcceptsOnlyMatchingRetries() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply(mission("Publicada"), "[]", mission("Publicada"), "[]", mission("Suspendida"), "[]", "[]")
            assertEquals("Publicada", repo.publishMission("m").status)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "eq.Borrador")
            assertEquals("Publicada", body().jsonObject.getValue("status").jsonPrimitive.content)
            assertEquals("Publicada", repo.publishMission("m").status)
            checkRequest("GET", "missions", "id" to "eq.m", "publisher_id" to "eq.owner")
            assertTrue(runCatching { repo.publishMission("m") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.publishMission("missing") }.exceptionOrNull() is IllegalStateException)
        }

    @Test
    fun startChecksSourceAndAcceptsOnlyMatchingRetries() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply(mission("En progreso"), "[]", mission("En progreso"), "[]", mission("Suspendida"), "[]", "[]")
            assertEquals("En progreso", repo.startMission("m").status)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "in.(Publicada,Asignada)")
            assertEquals("En progreso", body().jsonObject.getValue("status").jsonPrimitive.content)
            assertEquals("En progreso", repo.startMission("m").status)
            checkRequest("GET", "missions", "id" to "eq.m", "publisher_id" to "eq.owner")
            assertTrue(runCatching { repo.startMission("m") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.startMission("missing") }.exceptionOrNull() is IllegalStateException)
        }

    @Test
    fun completeChecksSourceAndAcceptsOnlyMatchingRetries() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply(mission("Completada"), "[]", mission("Completada"), "[]", mission("Suspendida"), "[]", "[]")
            assertEquals("Completada", repo.completeMission("m").status)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "eq.En progreso")
            assertEquals("Completada", body().jsonObject.getValue("status").jsonPrimitive.content)
            assertEquals("Completada", repo.completeMission("m").status)
            checkRequest("GET", "missions", "id" to "eq.m", "publisher_id" to "eq.owner")
            assertTrue(runCatching { repo.completeMission("m") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.completeMission("missing") }.exceptionOrNull() is IllegalStateException)
        }

    @Test
    fun cancelChecksSourceAndAcceptsOnlyMatchingRetries() =
        repositoryTest { client ->
            val repo = MissionRepositoryImpl(client)
            reply(mission("Cancelada"), "[]", mission("Cancelada"), "[]", mission("Suspendida"), "[]", "[]")
            assertEquals("Cancelada", repo.cancelMission("m").status)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "in.(Publicada,Asignada)")
            assertEquals("Cancelada", body().jsonObject.getValue("status").jsonPrimitive.content)
            assertEquals("Cancelada", repo.cancelMission("m").status)
            checkRequest("GET", "missions", "id" to "eq.m", "publisher_id" to "eq.owner")
            assertTrue(runCatching { repo.cancelMission("m") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { repo.cancelMission("missing") }.exceptionOrNull() is IllegalStateException)
        }

    private fun mission(status: String) =
        """[{"id":"m","publisher_id":"owner","title":"Taller","description":"Texto",
            "status":"$status","modality":"remota","max_participants":2}]"""

    private val fieldDraft =
        CreateMissionDraft(
            title = " Encuentro ",
            description = " Actividad ",
            requirements = " Ninguno ",
            category = " Cultura ",
            reward = " Agua ",
            modality = MissionModality.CAMPO,
            date = LocalDate.of(2030, 1, 2),
            time = LocalTime.NOON,
            meetingPoint = " Parque ",
            latitude = 3.4,
            longitude = -76.5,
            maxParticipants = 2,
            capacityPolicy = CapacityPolicy.LISTA_ESPERA,
        )
}
