package com.groovycow.misionessecundarias.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

/** Tono del diálogo de resultado de la alerta. */
enum class PanicTone { Success, Failure }

/** Título, icono y tono del diálogo de resultado. */
data class PanicResultPresentation(val title: String, val icon: String, val tone: PanicTone)

/** Presentación del resultado: éxito (`✓`) o fallo (`!`). */
fun panicResultPresentation(isError: Boolean): PanicResultPresentation =
    if (isError) {
        PanicResultPresentation("NO SE PUDO ENVIAR", "!", PanicTone.Failure)
    } else {
        PanicResultPresentation("ALERTA ENVIADA", "✓", PanicTone.Success)
    }

/** Título del diálogo de confirmación, en mayúsculas para la fuente pixel. */
fun panicConfirmTitle(): String = PANIC_CONFIRM_TITLE.uppercase()

private val DangerText = Color(0xFFFF9A8C)

/** Diálogo pixel de confirmación; mientras [isSending] el envío queda deshabilitado con un spinner. */
@Composable
fun PanicConfirmDialog(
    isSending: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PixelDialog(
        title = panicConfirmTitle(),
        titleColor = DangerText,
        message = PANIC_CONFIRM_MESSAGE,
        onDismiss = onDismiss,
    ) {
        PixelButton(
            onClick = if (isSending) ({}) else onConfirm,
            modifier = Modifier.fillMaxWidth().semantics { if (isSending) disabled() },
            color = if (isSending) PixelColors.Slot else PixelColors.Redstone,
        ) {
            if (isSending) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PixelColors.Text)
            } else {
                Text("ENVIAR ALERTA", style = PixelTitleStyle, color = PixelColors.OnRedstone)
            }
        }
        PixelTextButton(
            "CANCELAR",
            if (isSending) ({}) else onDismiss,
            Modifier.fillMaxWidth().semantics { if (isSending) disabled() },
            if (isSending) PixelColors.Slot else PixelColors.Stone,
            if (isSending) PixelColors.MutedText else PixelColors.Edge,
        )
    }
}

/** Diálogo pixel de resultado; ofrece "REINTENTAR" solo cuando [canRetry]. */
@Composable
fun PanicResultDialog(
    message: String,
    isError: Boolean,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val presentation = panicResultPresentation(isError)
    val success = presentation.tone == PanicTone.Success
    Dialog(onDismissRequest = onDismiss) {
        PixelPanel {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(64.dp).pixelBlock(if (success) PixelColors.Grass else PixelColors.Redstone),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        presentation.icon,
                        style = PixelTitleStyle.copy(fontSize = 24.sp),
                        color = if (success) PixelColors.OnGrass else PixelColors.OnRedstone,
                    )
                }
                Text(
                    presentation.title,
                    style = PixelTitleStyle,
                    color = if (success) PixelColors.Grass else DangerText,
                    textAlign = TextAlign.Center,
                )
                Text(message, style = PixelBodyStyle, color = PixelColors.Text, textAlign = TextAlign.Center)
                if (canRetry) {
                    PixelTextButton("REINTENTAR", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
                }
                PixelTextButton(if (canRetry) "CERRAR" else "ACEPTAR", onDismiss, Modifier.fillMaxWidth())
            }
        }
    }
}
