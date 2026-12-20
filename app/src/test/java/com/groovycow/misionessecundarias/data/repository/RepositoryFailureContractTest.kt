package com.groovycow.misionessecundarias.data.repository

import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.model.ReportReason
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.usecase.SubmitAccountAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitSupportTicketUseCase
import com.groovycow.misionessecundarias.testutil.repositoryTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryFailureContractTest {
    @Test
    fun abandonmentPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "Esta postulación no te pertenece"
            deny("internal: $message")
            val error = runCatching { ApplicationRepositoryImpl(client).abandonMission("a") }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun panicAlertPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "La misión no está en progreso"
            deny("internal: $message")
            val error = runCatching { EmergencyRepositoryImpl(client).sendPanicAlert("m", null) }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun openAlertsPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "Solo moderación puede ver las alertas"
            deny("internal: $message")
            val error = runCatching { EmergencyRepositoryImpl(client).getOpenPanicAlerts() }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun ownAccountPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "No puedes desactivar tu cuenta mientras tengas misiones en progreso"
            deny("internal: $message")
            val error = runCatching { AccountAccessRepositoryImpl(client).deactivateMyAccount() }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun anotherAccountPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "Solo moderación puede desactivar cuentas"
            deny("internal: $message")
            val error = runCatching { ModerationRepositoryImpl(client).deactivateReportedUser("r", "Motivo") }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun ownAppealPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "Ya existe una apelación pendiente de revisión."
            deny("internal: $message")
            val error = runCatching { AccountAccessRepositoryImpl(client).submitAppeal("Justificación") }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun moderationAppealsPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "Solo un moderador activo puede ver las apelaciones."
            deny("internal: $message")
            val error = runCatching { AppealRepositoryImpl(client).getAppeals() }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun appealResolutionPreservesOnlyRecognizedMessage() =
        repositoryTest { client ->
            val message = "La apelación ya fue resuelta."
            deny("internal: $message")
            val error = runCatching { AppealRepositoryImpl(client).resolve("a", true, null) }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertEquals(message, error?.message)
        }

    @Test
    fun duplicateReportDoesNotExposeConstraintName() =
        repositoryTest { client ->
            deny("moderation_reports_open_unique")
            val report = NewReport(ReportTarget.Mission("m"), ReportReason.SCAM, "Detalle")
            val error = runCatching { ModerationRepositoryImpl(client).submitReport(report) }.exceptionOrNull()
            assertEquals("Ya tienes un reporte abierto sobre esto", error?.message)
        }

    @Test
    fun appealLengthChecksAndUnrecognizedErrorsAreSafe() =
        repositoryTest { client ->
            val appeal = SubmitAccountAppealUseCase(AccountAccessRepositoryImpl(client))
            listOf("a".repeat(9), "a".repeat(2001)).forEach { reason ->
                assertTrue(appeal(reason).exceptionOrNull() is IllegalStateException)
            }
            assertTrue(requests.isEmpty())
            deny("internal details")
            val failure = appeal("a".repeat(10)).exceptionOrNull()
            assertEquals("No fue posible completar la operación. Intenta de nuevo.", failure?.message)
            reply("true")
            appeal("a".repeat(2000)).getOrThrow()
            assertEquals(2000, body().jsonObject.getValue("p_reason").jsonPrimitive.content.length)
        }

    @Test
    fun ticketTrimsSubjectAndDoesNotInventReferenceOnFailure() =
        repositoryTest { client ->
            val submit = SubmitSupportTicketUseCase(SupportTicketRepositoryImpl(client))
            reply("\"R-1\"")
            assertEquals("R-1", submit("Consulta", " Dudas ", " Diez letras ").getOrThrow())
            checkRequest("POST", "rpc/submit_support_ticket")
            assertEquals("Dudas", body().jsonObject.getValue("p_subject").jsonPrimitive.content)
            deny("denied")
            assertTrue(submit("Consulta", "Dudas", "Diez letras").isFailure)
        }
}
