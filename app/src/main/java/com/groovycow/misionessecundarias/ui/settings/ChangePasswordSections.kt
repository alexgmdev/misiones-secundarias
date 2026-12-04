package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.AuthError
import com.groovycow.misionessecundarias.domain.usecase.ChangePasswordField
import com.groovycow.misionessecundarias.ui.auth.toMessage
import com.groovycow.misionessecundarias.ui.components.PixelPasswordField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

private val DangerText = Color(0xFFFF9A8C)
private val ErrorBackground = Color(0xFF3A1512)

/** Encabezado con botón cuadrado de volver y el título "CAMBIAR CONTRASEÑA". */
@Composable
internal fun ChangePasswordHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack, modifier = Modifier.size(52.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("CAMBIAR CONTRASEÑA", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

/** Panel con los tres campos de contraseña y, debajo, el error general si lo hay. */
@Composable
internal fun ChangePasswordFields(
    state: ChangePasswordUiState,
    onCurrentChange: (String) -> Unit,
    onNewChange: (String) -> Unit,
    onConfirmationChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PixelPanel {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelPasswordField(
                    value = state.current,
                    onValueChange = onCurrentChange,
                    label = "CONTRASEÑA ACTUAL",
                    errorText =
                        state.fieldErrors[ChangePasswordField.Current]?.toMessage()
                            ?: state.error?.toMessage()?.takeIf { state.error == AuthError.IncorrectCurrentPassword },
                )
                PixelPasswordField(
                    value = state.new,
                    onValueChange = onNewChange,
                    label = "NUEVA CONTRASEÑA",
                    errorText =
                        state.fieldErrors[ChangePasswordField.New]?.toMessage()
                            ?: state.error?.toMessage()?.takeIf { state.error == AuthError.SamePassword },
                )
                PixelPasswordField(
                    value = state.confirmation,
                    onValueChange = onConfirmationChange,
                    label = "CONFIRMAR NUEVA CONTRASEÑA",
                    errorText = state.fieldErrors[ChangePasswordField.Confirmation]?.toMessage(),
                )
            }
        }
        GeneralError(state.error)
    }
}

/** Muestra los errores de red o servidor; los de actual incorrecta y nueva igual se muestran bajo su campo. */
@Composable
private fun GeneralError(error: AuthError?) {
    if (error == null || error == AuthError.IncorrectCurrentPassword || error == AuthError.SamePassword) return
    Text(
        text = error.toMessage(),
        style = PixelBodyStyle,
        color = DangerText,
        modifier = Modifier.fillMaxWidth().background(ErrorBackground).border(4.dp, PixelColors.Redstone).padding(12.dp),
    )
}

/** Barra de acción fija al pie: botón "ACTUALIZAR CONTRASEÑA" (con spinner al cargar) y franja de suelo. */
@Composable
internal fun ChangePasswordActionBar(
    isLoading: Boolean,
    onSubmit: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        PixelButton(
            onClick = if (isLoading) ({}) else onSubmit,
            modifier =
                Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .semantics { if (isLoading) disabled() },
            color = if (isLoading) PixelColors.Slot else PixelColors.Grass,
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PixelColors.Text)
            } else {
                Text("ACTUALIZAR CONTRASEÑA", style = PixelTitleStyle, color = PixelColors.OnGrass, textAlign = TextAlign.Center)
            }
        }
        PixelGround()
    }
}

/** Diálogo de éxito tras cambiar la contraseña. */
@Composable
internal fun ChangePasswordSuccessDialog(onAccept: () -> Unit) {
    PixelDialog(
        title = "CONTRASEÑA ACTUALIZADA",
        titleColor = PixelColors.Grass,
        message = "Tu contraseña se cambió correctamente.",
        onDismiss = onAccept,
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(64.dp).pixelBlock(PixelColors.Grass), contentAlignment = Alignment.Center) {
            Text("✓", style = PixelTitleStyle, color = PixelColors.OnGrass)
        }
        PixelTextButton("ACEPTAR", onAccept, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
    }
}
