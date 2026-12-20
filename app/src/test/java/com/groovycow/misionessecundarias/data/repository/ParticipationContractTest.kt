package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.MissionSessionRequiredException
import com.groovycow.misionessecundarias.domain.model.PublisherReputation
import com.groovycow.misionessecundarias.domain.model.RatingValidationException
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticipationContractTest {
    @Test
    fun arrivalResponseLinksMissionAndPostulation() =
        repositoryTest { client ->
            val repo = ArrivalConfirmationRepositoryImpl(client)
            reply("""[{"application_id":"a","participant_name":"Ana"}]""", "true", "false")
            val pending = repo.getPendingConfirmations("m").single()
            assertEquals("Ana", pending.participantName)
            assertTrue(repo.confirmArrival("m", pending.applicationId))
            checkRequest("POST", "rpc/confirm_arrival")
            assertEquals("m", body().jsonObject.getValue("p_mission_id").jsonPrimitive.content)
            assertEquals("a", body().jsonObject.getValue("p_application_id").jsonPrimitive.content)
            assertFalse(repo.confirmArrival("m", "a"))
        }

    @Test
    fun summaryCanBeReadWithoutSubmittingCodeAgain() =
        repositoryTest { client ->
            val repo = MissionCompletionVerificationRepositoryImpl(client)
            reply("true", "true", """[{"mission_title":"Actividad","duration_seconds":8100}]""", "[]")
            assertTrue(repo.verifyParticipation("m", "ABCD"))
            checkRequest("POST", "rpc/verify_mission_participation")
            assertEquals("ABCD", body().jsonObject.getValue("p_code").jsonPrimitive.content)
            assertTrue(repo.hasVerifiedParticipation("m"))
            checkRequest("POST", "rpc/has_mission_participation_verification")
            assertEquals(8100L, repo.getPostMissionSummary("m")?.durationSeconds)
            checkRequest("POST", "rpc/get_post_mission_summary")
            assertNull(repo.getPostMissionSummary("other"))
        }

    @Test
    fun strikeEligibilityAndAssignmentUseApplicationId() =
        repositoryTest { client ->
            val repo = MissionStrikeRepositoryImpl(client)
            reply("""[{"application_id":"a","eligible":true}]""", "\"s\"", "null")
            val candidate = repo.getCandidates("m").single()
            assertTrue(candidate.eligible)
            assertEquals("s", repo.assignStrike("m", candidate.applicationId, "Motivo"))
            checkRequest("POST", "rpc/assign_mission_lateness_strike")
            assertEquals("a", body().jsonObject.getValue("p_application_id").jsonPrimitive.content)
            assertEquals("Motivo", body().jsonObject.getValue("p_reason").jsonPrimitive.content)
            assertNull(repo.assignStrike("m", "a", "Motivo"))
        }

    @Test
    fun strikesMatchAppealsByIdEvenWhenMissionIsUnavailable() =
        repositoryTest { client ->
            val repo = MissionStrikeRepositoryImpl(client)
            reply(
                """[{"id":"s1","reason":"Demora","assigned_at":"2026","missions":{"title":"Taller"}},
                    {"id":"s2","reason":"Demora","assigned_at":"2025"}]""",
                """[{"strike_id":"s2","justification":"Tráfico","submitted_at":"2025"}]""",
                "true",
            )
            val strikes = repo.getOwnStrikes()
            assertEquals("eq.owner", requests.first().url.parameters["solver_id"])
            assertEquals("Taller", strikes.first().missionTitle)
            assertNull(strikes.first().appeal)
            assertNull(strikes.last().missionTitle)
            assertEquals("Tráfico", strikes.last().appeal?.justification)
            assertTrue(repo.submitAppeal("s1", "Transporte"))
            checkRequest("POST", "rpc/submit_mission_strike_appeal")
            assertEquals("s1", body().jsonObject.getValue("p_strike_id").jsonPrimitive.content)
        }

    @Test
    fun noStrikesSkipAppealQuery() =
        repositoryTest { client ->
            reply("[]")
            assertTrue(MissionStrikeRepositoryImpl(client).getOwnStrikes().isEmpty())
            assertEquals(1, requests.size)
        }

    @Test
    fun ratingUsesPublisherFromMissionAndCurrentSolver() =
        repositoryTest { client ->
            val repo = RatingRepositoryImpl(client)
            reply(
                """[{"publisher_id":"p"}]""",
                "[]",
                """[{"id":"r","solver_id":"owner","mission_id":"m","publisher_id":"p","stars":4}]""",
            )
            assertEquals(4, repo.ratePublisher("m", 4).stars)
            val rating = body().jsonArray.single().jsonObject
            assertEquals("owner", rating.getValue("solver_id").jsonPrimitive.content)
            assertEquals("p", rating.getValue("publisher_id").jsonPrimitive.content)
        }

    @Test
    fun missingOrPreviouslyRatedMissionPreventsInsert() =
        repositoryTest { client ->
            val repo = RatingRepositoryImpl(client)
            reply("[]", """[{"publisher_id":"p"}]""", """[{"id":"r"}]""")
            repeat(2) {
                assertTrue(runCatching { repo.ratePublisher("m", 5) }.exceptionOrNull() is RatingValidationException)
            }
            assertTrue(requests.all { it.method.value == "GET" })
        }

    @Test
    fun reputationRoundsToOneDecimalWithoutInventingMissingRatings() =
        repositoryTest { client ->
            reply("[]", """[{"stars":3},{"stars":5},{"stars":5}]""")
            val repo = RatingRepositoryImpl(client)
            assertNull(repo.getPublisherReputation("empty"))
            assertEquals(PublisherReputation(4.3, 3), repo.getPublisherReputation("p"))
            checkRequest("GET", "publisher_ratings", "publisher_id" to "eq.p")
        }

    @Test
    fun anonymousUsersCannotReadStrikesOrRate() =
        repositoryTest(user = null) { client ->
            val strikes = runCatching { MissionStrikeRepositoryImpl(client).getOwnStrikes() }
            val rating = runCatching { RatingRepositoryImpl(client).ratePublisher("m", 5) }
            assertTrue(strikes.exceptionOrNull() is MissionSessionRequiredException)
            assertTrue(rating.exceptionOrNull() is MissionSessionRequiredException)
            assertTrue(requests.isEmpty())
        }
}
