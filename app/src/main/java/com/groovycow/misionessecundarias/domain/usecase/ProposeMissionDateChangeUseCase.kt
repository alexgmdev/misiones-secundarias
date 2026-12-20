package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.CreateForumProposal
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionDateChange
import com.groovycow.misionessecundarias.domain.model.MissionDateChangeResult
import com.groovycow.misionessecundarias.domain.model.MissionError
import com.groovycow.misionessecundarias.domain.model.MissionForumProposal
import com.groovycow.misionessecundarias.domain.model.MissionValidationException
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.validation.MissionDateTime
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Solicita un cambio de fecha para una misión publicada (HU-033).
 *
 * Si la misión ya tiene participantes aceptados, abre una propuesta de votación
 * en el foro. Si no los tiene, actualiza la fecha directamente.
 */
class ProposeMissionDateChangeUseCase(
    private val missionRepository: MissionRepository,
    private val applicationRepository: ApplicationRepository,
    private val createProposal: CreateMissionForumProposalUseCase,
    private val clock: Clock,
) {
    /**
     * Valida la solicitud y aplica el flujo que corresponda.
     *
     * @param change Nueva fecha, hora y motivo propuestos por el publicador.
     * @return Misión actualizada o propuesta de votación creada.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(change: MissionDateChange): Result<MissionDateChangeResult> =
        try {
            if (change.missionId.isBlank()) {
                throw MissionValidationException(MissionError.NotFound)
            }
            if (change.date.isBefore(LocalDate.now(clock))) {
                throw MissionValidationException(MissionError.DateInPast)
            }

            val mission =
                missionRepository.getMissionById(change.missionId)
                    ?: throw MissionValidationException(MissionError.NotFound)
            if (mission.status != PUBLISHED_STATUS) {
                throw MissionValidationException(MissionError.NotEditable)
            }

            val newDateTime = MissionDateTime.toIsoOffset(change.date, change.time)
            ensureDifferentDate(mission.dateTime, newDateTime)

            val hasAcceptedParticipants =
                applicationRepository
                    .getMissionApplicants(change.missionId)
                    .any { it.status == ACCEPTED_STATUS }

            if (hasAcceptedParticipants) {
                Result.success(MissionDateChangeResult.VoteOpened(openVote(change, mission, newDateTime)))
            } else {
                Result.success(
                    MissionDateChangeResult.DateUpdated(
                        missionRepository.updateMissionDate(change.missionId, newDateTime),
                    ),
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    private suspend fun openVote(
        change: MissionDateChange,
        mission: Mission,
        newDateTime: String,
    ): MissionForumProposal {
        val reason = change.reason.trim()
        validateReason(reason)

        return createProposal(
            CreateForumProposal(
                missionId = change.missionId,
                title = "Cambio de fecha: ${formatLabel(newDateTime)}",
                description = buildDescription(reason, newDateTime, mission.dateTime),
                optionFor = "Nueva fecha: ${formatLabel(newDateTime)}",
                optionAgainst = "Mantener: ${formatLabel(mission.dateTime)}",
            ),
        )
    }

    private fun buildDescription(
        reason: String,
        newDateTime: String,
        currentDateTime: String?,
    ): String =
        buildString {
            appendLine("El publicador propone cambiar la fecha de la misión.")
            appendLine("Motivo: $reason")
            appendLine("Fecha propuesta: ${formatLabel(newDateTime)}")
            append("Fecha actual: ${formatLabel(currentDateTime)}")
        }

    private fun validateReason(reason: String) {
        if (reason.isBlank()) {
            throw MissionValidationException(MissionError.ReasonRequired)
        }
        if (reason.length > MAX_REASON_LENGTH) {
            throw MissionValidationException(MissionError.ReasonTooLong)
        }
    }

    private fun ensureDifferentDate(
        currentDateTime: String?,
        proposedDateTime: String,
    ) {
        if (currentDateTime == null) return
        val sameInstant =
            runCatching {
                OffsetDateTime.parse(currentDateTime).toInstant() ==
                    OffsetDateTime.parse(proposedDateTime).toInstant()
            }.getOrDefault(false)
        if (sameInstant) {
            throw MissionValidationException(MissionError.DateUnchanged)
        }
    }

    private fun formatLabel(dateTime: String?): String =
        dateTime?.let { value ->
            runCatching {
                OffsetDateTime
                    .parse(value)
                    .atZoneSameInstant(CALI_ZONE)
                    .format(LABEL_FORMAT)
            }.getOrDefault(value)
        } ?: CONSENSUS_LABEL

    private companion object {
        const val PUBLISHED_STATUS = "Publicada"
        const val ACCEPTED_STATUS = "Aceptado"
        const val MAX_REASON_LENGTH = 700
        const val CONSENSUS_LABEL = "Por consensuar en foro"
        val CALI_ZONE: ZoneId = ZoneId.of("America/Bogota")
        val LABEL_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale("es", "CO"))
    }
}
