package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.AdminValidationException
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import kotlin.coroutines.cancellation.CancellationException

/** Consulta las métricas agregadas disponibles para moderación. */
class GetPublicationMetricsUseCase(
    private val adminRepository: AdminRepository,
) {
    suspend operator fun invoke(): Result<PublicationMetrics> {
        return try {
            if (adminRepository.getUserRole() != MODERATOR_ROLE) {
                throw AdminValidationException(AdminError.AccessDenied)
            }

            Result.success(adminRepository.getPublicationMetrics())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    private companion object {
        // Las políticas de lectura de Supabase también exigen este valor exacto.
        const val MODERATOR_ROLE = "moderator"
    }
}
