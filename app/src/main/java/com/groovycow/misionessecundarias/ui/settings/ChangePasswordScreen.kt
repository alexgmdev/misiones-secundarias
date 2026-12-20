package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla pixel de cambio de contraseña desde Ajustes → Seguridad (HU-010).
 *
 * @param onBack Acción al volver a Ajustes (flecha o cierre del diálogo de éxito).
 * @param viewModel ViewModel del formulario.
 */
@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().background(PixelColors.Night).statusBarsPadding().imePadding()) {
        ChangePasswordHeader(onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            ChangePasswordFields(
                state = state,
                onCurrentChange = viewModel::onCurrentChange,
                onNewChange = viewModel::onNewChange,
                onConfirmationChange = viewModel::onConfirmationChange,
            )
        }
        ChangePasswordActionBar(isLoading = state.isLoading, onSubmit = viewModel::submit)
    }

    if (state.isChanged) {
        ChangePasswordSuccessDialog(onAccept = onBack)
    }
}
