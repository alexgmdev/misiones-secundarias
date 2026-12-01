package com.groovycow.misionessecundarias.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groovycow.misionessecundarias.domain.model.SessionState
import com.groovycow.misionessecundarias.domain.usecase.GetMyAccountStatusUseCase
import com.groovycow.misionessecundarias.domain.usecase.IsProfileCompleteUseCase
import com.groovycow.misionessecundarias.domain.usecase.ObserveSessionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Pantalla con la que debe arrancar la aplicación. */
enum class StartDestination {
    /** Aún se está leyendo la sesión guardada. */
    LOADING,

    /** No hay sesión: ir a inicio de sesión. */
    LOGIN,

    /** Hay sesión: ir al menú principal. */
    MAIN_MENU,

    /** Hay sesión pero el perfil está incompleto: ir a "Crea tu perfil" (HU-005). */
    PROFILE_SETUP,

    /** Sesión autenticada pero limitada al flujo de apelación. */
    ACCOUNT_APPEAL,
}

/**
 * ViewModel de sesión: decide una sola vez la pantalla inicial y mantiene disponible
 * el estado actual para impedir el acceso a pantallas protegidas cuando no hay sesión.
 *
 * @param observeSession Caso de uso que observa el estado de la sesión.
 * @param isProfileComplete Caso de uso del gate de perfil completo (HU-005); cualquier fallo deja pasar.
 */
class SessionViewModel(
    observeSession: ObserveSessionUseCase,
    private val isProfileComplete: IsProfileCompleteUseCase,
    private val getMyAccountStatus: GetMyAccountStatusUseCase,
) : ViewModel() {
    private val _startDestination = MutableStateFlow(StartDestination.LOADING)
    private val _isLoggedIn = MutableStateFlow(false)
    private val _isSessionResolved = MutableStateFlow(false)
    private val _isAccountSuspended = MutableStateFlow(false)

    /** Destino inicial: LOADING hasta conocer el estado de la sesión, luego fijo. */
    val startDestination: StateFlow<StartDestination> = _startDestination.asStateFlow()

    /** `true` únicamente cuando el usuario tiene una sesión válida. */
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    /** Evita decidir la navegación antes de terminar de leer la sesión guardada. */
    val isSessionResolved: StateFlow<Boolean> = _isSessionResolved.asStateFlow()

    val isAccountSuspended: StateFlow<Boolean> = _isAccountSuspended.asStateFlow()

    init {
        viewModelScope.launch {
            observeSession().collect { state ->
                if (state != SessionState.LOADING) {
                    updateLoginState(state == SessionState.AUTHENTICATED)
                }
                if (_startDestination.value == StartDestination.LOADING && state != SessionState.LOADING) {
                    _startDestination.value =
                        if (state == SessionState.AUTHENTICATED) {
                            resolveAuthenticatedStart()
                        } else {
                            StartDestination.LOGIN
                        }
                }
            }
        }
    }

    /** Actualiza inmediatamente la validación global después de iniciar o cerrar sesión. */
    fun updateLoginState(isLoggedIn: Boolean) {
        _isLoggedIn.value = isLoggedIn
        _isSessionResolved.value = true
        if (!isLoggedIn) _isAccountSuspended.value = false
    }

    /**
     * Gate de perfil tras iniciar sesión: consulta si el perfil está completo (D10).
     *
     * @param onResult Recibe `true` para ir al menú principal (perfil completo o fallo de la consulta, el gate falla abierto)
     * y `false` para ir a "Crea tu perfil".
     */
    fun checkProfileGate(onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(isProfileComplete().getOrDefault(true)) }
    }

    fun checkAccountAccess(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = getMyAccountStatus()
            val suspended = result.getOrElse { _isAccountSuspended.value }
            if (result.isSuccess) _isAccountSuspended.value = suspended
            onResult(suspended)
        }
    }

    fun refreshAccountAccess() {
        if (!_isLoggedIn.value) return
        checkAccountAccess { }
    }

    private suspend fun resolveAuthenticatedStart(): StartDestination {
        val suspended = getMyAccountStatus().getOrDefault(false)
        _isAccountSuspended.value = suspended
        if (suspended) return StartDestination.ACCOUNT_APPEAL
        return if (isProfileComplete().getOrDefault(true)) StartDestination.MAIN_MENU else StartDestination.PROFILE_SETUP
    }
}
