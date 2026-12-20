package com.groovycow.misionessecundarias.domain.model

/** Estado de la cuenta del usuario autenticado, según `get_my_account_status()`. */
enum class AccountStatus {
    /** Cuenta sin suspensión ni desactivación. */
    ACTIVE,

    /** Cuenta suspendida por moderación: solo puede apelar. */
    SUSPENDED,

    /** Cuenta desactivada (HU-012): no puede volver a ingresar. */
    DEACTIVATED,
    ;

    companion object {
        /**
         * Convierte el texto del servidor (`Activa`, `Suspendida`, `Desactivada`) en un estado.
         *
         * @param value Texto recibido; se ignoran mayúsculas y espacios laterales.
         * @return El estado correspondiente; cualquier valor desconocido o nulo se trata como [ACTIVE].
         */
        fun fromRemote(value: String?): AccountStatus =
            when (value?.trim()?.lowercase()) {
                "suspendida" -> SUSPENDED
                "desactivada" -> DEACTIVATED
                else -> ACTIVE
            }
    }
}
