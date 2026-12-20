package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.PauseKind
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMissionContractTest {
    @Test
    fun pausesGroupKnownKindsAndInsertOnlyWhenMissing() =
        repositoryTest { client ->
            val repo = PauseRepositoryImpl(client)
            val row = """{"mission_id":"m","kind":"hidratacion"}"""
            reply("""[$row,$row,{"mission_id":"n","kind":"unknown"}]""", "[$row]", "[]", "")
            assertEquals(mapOf("m" to setOf(PauseKind.HYDRATION)), repo.getActivePauses(listOf("m", "n")))
            repo.setPause("m", PauseKind.HYDRATION, false)
            checkRequest("PATCH", "mission_pauses", "mission_id" to "eq.m", "kind" to "eq.hidratacion")
            assertEquals(setOf("is_active"), body().jsonObject.keys)
            repo.setPause("n", PauseKind.BREATHING, true)
            checkRequest("POST", "mission_pauses")
        }

    @Test
    fun checklistLifecycleUsesItemIdForChanges() =
        repositoryTest { client ->
            val repo = ChecklistRepositoryImpl(client)
            val row = """[{"id":"i","mission_id":"m","title":"Agua"}]"""
            reply(row, row, "", "")
            val item = repo.addItem("m", "Agua")
            assertEquals(item, repo.getItems("m").single())
            checkRequest("GET", "mission_checklist_items", "mission_id" to "eq.m")
            repo.setDone(item.id, true)
            checkRequest("PATCH", "mission_checklist_items", "id" to "eq.i")
            assertEquals("true", body().jsonObject.getValue("is_done").jsonPrimitive.content)
            repo.deleteItem(item.id)
            checkRequest("DELETE", "mission_checklist_items", "id" to "eq.i")
        }

    @Test
    fun moodBelongsToSolverAndOnlyInsertsIfMissing() =
        repositoryTest { client ->
            val repo = MoodRepositoryImpl(client)
            val row = """[{"solver_id":"owner","is_satisfied":false}]"""
            reply("[]", "[]", "", row, row, row)
            assertNull(repo.getMyMood("m"))
            repo.setMyMood("m", false)
            checkRequest("POST", "mission_moods")
            assertEquals(false, repo.getMyMood("m"))
            assertEquals("owner", repo.getMoods("m").single().solverId)
            repo.setMyMood("m", true)
            checkRequest("PATCH", "mission_moods", "mission_id" to "eq.m", "solver_id" to "eq.owner")
            assertEquals(setOf("is_satisfied"), body().jsonObject.keys)
        }

    @Test
    fun progressSignalsIgnoreUnknownKindsAndIdentifySender() =
        repositoryTest { client ->
            val repo = ProgressSignalRepositoryImpl(client)
            reply("""[{"id":"1","solver_id":"s","kind":"positivo"},{"id":"2","solver_id":"s","kind":"unknown"}]""", "")
            assertEquals(ProgressSignalKind.POSITIVE, repo.getSignals("m").single().kind)
            checkRequest("GET", "mission_progress_signals", "mission_id" to "eq.m", "limit" to "20")
            repo.send("m", ProgressSignalKind.NEGATIVE)
            assertEquals("owner", body().jsonArray.single().jsonObject.getValue("solver_id").jsonPrimitive.content)
        }

    @Test
    fun missingOrUnknownSurrenderRequestsSkipVotes() =
        repositoryTest { client ->
            val repo = SurrenderRepositoryImpl(client)
            reply("[]", """[{"id":"r","status":"unknown"}]""")
            assertNull(repo.getLatest("m"))
            assertNull(repo.getLatest("m"))
            assertTrue(requests.all { it.url.encodedPath.endsWith("mission_surrender_requests") })
        }

    @Test
    fun surrenderCountsBothVotesAndFindsCurrentSolver() =
        repositoryTest { client ->
            val repo = SurrenderRepositoryImpl(client)
            reply(
                "",
                "",
                """[{"id":"r","status":"abierta"}]""",
                """[{"request_id":"r","solver_id":"other","approves":true},{"request_id":"r","solver_id":"owner","approves":false}]""",
            )
            repo.request("m")
            checkRequest("POST", "mission_surrender_requests")
            repo.vote("r", false)
            checkRequest("POST", "mission_surrender_votes")
            val result = requireNotNull(repo.getLatest("m"))
            assertEquals(1, result.approvals)
            assertEquals(1, result.rejections)
            assertEquals(false, result.myVote)
            assertFalse(result.canVote)
        }

    @Test
    fun anonymousSolverCannotSendLiveSignals() =
        repositoryTest(user = null) { client ->
            assertTrue(runCatching { MoodRepositoryImpl(client).getMyMood("m") }.exceptionOrNull() is IllegalStateException)
            assertTrue(runCatching { SurrenderRepositoryImpl(client).vote("r", false) }.exceptionOrNull() is IllegalStateException)
            val signal = runCatching { ProgressSignalRepositoryImpl(client).send("m", ProgressSignalKind.POSITIVE) }
            assertTrue(signal.exceptionOrNull() is IllegalStateException)
            assertTrue(requests.isEmpty())
        }
}
