package com.groovycow.misionessecundarias.domain.model

/**
 * Marcos coleccionables de avatar; espejo de la tabla `collectible_frames`.
 *
 * @property code código almacenado en `profiles.equipped_frame`.
 * @property displayName nombre mostrado al usuario.
 * @property requiredLevel nivel mínimo para desbloquearlo.
 */
enum class CollectibleFrame(
    val code: String,
    val displayName: String,
    val requiredLevel: Int,
) {
    WOOD("madera", "Marco de Madera", 3),
    BRONZE("bronce", "Marco de Bronce", 5),
    SILVER("plata", "Marco de Plata", 10),
    GOLD("oro", "Marco de Oro", 15),
    DIAMOND("diamante", "Marco de Diamante", 20),
    ;

    companion object {
        /** Devuelve el marco con ese [code], o `null` si es nulo o desconocido. */
        fun fromCode(code: String?): CollectibleFrame? = entries.firstOrNull { it.code == code }
    }
}
