package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.AuthRepository

/** Entrega el identificador del usuario de la sesión activa. */
class GetCurrentUserIdUseCase(
    private val repository: AuthRepository,
) {
    /** @return UUID del usuario de la sesión, o `null` si no hay sesión. */
    operator fun invoke(): String? = repository.currentUserId()
}
