package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ApplicantStrikeAction(
    candidate: MissionStrikeCandidate,
    participantName: String,
    state: MissionStrikeUiState,
    onAssign: suspend (String) -> Boolean,
    onDismissError: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isOpen by remember(candidate.applicationId) { mutableStateOf(false) }
    var reason by remember(candidate.applicationId) { mutableStateOf("") }
    val isAssigning = state.assigningApplicationId == candidate.applicationId

    Spacer(Modifier.height(8.dp))
    StrikeTimes(candidate)
    Spacer(Modifier.height(6.dp))
    when {
        candidate.strikeId != null -> StrikeNote("Strike asignado")
        candidate.missionStartedAt == null || candidate.declaredArrivedAt == null -> StrikeNote("Tardanza no verificable")
        !candidate.eligible -> StrikeNote("La llegada no fue posterior al inicio")
        state.assigningApplicationId == null ->
            PixelTextButton(
                text = "ASIGNAR STRIKE",
                onClick = {
                    onDismissError()
                    isOpen = true
                },
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Redstone,
                textColor = PixelColors.OnRedstone,
            )
        else -> StrikeNote("Guardando otro strike…")
    }

    if (isOpen && candidate.eligible) {
        val dismiss = {
            if (!isAssigning) {
                isOpen = false
                reason = ""
                onDismissError()
            }
        }
        StrikeAssignmentDialog(
            candidate = candidate,
            participantName = participantName,
            reason = reason,
            isAssigning = isAssigning,
            error = state.assignmentError,
            onReasonChange = {
                reason = it
                onDismissError()
            },
            onConfirm = {
                scope.launch {
                    if (onAssign(reason)) {
                        isOpen = false
                        reason = ""
                    }
                }
            },
            onDismiss = dismiss,
        )
    }
}

@Composable
private fun StrikeAssignmentDialog(
    candidate: MissionStrikeCandidate,
    participantName: String,
    reason: String,
    isAssigning: Boolean,
    error: String?,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PixelDialog(
        title = "STRIKE POR TARDANZA",
        titleColor = PixelColors.Redstone,
        message = participantName,
        error = error,
        onDismiss = onDismiss,
    ) {
        StrikeTimes(candidate)
        Text("Motivo", style = PixelBodyStyle, color = PixelColors.MutedText)
        BasicTextField(
            value = reason,
            onValueChange = onReasonChange,
            enabled = !isAssigning,
            maxLines = 5,
            textStyle = PixelBodyStyle.copy(color = PixelColors.Text),
            cursorBrush = SolidColor(PixelColors.Text),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .background(PixelColors.Edge)
                    .border(2.dp, PixelColors.Slot)
                    .padding(10.dp)
                    .semantics { contentDescription = "Motivo" },
        )
        if (reason.isNotBlank() || isAssigning) {
            PixelTextButton(
                text = if (isAssigning) "GUARDANDO…" else "CONFIRMAR STRIKE",
                onClick = { if (!isAssigning) onConfirm() },
                modifier = Modifier.fillMaxWidth(),
                color = PixelColors.Redstone,
                textColor = PixelColors.OnRedstone,
            )
        } else {
            StrikeNote("Escribe el motivo para confirmar.")
        }
        PixelTextButton(text = "CANCELAR", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun StrikeNote(text: String) {
    Text(text, style = PixelBodyStyle, color = PixelColors.MutedText)
}

@Composable
private fun StrikeTimes(candidate: MissionStrikeCandidate) {
    StrikeNote("Inicio real: ${formatStrikeTime(candidate.missionStartedAt)}")
    StrikeNote("Llegada declarada: ${formatStrikeTime(candidate.declaredArrivedAt)}")
}

private val strikeTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale("es", "CO"))
private val strikeTimeZone = ZoneId.of("America/Bogota")

private fun formatStrikeTime(value: String?): String =
    value?.let {
        runCatching { OffsetDateTime.parse(it).atZoneSameInstant(strikeTimeZone).format(strikeTimeFormatter) }.getOrNull()
    } ?: "No disponible"
