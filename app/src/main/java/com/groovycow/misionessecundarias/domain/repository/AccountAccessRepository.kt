package com.groovycow.misionessecundarias.domain.repository

interface AccountAccessRepository {
    suspend fun getMyAccountStatus(): String

    suspend fun submitAppeal(reason: String)

    /**
     * Desactiva la cuenta del usuario autenticado mediante el RPC `deactivate_my_account` (HU-012).
     *
     * @throws IllegalStateException con el mensaje de negocio si el servidor lo rechaza (p. ej. misiones en progreso).
     */
    suspend fun deactivateMyAccount()
}
