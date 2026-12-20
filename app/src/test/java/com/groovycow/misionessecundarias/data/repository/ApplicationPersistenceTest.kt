package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.ApplicationDecision
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class ApplicationPersistenceTest {
    @Test
    fun ownerMustBeVerifiedBeforeApplicantsAreListed() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply(
                "[]",
                id,
                """[{"id":"a","mission_id":"m","solver_id":"s","status":"Postulado","applied_at":"2026",
                   "applicant":{"full_name":"Ana"}}]""",
            )
            assertTrue(runCatching { repo.getMissionApplicants("other") }.exceptionOrNull() is IllegalStateException)
            checkRequest("GET", "missions", "publisher_id" to "eq.owner", "id" to "eq.other")
            assertEquals("Ana", repo.getMissionApplicants("m").single().profile.fullName)
            checkRequest("GET", "applications", "mission_id" to "eq.m")
        }

    @Test
    fun lastPlaceClosesApplicationsOnlyForClosingPolicy() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply(target(), "[]", id, "", target(policy = "lista_espera"), "[]", id)
            repo.updateApplicationStatus("a", ApplicationDecision.ACCEPT)
            checkRequest("PATCH", "missions", "publisher_id" to "eq.owner", "status" to "eq.Publicada")
            assertEquals("Asignada", body().jsonObject.getValue("status").jsonPrimitive.content)
            repo.updateApplicationStatus("a", ApplicationDecision.ACCEPT)
            checkRequest("PATCH", "applications", "id" to "eq.a", "status" to "eq.Postulado")
            assertEquals("Aceptado", body().jsonObject.getValue("status").jsonPrimitive.content)
        }

    @Test
    fun freePlacesKeepMissionOpen() =
        repositoryTest { client ->
            reply(target(max = 2), "[]", id)
            ApplicationRepositoryImpl(client).updateApplicationStatus("a", ApplicationDecision.ACCEPT)
            checkRequest("PATCH", "applications", "id" to "eq.a")
            assertEquals(3, requests.size)
        }

    @Test
    fun rejectionIsAllowedOnAssignedMissions() =
        repositoryTest { client ->
            reply(target(status = "Asignada"), id)
            ApplicationRepositoryImpl(client).updateApplicationStatus("a", ApplicationDecision.REJECT)
            checkRequest("PATCH", "applications", "status" to "eq.Postulado")
            assertEquals("Rechazado", body().jsonObject.getValue("status").jsonPrimitive.content)
        }

    @Test
    fun invalidDecisionsNeverWrite() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply("[]", target(owner = "other"), target(current = "Aceptado"), target(status = "Asignada"), target(), id)
            repeat(5) {
                val failure = runCatching { repo.updateApplicationStatus("a", ApplicationDecision.ACCEPT) }.exceptionOrNull()
                assertTrue(failure is IllegalStateException)
            }
            reply(target(status = "Completada"))
            assertTrue(runCatching { repo.updateApplicationStatus("a", ApplicationDecision.REJECT) }.isFailure)
            assertTrue(requests.all { it.method.value == "GET" })
        }

    @Test
    fun concurrentDecisionDoesNotCloseMission() =
        repositoryTest { client ->
            reply(target(), "[]", "[]")
            val failure = runCatching { ApplicationRepositoryImpl(client).updateApplicationStatus("a", ApplicationDecision.ACCEPT) }
            assertTrue(failure.exceptionOrNull()?.message.orEmpty().contains("cambió"))
            assertEquals(3, requests.size)
        }

    @Test
    fun acceptedAndPendingApplicationsCanBeWithdrawnBeforeStart() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply(cancellable(), "", cancellable("Aceptado", "Asignada", "2999-01-01T00:00:00Z"), "")
            repeat(2) {
                repo.cancelApplication("a")
                checkRequest("DELETE", "applications", "id" to "eq.a", "solver_id" to "eq.owner")
            }
        }

    @Test
    fun withdrawalDoesNotDeleteWhenAuthorizationOrDatesFail() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply(
                "[]",
                cancellable("Rechazado"),
                cancellable(status = "En progreso"),
                cancellable(date = "invalid"),
                cancellable(date = "2001-01-01T00:00:00Z"),
            )
            repeat(5) {
                assertTrue(runCatching { repo.cancelApplication("a") }.exceptionOrNull() is IllegalStateException)
            }
            assertTrue(requests.all { it.method.value == "GET" })
        }

    @Test
    fun preventsSelfApplicationDuplicatesAndScheduleCollisions() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply(
                "[]",
                available(owner = "owner"),
                available(status = "Completada"),
                available(),
                application,
                available(),
                "[]",
                """[{"missions":{"date_time":"2030-01-01T05:00:00-05:00"}}]""",
                available(date = "unknown"),
                "[]",
                """[{"missions":{"date_time":"unknown"}}]""",
            )
            repeat(6) {
                assertTrue(runCatching { repo.applyToMission("m") }.exceptionOrNull() is IllegalStateException)
            }
            assertTrue(requests.all { it.method.value == "GET" })
        }

    @Test
    fun allowsUnscheduledAndDistinctTimesForCurrentSolver() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            val schedule = """[{"missions":{"date_time":null}},{"missions":{"date_time":"2031-01-01T10:00:00Z"}}]"""
            reply(available(), "[]", schedule, application, """[{"publisher_id":"p","status":"Publicada"}]""", "[]", schedule, application)
            repeat(2) {
                assertEquals("a", repo.applyToMission("m").id)
                checkRequest("POST", "applications")
                val inserted = body().jsonArray.single().jsonObject
                assertEquals("owner", inserted.getValue("solver_id").jsonPrimitive.content)
                assertEquals("m", inserted.getValue("mission_id").jsonPrimitive.content)
                assertFalse("status" in inserted)
            }
        }

    @Test
    fun attendanceUpdatesTargetOnlyAcceptedOwnRows() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            reply("", "", """[{"id":"a","status":"Aceptado","is_on_way":true,"arrived_at":"2026"}]""", "[]")
            repo.markOnWay("m").getOrThrow()
            assertEquals("true", body().jsonObject.getValue("is_on_way").jsonPrimitive.content)
            repo.markArrived("m", null, null).getOrThrow()
            assertNotNull(OffsetDateTime.parse(body().jsonObject.getValue("arrived_at").jsonPrimitive.content))
            requests.forEach {
                assertEquals("eq.Aceptado", it.url.parameters["status"])
                assertEquals("eq.owner", it.url.parameters["solver_id"])
                assertEquals("eq.m", it.url.parameters["mission_id"])
            }
            assertEquals("2026", repo.getMyApplicationStatus("m")?.arrivedAt)
            assertNull(repo.getMyApplicationStatus("other"))
        }

    @Test
    fun anonymousAttendanceFailsWithoutWrites() =
        repositoryTest(user = null) { client ->
            val repo = ApplicationRepositoryImpl(client)
            assertTrue(repo.markOnWay("m").isFailure)
            assertTrue(repo.markArrived("m", null, null).isFailure)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun ownHistoryIsSortedAndScopedToCurrentUser() =
        repositoryTest { client ->
            val repo = ApplicationRepositoryImpl(client)
            assertTrue(repo.isCurrentUser("owner"))
            assertFalse(repo.isCurrentUser("other"))
            val mission = """{"id":"m","title":"Taller","status":"Publicada"}"""
            reply(
                """[{"id":"1","status":"Aceptado","applied_at":"2025","mission_id":"m","missions":$mission},
                    {"id":"2","status":"Postulado","applied_at":"2026","mission_id":"m","missions":$mission}]""",
                "[]",
                "",
            )
            assertEquals(listOf("2", "1"), repo.getMyApplications().map { it.id })
            checkRequest("GET", "applications", "solver_id" to "eq.owner")
            assertNull(repo.getPublicProfile("absent"))
            checkRequest("GET", "profiles", "id" to "eq.absent")
            repo.abandonMission("a")
            checkRequest("POST", "rpc/abandon_mission")
            assertEquals("a", body().jsonObject.getValue("p_application_id").jsonPrimitive.content)
        }

    private val id = """[{"id":"a"}]"""
    private val application = """[{"id":"a","mission_id":"m","solver_id":"owner","status":"Postulado","applied_at":"2026"}]"""

    private fun available(
        owner: String = "publisher",
        status: String = "Publicada",
        date: String = "2030-01-01T10:00:00Z",
    ) = """[{"publisher_id":"$owner","status":"$status","date_time":"$date"}]"""

    private fun target(
        owner: String = "owner",
        current: String = "Postulado",
        status: String = "Publicada",
        policy: String = "cerrar",
        max: Int = 1,
    ) = """[{"id":"a","mission_id":"m","status":"$current",
             "missions":{"publisher_id":"$owner","max_participants":$max,"capacity_policy":"$policy","status":"$status"}}]"""

    private fun cancellable(
        current: String = "Postulado",
        status: String = "Publicada",
        date: String? = null,
    ) = """[{"id":"a","status":"$current","missions":{"status":"$status","date_time":${date?.let { "\"$it\"" }}}}]"""
}
