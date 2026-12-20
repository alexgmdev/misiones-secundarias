package com.groovycow.misionessecundarias.domain.usecase

import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.model.AuthException
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import com.groovycow.misionessecundarias.domain.repository.AuthRepository
import com.groovycow.misionessecundarias.domain.repository.ProfileRepository
import com.groovycow.misionessecundarias.domain.validation.FieldError
import kotlin.coroutines.cancellation.CancellationException

/**
 * Fallo de validación local de la desactivación (no se llamó al backend).
 *
 * @property error Error de validación del campo de contraseña.
 */
class DeactivateAccountValidationException(val error: FieldError) : Exception(error.toString())

/**
 * Desactiva la cuenta propia (HU-012): exige la contraseña actual (reautenticación como en HU-010), borra la foto
 * del bucket (si falla, continúa), ejecuta `deactivate_my_account()` y cierra la sesión.
 */
class DeactivateAccountUseCase(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val accountAccessRepository: AccountAccessRepository,
) {
    /**
     * @param password Contraseña actual digitada.
     * @return [Result.success] si la cuenta quedó desactivada y la sesión cerrada. [Result.failure] con
     * [DeactivateAccountValidationException] (contraseña vacía), con [AuthException] ([AuthError.IncorrectCurrentPassword],
     * [AuthError.NoConnection] o [AuthError.ServerError]) si falla la reautenticación, o con el error del RPC
     * ([IllegalStateException] con mensaje de negocio, o de red); en todos los fallos la sesión no se cierra.
     * @throws CancellationException Si se cancela la coroutine.
     */
    suspend operator fun invoke(password: String): Result<Unit> =
        if (password.isEmpty()) {
            Result.failure(DeactivateAccountValidationException(FieldError.Required))
        } else {
            reauthenticate(password) ?: deactivateAndSignOut()
        }

    /** @return `null` si la reautenticación fue correcta; si no, el [Result] de fallo que debe devolverse. */
    private suspend fun reauthenticate(password: String): Result<Unit>? {
        val email = authRepository.currentUserEmail() ?: return Result.failure(AuthException(AuthError.ServerError))
        val reauth = authCatching { authRepository.signIn(email, password) }
        return reauth.exceptionOrNull()?.let { Result.failure(AuthException(it.toReauthError())) }
    }

    private suspend fun deactivateAndSignOut(): Result<Unit> {
        deletePhotoIgnoringFailure()
        return try {
            accountAccessRepository.deactivateMyAccount()
            runSignOutIgnoringFailure()
            Result.success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    private suspend fun deletePhotoIgnoringFailure() {
        try {
            profileRepository.deleteMyPhoto()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (ignored: Exception) {
            // La foto es opcional: si no se pudo borrar, la desactivación continúa (photo_url queda nulo en el RPC).
        }
    }

    private suspend fun runSignOutIgnoringFailure() {
        try {
            authRepository.signOut()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (ignored: Exception) {
            // La cuenta ya está desactivada: el token deja de dar acceso aunque el cierre de sesión falle.
        }
    }

    private fun Throwable?.toReauthError(): AuthError =
        when (val error = (this as? AuthException)?.error) {
            AuthError.InvalidCredentials -> AuthError.IncorrectCurrentPassword
            AuthError.NoConnection -> error
            else -> AuthError.ServerError
        }
}
