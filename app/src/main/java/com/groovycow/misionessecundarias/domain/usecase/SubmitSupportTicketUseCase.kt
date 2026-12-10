package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.SupportTicketRepository

class SubmitSupportTicketUseCase(
    private val repository: SupportTicketRepository
) {
    suspend operator fun invoke(
        category: String,
        subject: String,
        message: String
    ): Result<String> {
        if (category !in listOf(
                "Consulta",
                "Problema tecnico",
                "Queja",
                "Reclamo",
                "Sugerencia"
            )
        ) {
            return Result.failure(
                IllegalArgumentException("Selecciona una categoría válida.")
            )
        }

        if (subject.trim().length !in 5..120) {
            return Result.failure(
                IllegalArgumentException("El asunto debe tener entre 5 y 120 caracteres.")
            )
        }

        if (message.trim().length !in 10..2000) {
            return Result.failure(
                IllegalArgumentException("El mensaje debe tener entre 10 y 2000 caracteres.")
            )
        }

        return repository.submitTicket(
            category = category,
            subject = subject.trim(),
            message = message.trim()
        )
    }
}
