package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.ModerationValidationException
import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportPriority
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportSortOrder
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModerationContractTest {
    @Test
    fun rolesAreReadForCurrentModeratorOnly() =
        repositoryTest { client ->
            val repo = ModerationRepositoryImpl(client)
            reply("[]", """[{"role":"moderator"}]""")
            assertEquals("user", repo.getUserRole())
            assertEquals("moderator", repo.getUserRole())
            checkRequest("GET", "profiles", "id" to "eq.owner")
        }

    @Test
    fun roleRequiresSignedInUser() =
        repositoryTest(user = null) { client ->
            assertTrue(runCatching { ModerationRepositoryImpl(client).getUserRole() }.exceptionOrNull() is ModerationValidationException)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun reportFiltersAndSortOptionsAreSentSeparately() =
        repositoryTest { client ->
            val repo = ModerationRepositoryImpl(client)
            reply("[]", "[]", "[]")
            repo.getReports(ReportPriority.ALTA, ReportStatus.PENDIENTE, "Usuario", ReportSortOrder.DATE_OLDEST_FIRST)
            checkRequest("GET", "moderation_reports", "priority" to "eq.Alta", "status" to "eq.Pendiente", "target_type" to "eq.Usuario")
            assertTrue(requests.last().url.parameters["order"].orEmpty().startsWith("created_at.asc"))
            listOf(ReportSortOrder.DATE_NEWEST_FIRST, ReportSortOrder.PRIORITY_HIGH_FIRST).forEach { order ->
                assertTrue(repo.getReports(null, null, null, order).isEmpty())
                assertNull(requests.last().url.parameters["priority"])
                assertTrue(requests.last().url.parameters["order"].orEmpty().startsWith("created_at.desc"))
            }
        }

    @Test
    fun auditUsesUserTargetAndSanctionOwner() =
        repositoryTest { client ->
            val repo = ModerationRepositoryImpl(client)
            reply(
                """[{"id":"u","nickname":"Ana"}]""",
                """[{"id":"r","reason":"Acoso","status":"Pendiente","priority":"Alta"}]""",
                """[{"id":"s","sanction_type":"Suspensión","reason":"Acoso","status":"Activa","created_at":"2026"}]""",
            )
            assertEquals("Ana", repo.getReportedUserProfile("u")?.nickname)
            checkRequest("GET", "profiles", "id" to "eq.u")
            assertEquals("Acoso", repo.getReportsReceivedByUser("u").single().reason)
            checkRequest("GET", "moderation_reports", "target_type" to "eq.Usuario", "target_id" to "eq.u")
            assertEquals("Suspensión", repo.getSanctionsForUser("u").single().sanctionType)
            checkRequest("GET", "moderation_sanctions", "user_id" to "eq.u")
        }

    @Test
    fun reviewAndDismissMapReturnedState() =
        repositoryTest { client ->
            val repo = ModerationRepositoryImpl(client)
            reply("\"En revisión\"", "\"Desestimado\"")
            assertEquals(ReportStatus.EN_REVISION, repo.markReportInReview("r"))
            checkRequest("POST", "rpc/mark_moderation_report_in_review")
            assertEquals(ReportStatus.DESESTIMADO, repo.dismissReport("r"))
            checkRequest("POST", "rpc/dismiss_moderation_report")
            assertEquals("r", body().jsonObject.getValue("p_report_id").jsonPrimitive.content)
        }

    @Test
    fun missionVisibilitySendsBooleanAndReturnsServerDecision() =
        repositoryTest { client ->
            reply("false")
            assertFalse(ModerationRepositoryImpl(client).setReportedMissionHidden("r", true))
            checkRequest("POST", "rpc/set_reported_mission_hidden")
            assertEquals("true", body().jsonObject.getValue("p_hidden").jsonPrimitive.content)
        }

    @Test
    fun suspendReportedMissionTrimsReason() =
        repositoryTest { client ->
            reply("true")
            assertTrue(ModerationRepositoryImpl(client).suspendReportedMission("r", " motivo "))
            checkRequest("POST", "rpc/suspend_reported_mission")
            assertEquals("motivo", body().jsonObject.getValue("p_reason").jsonPrimitive.content)
            assertEquals("r", body().jsonObject.getValue("p_report_id").jsonPrimitive.content)
        }

    @Test
    fun suspendReportedUserTrimsReason() =
        repositoryTest { client ->
            reply("true")
            assertTrue(ModerationRepositoryImpl(client).suspendReportedUser("r", " motivo "))
            checkRequest("POST", "rpc/suspend_reported_user")
            assertEquals("motivo", body().jsonObject.getValue("p_reason").jsonPrimitive.content)
            assertEquals("r", body().jsonObject.getValue("p_report_id").jsonPrimitive.content)
        }

    @Test
    fun deactivateReportedUserTrimsReason() =
        repositoryTest { client ->
            reply("true")
            assertTrue(ModerationRepositoryImpl(client).deactivateReportedUser("r", " motivo "))
            checkRequest("POST", "rpc/moderator_deactivate_account")
            assertEquals("motivo", body().jsonObject.getValue("p_reason").jsonPrimitive.content)
            assertEquals("r", body().jsonObject.getValue("p_report_id").jsonPrimitive.content)
        }

    @Test
    fun reportSubmissionAndPersonalHistoryUsePublicStatus() =
        repositoryTest { client ->
            val repo = ModerationRepositoryImpl(client)
            reply(
                "",
                """[{"id":"r","target_type":"Usuario","target_label":"Ana",
                    "reason":"Acoso","public_status":"En revisión","created_at":"2026"}]""",
            )
            repo.submitReport(NewReport(ReportTarget.User("u"), ReportReason.HARASSMENT, " texto "))
            checkRequest("POST", "rpc/submit_moderation_report")
            assertEquals("texto", body().jsonObject.getValue("p_details").jsonPrimitive.content)
            assertEquals("u", body().jsonObject.getValue("p_target_id").jsonPrimitive.content)
            assertEquals(PublicReportStatus.IN_REVIEW, repo.getMyReports().single().publicStatus)
            checkRequest("POST", "rpc/get_my_reports")
        }
}
