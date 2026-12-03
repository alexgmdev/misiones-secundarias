package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Advertencia mostrada antes de desactivar la cuenta (texto de la spec HU-012). */
const val DEACTIVATE_ACCOUNT_WARNING =
    "Tu perfil se anonimizará y no podrás volver a ingresar con esta cuenta. " +
        "Tu historial se conserva de forma anónima. Esta acción no se puede deshacer."

/**
 * Diálogo de desactivación de cuenta (HU-012): advertencia, contraseña actual con Mostrar/Ocultar y confirmación.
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
    var showPassword by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFFFFCF3),
        title = { Text("¿Desactivar tu cuenta?", color = DeactivateCoral, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text(DEACTIVATE_ACCOUNT_WARNING, color = Color(0xFF594A3C))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Contraseña actual") },
                    singleLine = true,
                    enabled = !state.isLoading,
                    isError = state.passwordError != null,
                    supportingText = state.passwordError?.let { error -> { Text(error) } },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "Ocultar" else "Mostrar") }
                    },
                )
                state.error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = DeactivateCoral)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = state.canConfirm) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = DeactivateCoral)
                } else {
                    Text("Desactivar cuenta", color = DeactivateCoral, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isLoading) { Text("Cancelar") } },
    )
}

private val DeactivateCoral = Color(0xFFE85D3F)
