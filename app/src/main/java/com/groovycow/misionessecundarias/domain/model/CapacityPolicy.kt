package com.groovycow.misionessecundarias.domain.model

/** Comportamiento al completar el cupo máximo de participantes (HU-037). */
enum class CapacityPolicy(
    /** Valor almacenado en la columna `missions.capacity_policy`. */
    val databaseValue: String,
) {
    /** Cierra las postulaciones cuando se completa el cupo. */
    CERRAR("cerrar"),

    /** Mantiene las postulaciones en lista de espera al completar el cupo. */
    LISTA_ESPERA("lista_espera"),
}

/** Reglas de negocio derivadas de la política de cupo. */
object CapacityPolicyRules {
    /**
     * Indica si la misión debe cerrar sus postulaciones al completar el cupo.
     *
     * @param policy Valor persistido en `missions.capacity_policy`.
     * @return `true` para cerrar; `false` cuando se habilita lista de espera.
     */
    fun closesApplicationsWhenFull(policy: String): Boolean = policy != CapacityPolicy.LISTA_ESPERA.databaseValue
}
