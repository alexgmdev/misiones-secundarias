package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

/** Título por defecto de la confirmación de cierre de sesión. */
const val SIGN_OUT_TITLE = "¿Cerrar sesión?"

/** Mensaje por defecto de la confirmación de cierre de sesión. */
const val SIGN_OUT_MESSAGE = "Tendrás que volver a iniciar sesión para usar la app."

/** Título de la confirmación para el rol de moderación. */
const val MODERATOR_SIGN_OUT_TITLE = "¿Cerrar sesión de moderación?"

/** Mensaje de la confirmación para el rol de moderación. */
const val MODERATOR_SIGN_OUT_MESSAGE = "Se cerrará el acceso al panel de moderación en este dispositivo."

/**
 * Ventana emergente reutilizable (sin estado) que pide confirmar el cierre de sesión, con el estilo pixel.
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
    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        PixelPanel(modifier = modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title.uppercase(), style = PixelTitleStyle, color = PixelColors.Gold)
                Text(message, style = PixelBodyStyle, color = PixelColors.Text)
                if (isLoading) {
                    PixelButton(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth().semantics { disabled() },
                        color = PixelColors.Slot,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PixelColors.Text)
                    }
                } else {
                    PixelTextButton("CERRAR SESIÓN", onConfirm, Modifier.fillMaxWidth(), PixelColors.Gold, PixelColors.OnGold)
                }
                PixelTextButton(
                    "CANCELAR",
                    if (isLoading) ({}) else onDismiss,
                    Modifier.fillMaxWidth().semantics { if (isLoading) disabled() },
                    if (isLoading) PixelColors.Slot else PixelColors.Stone,
                    if (isLoading) PixelColors.MutedText else PixelColors.Edge,
                )
            }
        }
    }
}
