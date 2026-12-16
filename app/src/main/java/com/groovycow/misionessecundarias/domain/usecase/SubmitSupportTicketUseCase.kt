package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.SupportTicketRepository

class SubmitSupportTicketUseCase(
    private val repository: SupportTicketRepository,
) {
    suspend operator fun invoke(
        category: String,
        subject: String,
        message: String,
    ): Result<String> {
        val validationError =
            when {
                category !in
                    listOf(
                        "Consulta",
                        "Problema tecnico",
                        "Queja",
                        "Reclamo",
                        "Sugerencia",
                    )
                -> "Selecciona una categoría válida."

                subject.trim().length !in 5..120 ->
                    "El asunto debe tener entre 5 y 120 caracteres."

                message.trim().length !in 10..2000 ->
                    "El mensaje debe tener entre 10 y 2000 caracteres."

                else -> null
            }

        return validationError?.let {
            Result.failure<String>(IllegalArgumentException(it))
        } ?: repository.submitTicket(
            category = category,
            subject = subject.trim(),
            message = message.trim(),
        )
    }
}
