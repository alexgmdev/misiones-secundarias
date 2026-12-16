package com.groovycow.misionessecundarias.domain.model

import kotlin.math.sqrt

/**
 * Progreso dentro de un nivel.
 *
 * @property level nivel actual (mínimo 1).
 * @property xpIntoLevel XP acumulada dentro del nivel actual.
 * @property xpForNextLevel XP total que cuesta pasar del nivel actual al siguiente.
 */
data class LevelProgress(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int,
) {
    /** Fracción completada del nivel actual, entre 0 y 1. */
    val fraction: Float
        get() = if (xpForNextLevel <= 0) 0f else (xpIntoLevel.toFloat() / xpForNextLevel).coerceIn(0f, 1f)
}

/**
 * Curva de niveles pura; espejo en Kotlin de `public.level_for_xp` (SQL).
 *
 * Pasar del nivel N al N+1 cuesta `100·(N+1)` XP, por lo que la XP acumulada
 * para alcanzar el nivel L es `50·(L−1)·(L+2)`.
 */
object LevelCalculator {
    private const val BASE = 50
    private const val STEP_COST = 100

    /** XP total acumulada necesaria para alcanzar [level] (nivel 1 ⇒ 0). */
    fun xpToReachLevel(level: Int): Int = BASE * (level - 1) * (level + 2)

    /** Calcula el progreso para [xpTotal]; valores negativos se tratan como 0. */
    fun progressFor(xpTotal: Int): LevelProgress {
        val xp = xpTotal.coerceAtLeast(0)
        var level = ((-1 + sqrt(1.0 + 4 * (2 + xp / BASE.toDouble()))) / 2).toInt().coerceAtLeast(1)
        while (xpToReachLevel(level) > xp) level--
        while (xpToReachLevel(level + 1) <= xp) level++
        return LevelProgress(
            level = level,
            xpIntoLevel = xp - xpToReachLevel(level),
            xpForNextLevel = STEP_COST * (level + 1),
        )
    }
}
