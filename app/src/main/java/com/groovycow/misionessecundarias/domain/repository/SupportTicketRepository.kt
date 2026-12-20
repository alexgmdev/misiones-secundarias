package com.groovycow.misionessecundarias.domain.repository

interface SupportTicketRepository {
    suspend fun submitTicket(
        category: String,
        subject: String,
        message: String,
    ): Result<String>
}
