package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.AccountAppeal

/** Apelaciones de cuenta desde moderación (HU-107, 112 y 113). */
interface AppealRepository {
    /** @throws IllegalStateException con el mensaje de negocio si el servidor lo rechaza. */
    suspend fun getAppeals(): List<AccountAppeal>

    /**
     * Aprueba (reactiva la cuenta) o rechaza (suspensión definitiva) una apelación.
     *
     * @throws IllegalStateException con el mensaje de negocio si el servidor lo rechaza.
     */
    suspend fun resolve(
        appealId: String,
        approve: Boolean,
        response: String?,
    )
}
