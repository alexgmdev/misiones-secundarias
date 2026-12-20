package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.MyApplication
import com.groovycow.misionessecundarias.ui.missions.rating.RatePublisherUiState
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton

/** Confirmación de retiro de una postulación o de salida de una misión. */
@Composable
internal fun WithdrawDialog(
    application: MyApplication,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PixelDialog(
        title = "CONFIRMAR RETIRO",
        titleColor = PixelColors.Gold,
        message =
            if (application.status == "Aceptado") {
                "¿Deseas salir de la misión ${application.mission.title}?"
            } else {
                "¿Deseas cancelar tu postulación a ${application.mission.title}?"
            },
        onDismiss = onDismiss,
    ) {
        PixelTextButton("CONFIRMAR", onConfirm, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
        PixelTextButton("VOLVER", onDismiss, Modifier.fillMaxWidth())
    }
}

/** Calificación del publicador con estrellas. */
@Composable
internal fun RatePublisherDialog(
    state: RatePublisherUiState,
    onSelectStars: (Int) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val feedback = state.message
    PixelDialog(
        title = if (state.isCompleted) "¡GRACIAS!" else "CALIFICAR PUBLICADOR",
        titleColor = PixelColors.Gold,
        message = if (state.isCompleted) "" else "¿Cómo fue el desempeño del publicador?",
        onDismiss = { if (!state.isSubmitting) onDismiss() },
        error = if (state.isError) feedback else null,
    ) {
        if (!state.isCompleted) {
            StarSelector(state.stars, !state.isSubmitting, onSelectStars)
        }
        if (!state.isError && feedback != null) {
            Text(feedback, style = PixelBodyStyle, color = PixelColors.Grass)
        }
        if (state.isCompleted) {
            PixelTextButton("CERRAR", onDismiss, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
        } else {
            PixelTextButton(
                text = if (state.isSubmitting) "ENVIANDO..." else "ENVIAR",
                onClick = { if (!state.isSubmitting) onSubmit() },
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Grass,
                textColor = PixelColors.OnGrass,
            )
            PixelTextButton("CANCELAR", onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StarSelector(
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (star in 1..5) {
            Text(
                text = "★",
                fontSize = 36.sp,
                color = if (star <= selected) PixelColors.Gold else PixelColors.Slot,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(enabled = enabled) { onSelect(star) },
            )
        }
    }
}

/** Aviso con el resultado de una operación. */
@Composable
internal fun OperationNoticeDialog(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    val color = if (isError) PixelColors.Redstone else PixelColors.Grass
    PixelDialog(
        title = if (isError) "AVISO" else "OPERACIÓN EXITOSA",
        titleColor = color,
        message = message,
        onDismiss = onDismiss,
    ) {
        PixelTextButton("ACEPTAR", onDismiss, Modifier.fillMaxWidth(), color, PixelColors.Edge)
    }
}

/** Validación de la participación con el código de cierre de la misión. */
@Composable
internal fun MissionCompletionVerificationDialog(viewModel: MissionCompletionVerificationViewModel) {
    val state by viewModel.uiState.collectAsState()
    if (state.missionId == null) return

    PixelDialog(
        title = "VALIDAR PARTICIPACIÓN",
        titleColor = PixelColors.Diamond,
        message = if (state.isVerified) "Tu participación quedó acreditada." else "",
        onDismiss = viewModel::dismiss,
        error =
            when (state.error) {
                VerificationError.REJECTED -> "No se pudo validar el código para esta misión."
                VerificationError.REQUEST_FAILED -> "No se pudo consultar el servidor. Inténtalo de nuevo."
                null -> null
            },
    ) {
        if (state.isVerified) {
            PixelTextButton("CERRAR", viewModel::dismiss, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
        } else {
            OutlinedTextField(
                value = state.code,
                onValueChange = viewModel::changeCode,
                label = { Text("Código de verificación", style = PixelBodyStyle) },
                singleLine = true,
                enabled = !state.isSubmitting,
                isError = state.error != null,
                modifier = Modifier.fillMaxWidth(),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PixelColors.Text,
                        unfocusedTextColor = PixelColors.Text,
                        focusedBorderColor = PixelColors.Diamond,
                        unfocusedBorderColor = PixelColors.Stone,
                        focusedLabelColor = PixelColors.Diamond,
                        unfocusedLabelColor = PixelColors.MutedText,
                        cursorColor = PixelColors.Diamond,
                    ),
            )
            PixelTextButton(
                text = if (state.isSubmitting) "VALIDANDO…" else "VALIDAR",
                onClick = { if (state.code.isNotBlank() && !state.isSubmitting) viewModel.submit() },
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Grass,
                textColor = PixelColors.OnGrass,
            )
            PixelTextButton("VOLVER", { if (!state.isSubmitting) viewModel.dismiss() }, Modifier.fillMaxWidth())
        }
    }
}
