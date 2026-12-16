package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.domain.model.PublicProgress

/** Acceso al progreso de gamificación (XP, niveles y marcos). Las implementaciones lanzan excepciones. */
interface GamificationRepository {
    /** Progreso del usuario actual (RPC `get_my_progress`). */
    suspend fun getMyProgress(): PlayerProgress

    /** Marca como vista la XP hasta [upToXp] (RPC `mark_xp_seen`). */
    suspend fun markXpSeen(upToXp: Int)

    /** Equipa [frame]; falla si está bloqueado (RPC `equip_frame`). */
    suspend fun equipFrame(frame: CollectibleFrame)

    /** Retira el marco equipado (RPC `unequip_frame`). */
    suspend fun unequipFrame()

    /** Progreso público de [userIds], indexado por id de usuario. */
    suspend fun getPublicProgress(userIds: List<String>): Map<String, PublicProgress>
}
