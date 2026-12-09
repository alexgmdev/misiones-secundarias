package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics

interface AdminRepository {
    /** Obtiene el rol del usuario autenticado (ej. 'user', 'moderator', 'admin'). */
    suspend fun getUserRole(): String

    /** Consulta las métricas operativas globales de la aplicación. */
    suspend fun getOperationalMetrics(): AdminMetrics

    /** Consulta los cuatro totales de la vista Métricas agregadas. */
    suspend fun getPublicationMetrics(): PublicationMetrics
}
