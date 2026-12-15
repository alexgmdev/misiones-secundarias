package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.components.PixelActionButton
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.components.PixelReasonDialog
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedUserSuspensionAction(
    report: ModerationReport,
    accountStatus: String,
    onSuspended: () -> Unit,
    viewModel: ReportedUserSuspensionViewModel =
        koinViewModel(key = "suspend-reported-user-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(state.isSuspended) { if (state.isSuspended) onSuspended() }

    if (accountStatus == "Suspendida" || state.isSuspended) {
        Text("Cuenta suspendida.", style = PixelBodyStyle, color = PixelColors.Redstone)
    } else {
        Text(
            "Suspende el acceso cuando confirmes una falta grave o reiterada.",
            style = PixelMetaStyle,
            color = PixelColors.MutedText,
        )
        PixelActionButton(
            text = "SUSPENDER CUENTA",
            onClick = { showDialog = true },
            color = PixelColors.Redstone,
            textColor = PixelColors.OnRedstone,
            enabled = !state.isSuspending,
        )
        state.message?.let {
            Text(it, style = PixelMetaStyle, color = if (state.hasError) PixelColors.Redstone else PixelColors.Grass)
        }
    }

    if (showDialog) {
        PixelReasonDialog(
            title = "¿SUSPENDER LA CUENTA?",
            message = "La cuenta solo podrá enviar una apelación. Las sesiones abiertas pierden el acceso.",
            reason = reason,
            onReasonChange = { reason = it },
            isSaving = state.isSuspending,
            error = state.message?.takeIf { state.hasError },
            onConfirm = { viewModel.suspend(reason) },
            onDismiss = { showDialog = false },
        )
    }
}
