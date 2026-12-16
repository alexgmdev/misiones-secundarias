package com.groovycow.misionessecundarias.ui.components

import com.groovycow.misionessecundarias.domain.model.LevelCalculator

/** Número de bloques de la barra de XP pixel. */
const val XP_BAR_BLOCKS = 10

/**
 * Datos de presentación del progreso de XP derivados de la XP total.
 *
 * @property level nivel actual.
 * @property xpIntoLevel XP acumulada dentro del nivel.
 * @property xpForNextLevel costo en XP del siguiente nivel.
 * @property fraction fracción completada del nivel (0 a 1).
 */
data class XpDisplay(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int,
    val fraction: Float,
) {
    /** Etiqueta completa, p. ej. "Nivel 4 - 350 / 500 XP". */
    val fullLabel: String get() = "Nivel $level - $xpLabel"

    /** Título del nivel en mayúsculas, p. ej. "NIVEL 4". */
    val levelTitle: String get() = "NIVEL $level"

    /** XP dentro del nivel, p. ej. "350 / 500 XP". */
    val xpLabel: String get() = "$xpIntoLevel / $xpForNextLevel XP"

    /** Texto de XP faltante para el siguiente nivel. */
    val remainingLabel: String get() = "Te faltan ${xpForNextLevel - xpIntoLevel} XP para el nivel ${level + 1}"

    /** Bloques llenos de la barra de [XP_BAR_BLOCKS] bloques. */
    val filledBlocks: Int get() = (fraction * XP_BAR_BLOCKS).toInt().coerceIn(0, XP_BAR_BLOCKS)

    companion object {
        /** Construye la presentación para [xpTotal] (negativos se tratan como 0). */
        fun from(xpTotal: Int): XpDisplay {
            val progress = LevelCalculator.progressFor(xpTotal)
            return XpDisplay(progress.level, progress.xpIntoLevel, progress.xpForNextLevel, progress.fraction)
        }
    }
}

/** Lógica pura de la animación de XP nueva del menú. */
object XpAnimationPlan {
    /** Devuelve la XP desde la que animar, o `null` si no hay XP nueva que mostrar. */
    fun startXp(
        xpTotal: Int,
        unseenXpBefore: Int?,
    ): Int? {
        if (unseenXpBefore == null) return null
        val start = unseenXpBefore.coerceAtLeast(0)
        return if (start < xpTotal) start else null
    }

    /** XP mostrada en un instante de la animación; [fraction] se limita a 0..1. */
    fun xpAt(
        startXp: Int,
        endXp: Int,
        fraction: Float,
    ): Int = startXp + ((endXp - startXp) * fraction.coerceIn(0f, 1f)).toInt()

    /** Cantidad de niveles que se suben al pasar de [startXp] a [endXp]. */
    fun levelsGained(
        startXp: Int,
        endXp: Int,
    ): Int = LevelCalculator.progressFor(endXp).level - LevelCalculator.progressFor(startXp).level
}
