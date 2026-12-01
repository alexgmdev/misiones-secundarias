package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.SolverMood

/** Acceso al estado de ánimo de los solucionadores en misiones en ejecución (HU-057). */
interface MoodRepository {
    /** Ánimos reportados en una misión propia. */
    suspend fun getMoods(missionId: String): List<SolverMood>

    /** Ánimo guardado del usuario actual, o null si todavía no ha reportado ninguno. */
    suspend fun getMyMood(missionId: String): Boolean?

    /** Guarda el ánimo del usuario actual en una misión en la que fue aceptado. */
    suspend fun setMyMood(
        missionId: String,
        isSatisfied: Boolean,
    )
}
