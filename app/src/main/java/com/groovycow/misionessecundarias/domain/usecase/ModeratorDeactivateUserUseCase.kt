package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import kotlin.coroutines.cancellation.CancellationException

/** Desactiva la cuenta de un usuario reportado tras revisar el reporte (HU-012); no pide contraseña. */
class ModeratorDeactivateUserUseCase(private val moderationRepository: ModerationRepository) {
    /**
     * @param reportId Identificador del reporte de usuario.
     * @param reason Motivo de la desactivación (obligatorio, hasta 500 caracteres).
     * @return [Result.success] si la cuenta quedó desactivada; [Result.failure] con [IllegalArgumentException] si el
     * motivo es inválido (sin llamar al backend), o con el error del servidor.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(
        reportId: String,
        reason: String,
    ): Result<Unit> {
        val normalized = reason.trim()
        val invalid = validationMessage(normalized)
        return if (invalid != null) {
            Result.failure(IllegalArgumentException(invalid))
        } else {
            try {
                moderationRepository.deactivateReportedUser(reportId, normalized)
                Result.success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                Result.failure(exception)
            }
        }
    }

    private fun validationMessage(reason: String): String? =
        when {
            reason.isEmpty() -> "El motivo es obligatorio"
            reason.length > MAX_REASON_LENGTH -> "El motivo no puede superar $MAX_REASON_LENGTH caracteres"
            else -> null
        }

    private companion object {
        const val MAX_REASON_LENGTH = 500
    }
}
