package com.groovycow.misionessecundarias.domain.repository

import com.groovycow.misionessecundarias.domain.model.ProgressSignal
import com.groovycow.misionessecundarias.domain.model.ProgressSignalKind

/** Acceso a las señales de progreso de misiones en ejecución (HU-058). */
interface ProgressSignalRepository {
    /** Señales recientes de una misión propia, de la más nueva a la más antigua. */
    suspend fun getSignals(missionId: String): List<ProgressSignal>

    /** Envía una señal del usuario actual en una misión en la que fue aceptado. */
    suspend fun send(
        missionId: String,
        kind: ProgressSignalKind,
    )
}
