package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.repository.UserBlockRepository

class BlockUserUseCase(
    private val repository: UserBlockRepository,
) {
    suspend operator fun invoke(userId: String): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(
                IllegalArgumentException("El identificador del usuario no es válido."),
            )
        }

        return repository.blockUser(userId)
    }
}
