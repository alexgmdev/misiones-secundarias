package com.groovycow.misionessecundarias.domain.model

/**
 * Progreso de gamificación del usuario actual.
 *
 * @property xpTotal XP total acumulada.
 * @property equippedFrame marco equipado, o `null` si no tiene.
 * @property unseenXpBefore XP total que el usuario vio por última vez cuando hay XP sin mostrar; `null` si no hay.
 */
data class PlayerProgress(
    val xpTotal: Int,
    val equippedFrame: CollectibleFrame?,
    val unseenXpBefore: Int?,
) {
    /** Nivel derivado de [xpTotal]. */
    val level: LevelProgress get() = LevelCalculator.progressFor(xpTotal)

    /** Indica si el nivel actual alcanza para usar [frame]. */
    fun isUnlocked(frame: CollectibleFrame): Boolean = level.level >= frame.requiredLevel

    companion object {
        /** Progreso vacío: nivel 1, sin marco (también cuando el SQL aún no está aplicado). */
        val EMPTY = PlayerProgress(xpTotal = 0, equippedFrame = null, unseenXpBefore = null)
    }
}

/** Progreso público de otro usuario (XP y marco visibles para los demás). */
data class PublicProgress(
    val userId: String,
    val xpTotal: Int,
    val equippedFrame: CollectibleFrame?,
)
