package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.profile.components.PixelTextField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Acción "Desactivar cuenta" del moderador sobre un reporte de usuario (HU-012): diálogo con motivo obligatorio, sin contraseña.
 *
 * @param report Reporte de usuario en revisión.
 * @param nickname Apodo del usuario reportado, para el título del diálogo.
 * @param onDeactivated Se invoca cuando la cuenta quedó desactivada.
 */
@Composable
fun ModeratorDeactivateAccountAction(
    report: ModerationReport,
    nickname: String,
    onDeactivated: () -> Unit,
    viewModel: ModeratorDeactivateAccountViewModel =
        koinViewModel(key = "deactivate-reported-user-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(state.isDeactivated) {
        if (state.isDeactivated) {
            showDialog = false
            onDeactivated()
        }
    }

    if (state.isDeactivated) {
        Text(state.message.orEmpty(), style = PixelBodyStyle, color = PixelColors.Grass)
        return
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(PixelColors.Edge)
                .padding(4.dp)
                .border(3.dp, PixelColors.Redstone)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("DESACTIVAR CUENTA", style = PixelTitleStyle.copy(fontSize = 9.sp), color = DeactivatePink)
        Text(
            "Desactiva y anonimiza la cuenta si la falta es irreparable.",
            style = PixelBodyStyle.copy(fontSize = 7.sp),
            color = PixelColors.MutedText,
        )
        val enabled = !state.isDeactivating
        PixelButton(
            onClick = if (enabled) ({ showDialog = true }) else ({}),
            modifier = Modifier.fillMaxWidth().semantics { if (!enabled) disabled() },
            color = if (enabled) PixelColors.Redstone else PixelColors.Slot,
        ) {
            Text("DESACTIVAR", style = PixelTitleStyle, color = if (enabled) PixelColors.OnRedstone else PixelColors.MutedText)
        }
    }

    if (showDialog) {
        DeactivateConfirmDialog(
            nickname = nickname,
            state = state,
            reason = reason,
            onReasonChange = { reason = it },
            onConfirm = { viewModel.deactivate(reason) },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun DeactivateConfirmDialog(
    nickname: String,
    state: ModeratorDeactivateAccountUiState,
    reason: String,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PixelDialog(
        title = "¿DESACTIVAR LA CUENTA DE $nickname?",
        titleColor = DeactivatePink,
        message = "La cuenta se anonimizará y no podrá volver a ingresar. El reporte quedará resuelto.",
        onDismiss = { if (!state.isDeactivating) onDismiss() },
    ) {
        PixelTextField(
            value = reason,
            onValueChange = { if (!state.isDeactivating && it.length <= 500) onReasonChange(it) },
            label = "MOTIVO",
            singleLine = false,
            minLines = 3,
            counterText = "${reason.length}/500",
        )
        state.message?.takeIf { state.hasError }?.let {
            Text(
                it,
                style = PixelBodyStyle,
                color = DeactivatePink,
                modifier = Modifier.fillMaxWidth().background(DeactivateErrorBackground).border(4.dp, PixelColors.Redstone).padding(12.dp),
            )
        }
        val enabled = !state.isDeactivating
        PixelButton(
            onClick = if (enabled) onConfirm else ({}),
            modifier = Modifier.fillMaxWidth().semantics { if (!enabled) disabled() },
            color = if (enabled) PixelColors.Redstone else PixelColors.Slot,
        ) {
            if (state.isDeactivating) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PixelColors.Text)
            } else {
                Text("DESACTIVAR", style = PixelTitleStyle, color = PixelColors.OnRedstone)
            }
        }
        PixelTextButton(
            text = "CANCELAR",
            onClick = if (enabled) onDismiss else ({}),
            modifier = Modifier.fillMaxWidth().semantics { if (!enabled) disabled() },
            color = if (enabled) PixelColors.Stone else PixelColors.Slot,
            textColor = if (enabled) PixelColors.Edge else PixelColors.MutedText,
        )
    }
}

private val DeactivatePink = Color(0xFFFF9A8C)
private val DeactivateErrorBackground = Color(0xFF3A1512)
