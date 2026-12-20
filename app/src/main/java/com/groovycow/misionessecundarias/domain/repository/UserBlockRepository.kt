package com.groovycow.misionessecundarias.domain.repository

interface UserBlockRepository {
    suspend fun blockUser(userId: String): Result<Unit>

    suspend fun unblockUser(userId: String): Result<Unit>

    suspend fun isUserBlocked(userId: String): Result<Boolean>

    /** Identificadores de las personas que bloqueó el usuario de la sesión (HU-100). */
    suspend fun getBlockedUserIds(): Result<Set<String>>
}
