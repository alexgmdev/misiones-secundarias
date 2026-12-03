package com.groovycow.misionessecundarias.ui.auth

import com.groovycow.misionessecundarias.domain.model.AccountStatus
import com.groovycow.misionessecundarias.domain.model.SessionState
import com.groovycow.misionessecundarias.domain.usecase.GetAccountStatusUseCase
import com.groovycow.misionessecundarias.domain.usecase.IsProfileCompleteUseCase
import com.groovycow.misionessecundarias.domain.usecase.ObserveSessionUseCase
import com.groovycow.misionessecundarias.domain.usecase.SignOutUseCase
import com.groovycow.misionessecundarias.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SessionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun profileCheck(result: Result<Boolean>): IsProfileCompleteUseCase {
        val useCase = mockk<IsProfileCompleteUseCase>()
        coEvery { useCase() } returns result
        return useCase
    }

    private fun accountStatusCheck(result: Result<AccountStatus> = Result.success(AccountStatus.ACTIVE)): GetAccountStatusUseCase {
        val useCase = mockk<GetAccountStatusUseCase>()
        coEvery { useCase() } returns result
        return useCase
    }

    private val signOut = mockk<SignOutUseCase>().also { coEvery { it() } returns Result.success(Unit) }

    private fun viewModelFor(
        states: MutableStateFlow<SessionState>,
        profileComplete: Result<Boolean> = Result.success(true),
        accountSuspended: Result<Boolean> = Result.success(false),
    ): SessionViewModel =
        viewModelWithStatus(
            states,
            profileComplete,
            accountSuspended.map {
                if (it) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
            },
        )

    private fun viewModelWithStatus(
        states: MutableStateFlow<SessionState>,
        profileComplete: Result<Boolean> = Result.success(true),
        status: Result<AccountStatus> = Result.success(AccountStatus.ACTIVE),
    ): SessionViewModel {
        val useCase = mockk<ObserveSessionUseCase>()
        every { useCase() } returns states
        return SessionViewModel(useCase, profileCheck(profileComplete), accountStatusCheck(status), signOut)
    }

    private fun gateResult(viewModel: SessionViewModel): Boolean? {
        var result: Boolean? = null
        viewModel.checkProfileGate { result = it }
        return result
    }

    @Test
    fun staysLoadingWhileSessionIsLoadingFromStorage() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.LOADING))

        assertEquals(StartDestination.LOADING, viewModel.startDestination.value)
        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(false, viewModel.isSessionResolved.value)
    }

    @Test
    fun goesToLoginWhenThereIsNoSession() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED))

        assertEquals(StartDestination.LOGIN, viewModel.startDestination.value)
        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(true, viewModel.isSessionResolved.value)
    }

    @Test
    fun goesToMainMenuWhenThereIsASession() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.AUTHENTICATED))

        assertEquals(StartDestination.MAIN_MENU, viewModel.startDestination.value)
        assertEquals(true, viewModel.isLoggedIn.value)
        assertEquals(true, viewModel.isSessionResolved.value)
    }

    @Test
    fun decidesOnlyOnceAfterLoading() {
        val states = MutableStateFlow(SessionState.LOADING)
        val viewModel = viewModelFor(states)

        states.value = SessionState.UNAUTHENTICATED
        states.value = SessionState.AUTHENTICATED

        assertEquals(StartDestination.LOGIN, viewModel.startDestination.value)
        assertEquals(true, viewModel.isLoggedIn.value)
    }

    @Test
    fun exposesLogoutAfterTheInitialDestinationWasResolved() {
        val states = MutableStateFlow(SessionState.AUTHENTICATED)
        val viewModel = viewModelFor(states)

        states.value = SessionState.UNAUTHENTICATED

        assertEquals(StartDestination.MAIN_MENU, viewModel.startDestination.value)
        assertEquals(false, viewModel.isLoggedIn.value)
    }

    @Test
    fun updatesTheBooleanStateExplicitlyAfterLoginAndLogout() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED))

        viewModel.updateLoginState(true)
        assertEquals(true, viewModel.isLoggedIn.value)

        viewModel.updateLoginState(false)
        assertEquals(false, viewModel.isLoggedIn.value)
    }

    @Test
    fun coldStartWithCompleteProfileGoesToMainMenu() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.AUTHENTICATED), Result.success(true))

        assertEquals(StartDestination.MAIN_MENU, viewModel.startDestination.value)
    }

    @Test
    fun coldStartWithIncompleteProfileGoesToProfileSetup() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.AUTHENTICATED), Result.success(false))

        assertEquals(StartDestination.PROFILE_SETUP, viewModel.startDestination.value)
        assertEquals(true, viewModel.isLoggedIn.value)
    }

    @Test
    fun coldStartGateFailsOpenToMainMenu() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.AUTHENTICATED), Result.failure(RuntimeException("sin red")))

        assertEquals(StartDestination.MAIN_MENU, viewModel.startDestination.value)
    }

    @Test
    fun coldStartWithoutSessionDoesNotQueryTheProfile() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED), Result.success(false))

        assertEquals(StartDestination.LOGIN, viewModel.startDestination.value)
    }

    @Test
    fun checkProfileGateReportsCompleteProfile() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED), Result.success(true))

        assertEquals(true, gateResult(viewModel))
    }

    @Test
    fun checkProfileGateReportsIncompleteProfile() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED), Result.success(false))

        assertEquals(false, gateResult(viewModel))
    }

    @Test
    fun checkProfileGateFailsOpenOnError() {
        val viewModel = viewModelFor(MutableStateFlow(SessionState.UNAUTHENTICATED), Result.failure(RuntimeException("sin red")))

        assertEquals(true, gateResult(viewModel))
    }

    // --- HU-012: estado de cuenta desactivada y no regresión de activa/suspendida ---

    @Test
    fun coldStartWithDeactivatedAccountSignsOutAndGoesToLoginWithNotice() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.AUTHENTICATED), status = Result.success(AccountStatus.DEACTIVATED))

        assertEquals(StartDestination.LOGIN, viewModel.startDestination.value)
        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(false, viewModel.isAccountSuspended.value)
        assertEquals(true, viewModel.accountDeactivatedNotice.value)
        coVerify(exactly = 1) { signOut() }
    }

    @Test
    fun checkAccountAccessWithDeactivatedAccountSignsOutAndNeverReportsSuspension() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.UNAUTHENTICATED), status = Result.success(AccountStatus.DEACTIVATED))
        viewModel.updateLoginState(true)
        var called = false

        viewModel.checkAccountAccess { called = true }

        assertEquals(false, called)
        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(false, viewModel.isAccountSuspended.value)
        assertEquals(true, viewModel.accountDeactivatedNotice.value)
        coVerify(exactly = 1) { signOut() }
    }

    @Test
    fun refreshAccountAccessWithDeactivatedAccountSignsOut() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.UNAUTHENTICATED), status = Result.success(AccountStatus.DEACTIVATED))
        viewModel.updateLoginState(true)

        viewModel.refreshAccountAccess()

        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(true, viewModel.accountDeactivatedNotice.value)
        coVerify(exactly = 1) { signOut() }
    }

    @Test
    fun deactivatedNoticeIsConsumedOnce() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.AUTHENTICATED), status = Result.success(AccountStatus.DEACTIVATED))

        viewModel.consumeAccountDeactivatedNotice()

        assertEquals(false, viewModel.accountDeactivatedNotice.value)
    }

    @Test
    fun signOutFailureStillLeavesTheDeactivatedAccountLoggedOutLocally() {
        coEvery { signOut() } returns Result.failure(RuntimeException("sin red"))
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.AUTHENTICATED), status = Result.success(AccountStatus.DEACTIVATED))

        assertEquals(false, viewModel.isLoggedIn.value)
        assertEquals(true, viewModel.accountDeactivatedNotice.value)
    }

    @Test
    fun suspendedAccountStillGoesToAppealOnColdStart() {
        val viewModel = viewModelWithStatus(MutableStateFlow(SessionState.AUTHENTICATED), status = Result.success(AccountStatus.SUSPENDED))

        assertEquals(StartDestination.ACCOUNT_APPEAL, viewModel.startDestination.value)
        assertEquals(true, viewModel.isAccountSuspended.value)
        assertEquals(true, viewModel.isLoggedIn.value)
        assertEquals(false, viewModel.accountDeactivatedNotice.value)
        coVerify(exactly = 0) { signOut() }
    }

    @Test
    fun suspendedAccountReportsTrueFromCheckAccountAccess() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.UNAUTHENTICATED), status = Result.success(AccountStatus.SUSPENDED))
        viewModel.updateLoginState(true)
        var result: Boolean? = null

        viewModel.checkAccountAccess { result = it }

        assertEquals(true, result)
        assertEquals(true, viewModel.isAccountSuspended.value)
        coVerify(exactly = 0) { signOut() }
    }

    @Test
    fun activeAccountReportsFalseAndKeepsTheSession() {
        val viewModel = viewModelWithStatus(MutableStateFlow(SessionState.UNAUTHENTICATED), status = Result.success(AccountStatus.ACTIVE))
        viewModel.updateLoginState(true)
        var result: Boolean? = null

        viewModel.checkAccountAccess { result = it }

        assertEquals(false, result)
        assertEquals(true, viewModel.isLoggedIn.value)
        assertEquals(false, viewModel.accountDeactivatedNotice.value)
        coVerify(exactly = 0) { signOut() }
    }

    @Test
    fun statusQueryFailureKeepsThePreviousSuspensionValue() {
        val viewModel =
            viewModelWithStatus(MutableStateFlow(SessionState.UNAUTHENTICATED), status = Result.failure(RuntimeException("sin red")))
        viewModel.updateLoginState(true)
        var result: Boolean? = null

        viewModel.checkAccountAccess { result = it }

        assertEquals(false, result)
        coVerify(exactly = 0) { signOut() }
    }
}
