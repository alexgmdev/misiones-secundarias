package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AccountContractTest {
    @Test
    fun notificationsReadAndWriteOnlyCurrentAccount() =
        repositoryTest { client ->
            val repo = UserNotificationRepositoryImpl(client)
            reply("""[{"id":"n","title":"Aviso","message":"Texto","created_at":"2026"}]""", "")
            val notice = repo.getMyNotifications().single()
            assertNull(notice.readAt)
            checkRequest("GET", "user_notifications", "user_id" to "eq.owner")
            repo.markAsRead(notice.id)
            checkRequest("PATCH", "user_notifications", "user_id" to "eq.owner", "id" to "eq.n")
            assertNotNull(Instant.parse(body().jsonObject.getValue("read_at").jsonPrimitive.content))
        }

    @Test
    fun anonymousNotificationsAreRejected() =
        repositoryTest(user = null) { client ->
            val failure = runCatching { UserNotificationRepositoryImpl(client).getMyNotifications() }
            assertTrue(failure.exceptionOrNull() is IllegalStateException)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun blockAndUnblockUseTargetIdentity() =
        repositoryTest { client ->
            val repo = UserBlockRepositoryImpl(client)
            reply("", "true", "")
            repo.blockUser("u").getOrThrow()
            checkRequest("POST", "rpc/block_user")
            assertEquals("u", body().jsonObject.getValue("p_blocked_user_id").jsonPrimitive.content)
            assertTrue(repo.isUserBlocked("u").getOrThrow())
            checkRequest("POST", "rpc/is_user_blocked")
            repo.unblockUser("u").getOrThrow()
            checkRequest("POST", "rpc/unblock_user")
        }

    @Test
    fun personalAppealsCarryOnlyTrimmedReason() =
        repositoryTest { client ->
            val repo = AccountAccessRepositoryImpl(client)
            reply("\"Activa\"", "[]", "true", """[{"status":"Pendiente","reason":"Motivo"}]""", "true")
            assertEquals("Activa", repo.getMyAccountStatus())
            assertNull(repo.getMyAppeal())
            repo.submitAppeal(" Motivo ")
            assertEquals("Motivo", body().jsonObject.getValue("p_reason").jsonPrimitive.content)
            assertEquals("Pendiente", repo.getMyAppeal()?.status)
            repo.deactivateMyAccount()
            checkRequest("POST", "rpc/deactivate_my_account")
        }

    @Test
    fun moderatorDecisionUsesAppealId() =
        repositoryTest { client ->
            val repo = AppealRepositoryImpl(client)
            reply("""[{"id":"a","user_id":"u","nickname":"Ana","reason":"Motivo","status":"Pendiente","created_at":"2026"}]""", "")
            val appeal = repo.getAppeals().single()
            assertTrue(appeal.isPending)
            repo.resolve(appeal.id, false, "Detalle")
            checkRequest("POST", "rpc/resolve_account_appeal")
            assertEquals("a", body().jsonObject.getValue("p_appeal_id").jsonPrimitive.content)
            assertEquals("false", body().jsonObject.getValue("p_approve").jsonPrimitive.content)
        }

    @Test
    fun panicRequestsHandlePresentAndMissingLocation() =
        repositoryTest { client ->
            val repo = EmergencyRepositoryImpl(client)
            reply(
                "\"one\"",
                "\"two\"",
                """[{"id":"one","mission_id":"m","mission_title":"Taller","user_id":"u","user_name":"Ana","created_at":"2026"}]""",
            )
            assertEquals("one", repo.sendPanicAlert("m", null))
            assertEquals("null", body().jsonObject.getValue("p_latitude").toString())
            assertEquals("two", repo.sendPanicAlert("m", DeviceLocation(3.5, -76.5, 10f)))
            assertEquals("-76.5", body().jsonObject.getValue("p_longitude").jsonPrimitive.content)
            assertFalse(repo.getOpenPanicAlerts().single().hasLocation)
        }

    @Test
    fun progressReadsDistinguishMissingRecordsAndNewExperience() =
        repositoryTest { client ->
            val repo = GamificationRepositoryImpl(client)
            reply("[]", """[{"xp_total":1200,"equipped_frame":"madera","unseen_xp_before":900}]""", "", "", "")
            assertEquals(PlayerProgress.EMPTY, repo.getMyProgress())
            assertEquals(PlayerProgress(1200, CollectibleFrame.WOOD, 900), repo.getMyProgress())
            repo.markXpSeen(1200)
            assertEquals("1200", body().jsonObject.getValue("p_up_to_xp").jsonPrimitive.content)
            repo.equipFrame(CollectibleFrame.WOOD)
            assertEquals("madera", body().jsonObject.getValue("p_code").jsonPrimitive.content)
            repo.unequipFrame()
            checkRequest("POST", "rpc/unequip_frame")
        }

    @Test
    fun publicProgressDoesNotFetchEmptyListAndIgnoresUnknownFrame() =
        repositoryTest { client ->
            val repo = GamificationRepositoryImpl(client)
            assertTrue(repo.getPublicProgress(emptyList()).isEmpty())
            assertTrue(requests.isEmpty())
            reply("""[{"id":"u","xp_total":900,"equipped_frame":"unknown"}]""")
            val progress = repo.getPublicProgress(listOf("u")).getValue("u")
            assertEquals(900, progress.xpTotal)
            assertNull(progress.equippedFrame)
            deny("forbidden")
            assertTrue(repo.getPublicProgress(listOf("unknown")).isEmpty())
        }
}
