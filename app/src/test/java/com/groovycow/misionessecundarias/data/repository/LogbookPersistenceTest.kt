package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.ApplicantProfile
import com.groovycow.misionessecundarias.domain.model.MissionApplicant
import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogbookPersistenceTest {
    @Test
    fun participantEntriesUseCurrentAuthorAndTrimText() =
        repositoryTest { client ->
            val repo = LogbookRepositoryImpl(client)
            reply(entry, entry, "[]")
            assertEquals("Relato", repo.saveParticipantLogbook("m", " Relato ").entry)
            val fields = body().jsonArray.single().jsonObject
            assertEquals("owner", fields.getValue("author_id").jsonPrimitive.content)
            assertEquals("participante", fields.getValue("role").jsonPrimitive.content)
            assertEquals("Relato", fields.getValue("entry").jsonPrimitive.content)
            assertEquals("owner", repo.getOwnParticipantLogbook("m")?.authorId)
            checkRequest("GET", "mission_logbooks", "mission_id" to "eq.m", "author_id" to "eq.owner", "role" to "eq.participante")
            assertNull(repo.getOwnParticipantLogbook("missing"))
        }

    @Test
    fun publisherSendsParticipantIdsAndNamesTogether() =
        repositoryTest { client ->
            val repo = LogbookRepositoryImpl(client)
            val participant = MissionApplicant("a", "m", "s", "Aceptado", "2026", ApplicantProfile("Ana"))
            val publisherEntry = entry.replace("participante", "publicador")
            reply(publisherEntry, publisherEntry)
            assertEquals("publicador", repo.savePublisherLogbook("m", " Relato ", listOf(participant)).role)
            val fields = body().jsonArray.single().jsonObject
            assertEquals("publicador", fields.getValue("role").jsonPrimitive.content)
            assertEquals("s", fields.getValue("participant_ids").jsonArray.single().jsonPrimitive.content)
            assertEquals("Ana", fields.getValue("participant_names").jsonArray.single().jsonPrimitive.content)
            assertEquals("m", repo.getLogbooksForMission("m").single().missionId)
            checkRequest("GET", "mission_logbooks", "mission_id" to "eq.m")
        }

    @Test
    fun blankEntriesNeverReachServer() =
        repositoryTest { client ->
            val repo = LogbookRepositoryImpl(client)
            assertTrue(runCatching { repo.saveParticipantLogbook("m", " ") }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(runCatching { repo.savePublisherLogbook("m", " ", emptyList()) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun ownLogbookRequiresSession() =
        repositoryTest(user = null) { client ->
            val failure = runCatching { LogbookRepositoryImpl(client).getOwnParticipantLogbook("m") }.exceptionOrNull()
            assertTrue(failure is MissionSessionRequiredException)
        }

    private val entry = """[{"id":"e","mission_id":"m","author_id":"owner","role":"participante","entry":"Relato"}]"""
}
