package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.MyAppeal

interface AccountAccessRepository {
    suspend fun getMyAccountStatus(): String

    suspend fun submitAppeal(reason: String)

    /** Apelación de la suspensión vigente, o `null` si todavía no se ha enviado ninguna (HU-102). */
    suspend fun getMyAppeal(): MyAppeal?

    /**
     * Desactiva la cuenta del usuario autenticado mediante el RPC `deactivate_my_account` (HU-012).
     *
     * @throws IllegalStateException con el mensaje de negocio si el servidor lo rechaza (p. ej. misiones en progreso).
     */
    suspend fun deactivateMyAccount()
}
