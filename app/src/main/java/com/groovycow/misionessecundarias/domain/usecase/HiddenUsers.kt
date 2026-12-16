package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository

/**
 * Personas cuyo contenido se oculta por estar bloqueadas (HU-100).
 *
 * Si la lista no se puede leer no se oculta nada, para no dejar la pantalla sin contenido.
 */
internal suspend fun UserBlockRepository?.hiddenUserIds(): Set<String> = this?.getBlockedUserIds()?.getOrNull().orEmpty()
