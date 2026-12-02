package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.NaturePalette

/** Título por defecto de la confirmación de cierre de sesión. */
const val SIGN_OUT_TITLE = "¿Cerrar sesión?"

/** Mensaje por defecto de la confirmación de cierre de sesión. */
const val SIGN_OUT_MESSAGE = "Tendrás que volver a iniciar sesión para usar la app."

/** Título de la confirmación para el rol de moderación. */
const val MODERATOR_SIGN_OUT_TITLE = "¿Cerrar sesión de moderación?"

/** Mensaje de la confirmación para el rol de moderación. */
const val MODERATOR_SIGN_OUT_MESSAGE = "Se cerrará el acceso al panel de moderación en este dispositivo."

/**
 * Ventana emergente reutilizable (sin estado) que pide confirmar el cierre de sesión.
 *
 * Mientras [isLoading] es verdadero ambos botones quedan deshabilitados.
 */
@Composable
fun SignOutConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = SIGN_OUT_TITLE,
    message: String = SIGN_OUT_MESSAGE,
    isLoading: Boolean = false,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = NaturePalette.CreamSurface,
        title = { Text(title, color = NaturePalette.ForestGreen, fontWeight = FontWeight.ExtraBold) },
        text = { Text(message, color = NaturePalette.ForestGreen) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isLoading) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Cerrar sesión", color = NaturePalette.AlertCoral, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Cancelar", color = NaturePalette.ForestGreen)
            }
        },
    )
}
