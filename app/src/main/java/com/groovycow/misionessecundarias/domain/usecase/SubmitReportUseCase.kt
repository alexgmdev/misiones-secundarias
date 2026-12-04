package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.NewReport
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import com.groovycow.misionessecundarias.domain.validation.ReportValidator
import kotlin.coroutines.cancellation.CancellationException

/** Valida y envía un reporte de una misión o un usuario a la cola de moderación (HU-098, HU-099). */
class SubmitReportUseCase(
    private val repository: ModerationRepository,
    private val validator: ReportValidator = ReportValidator(),
) {
    /**
     * @param report Reporte a enviar; la descripción se recorta antes de enviarla.
     * @return [Result.success] si se registró; [Result.failure] con [IllegalStateException] si la validación
     * o una regla de negocio del servidor lo rechaza.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(report: NewReport): Result<Unit> =
        try {
            val error = validator.validate(report.reason, report.details)
            if (error != null) {
                Result.failure(IllegalStateException(error.message))
            } else {
                repository.submitReport(report.copy(details = report.details.trim()))
                Result.success(Unit)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
