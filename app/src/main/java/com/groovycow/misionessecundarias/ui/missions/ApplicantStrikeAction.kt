package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.groovycow.misionessecundarias.domain.model.MissionStrikeCandidate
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

    StrikeTimes(candidate)
    when {
        candidate.strikeId != null -> Text("Strike asignado")
        candidate.missionStartedAt == null || candidate.declaredArrivedAt == null -> Text("Tardanza no verificable")
        !candidate.eligible -> Text("La llegada no fue posterior al inicio")
        else ->
            OutlinedButton(
                onClick = {
                    onDismissError()
                    isOpen = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.assigningApplicationId == null,
            ) {
                Text("Asignar strike")
            }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Asignar strike por tardanza") },
        text = {
            Column {
                Text(participantName, style = MaterialTheme.typography.titleSmall)
                StrikeTimes(candidate)
                OutlinedTextField(
                    value = reason,
                    onValueChange = onReasonChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Motivo") },
                    enabled = !isAssigning,
                    isError = error != null,
                    maxLines = 5,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = reason.isNotBlank() && !isAssigning) {
                Text(if (isAssigning) "Guardando…" else "Confirmar strike")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isAssigning) { Text("Cancelar") }
        },
    )
}

@Composable
private fun StrikeTimes(candidate: MissionStrikeCandidate) {
    Text("Inicio real: ${formatStrikeTime(candidate.missionStartedAt)}")
    Text("Llegada declarada: ${formatStrikeTime(candidate.declaredArrivedAt)}")
}

private val strikeTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale("es", "CO"))
private val strikeTimeZone = ZoneId.of("America/Bogota")

private fun formatStrikeTime(value: String?): String =
    value?.let {
        runCatching { OffsetDateTime.parse(it).atZoneSameInstant(strikeTimeZone).format(strikeTimeFormatter) }.getOrNull()
    } ?: "No disponible"
