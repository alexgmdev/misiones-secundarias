package com.groovycow.misionessecundarias.ui.settings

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.groovycow.misionessecundarias.ui.components.PixelPasswordField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Advertencia mostrada antes de desactivar la cuenta (texto de la spec HU-012). */
const val DEACTIVATE_ACCOUNT_WARNING =
    "Tu perfil se anonimizará y no podrás volver a ingresar con esta cuenta. " +
        "Tu historial se conserva de forma anónima. Esta acción no se puede deshacer."

/**
 * Diálogo pixel de desactivación de cuenta (HU-012): advertencia, contraseña actual con Mostrar/Ocultar y confirmación.
 *
 * @param state Estado del diálogo.
 * @param onPasswordChange Se invoca al editar la contraseña.
 * @param onConfirm Se invoca al presionar "Desactivar cuenta".
 * @param onDismiss Se invoca al presionar "Cancelar".
 */
@Composable
fun DeactivateAccountDialog(
    state: DeactivateAccountUiState,
    onPasswordChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("¿DESACTIVAR TU CUENTA?", style = PixelTitleStyle, color = DangerText)
                Text(DEACTIVATE_ACCOUNT_WARNING, style = PixelBodyStyle, color = PixelColors.Text)
                PixelPasswordField(
                    value = state.password,
                    onValueChange = { if (!state.isLoading) onPasswordChange(it) },
                    label = "CONTRASEÑA ACTUAL",
                    errorText = state.passwordError,
                )
                state.error?.let { ErrorBox(it) }
                DeactivateActions(state, onConfirm, onDismiss)
            }
        }
    }
}

@Composable
private fun ErrorBox(message: String) {
    Text(
        message,
        style = PixelBodyStyle,
        color = DangerText,
        modifier = Modifier.fillMaxWidth().background(ErrorBackground).border(4.dp, PixelColors.Redstone).padding(12.dp),
    )
}

@Composable
private fun DeactivateActions(
    state: DeactivateAccountUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canConfirm = state.canConfirm
    PixelButton(
        onClick = if (canConfirm) onConfirm else ({}),
        modifier = Modifier.fillMaxWidth().semantics { if (!canConfirm) disabled() },
        color = if (canConfirm) PixelColors.Redstone else PixelColors.Slot,
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PixelColors.Text)
        } else {
            Text(
                "DESACTIVAR CUENTA",
                style = PixelTitleStyle,
                color = if (canConfirm) PixelColors.OnRedstone else PixelColors.MutedText,
            )
        }
    }
    PixelTextButton(
        "CANCELAR",
        if (state.isLoading) ({}) else onDismiss,
        Modifier.fillMaxWidth().semantics { if (state.isLoading) disabled() },
        if (state.isLoading) PixelColors.Slot else PixelColors.Stone,
        if (state.isLoading) PixelColors.MutedText else PixelColors.Edge,
    )
}

private val DangerText = Color(0xFFFF9A8C)
private val ErrorBackground = Color(0xFF3A1512)
