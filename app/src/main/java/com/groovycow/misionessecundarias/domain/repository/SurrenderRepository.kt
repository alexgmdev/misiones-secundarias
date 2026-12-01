package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.SurrenderRequest

/** Solicitudes de rendición anticipada de las misiones (HU-062 y HU-063). */
interface SurrenderRepository {
    /** Solicitud más reciente de la misión, o null si nunca se ha pedido. */
    suspend fun getLatest(missionId: String): SurrenderRequest?

    /** Abre la votación de rendición; solo puede hacerlo quien publicó la misión en curso. */
    suspend fun request(missionId: String)

    /** Registra el voto del solucionador autenticado; la base de datos resuelve la votación. */
    suspend fun vote(
        requestId: String,
        approves: Boolean,
    )
}
