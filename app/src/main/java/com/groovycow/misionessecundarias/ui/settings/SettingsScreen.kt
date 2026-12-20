package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onChangePassword: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenMyReports: () -> Unit = {},
    onOpenCommunityRules: () -> Unit = {},
    onOpenSupportInbox: () -> Unit = {},
    onAccountDeactivated: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
    deactivateViewModel: DeactivateAccountViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == SettingsEvent.SignedOut) onSignedOut()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(PixelColors.Night).statusBarsPadding()) {
        SettingsHeader(onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsInfoSections(
                onChangePassword,
                onOpenPrivacyPolicy,
                onOpenMyReports,
                onOpenCommunityRules,
                onOpenGuide,
                onOpenSupportInbox,
            )
            SettingsAccountSection(
                isSigningOut = state.isSigningOut,
                onSignOut = viewModel::requestSignOut,
                onDeactivate = deactivateViewModel::open,
            )
        }
        PixelGround()
    }

    if (state.showConfirm || state.isSigningOut) {
        SignOutConfirmDialog(
            onConfirm = viewModel::signOut,
            onDismiss = viewModel::dismissConfirm,
            isLoading = state.isSigningOut,
        )
    }

    DeactivateAccountDialogHost(deactivateViewModel, onAccountDeactivated)

    state.error?.let { message ->
        PixelDialog(
            title = "NO FUE POSIBLE CERRAR SESIÓN",
            titleColor = PixelColors.Redstone,
            message = message,
            onDismiss = viewModel::dismissError,
        ) {
            PixelTextButton("ACEPTAR", viewModel::dismissError, Modifier.fillMaxWidth(), PixelColors.Gold, PixelColors.OnGold)
        }
    }
}

@Composable
private fun DeactivateAccountDialogHost(
    viewModel: DeactivateAccountViewModel,
    onAccountDeactivated: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == DeactivateAccountEvent.Deactivated) onAccountDeactivated()
        }
    }
    if (state.isDialogVisible) {
        DeactivateAccountDialog(
            state = state,
            onPasswordChange = viewModel::onPasswordChange,
            onConfirm = viewModel::confirm,
            onDismiss = viewModel::dismiss,
        )
    }
}
