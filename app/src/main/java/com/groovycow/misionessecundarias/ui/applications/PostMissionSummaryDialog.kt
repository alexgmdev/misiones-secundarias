package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.PostMissionSummary

@Composable
internal fun PostMissionSummaryDialog(
    missionId: String,
    loadSummary: suspend (String) -> Result<PostMissionSummary?>,
    onDismiss: () -> Unit,
) {
    var attempt by remember(missionId) { mutableIntStateOf(0) }
    var result by remember(missionId) { mutableStateOf<Result<PostMissionSummary?>?>(null) }

    LaunchedEffect(missionId, attempt) {
        result = loadSummary(missionId)
    }

    val summary = result?.getOrNull()
    val requestFailed = result?.isFailure == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(summary?.let { "¡Misión ${it.missionTitle} completada!" } ?: "Resumen postmisión") },
        text = {
            when {
                result == null -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                requestFailed -> Text("No pudimos consultar el resumen. Inténtalo de nuevo.")
                summary == null -> Text("El resumen no está disponible para esta participación.")
                else -> {
                    Column {
                        Text("Duración oficial", style = MaterialTheme.typography.titleSmall)
                        Text(formatMissionDuration(summary.durationSeconds))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        dismissButton = {
            if (requestFailed) {
                TextButton(onClick = {
                    result = null
                    attempt++
                }) { Text("Reintentar") }
            }
        },
    )
}

private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L

internal fun formatMissionDuration(seconds: Long?): String {
    if (seconds == null || seconds < 0) return "Duración no disponible"

    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val remainder = seconds % SECONDS_PER_MINUTE
    val parts =
        listOfNotNull(
            hours.takeIf { it > 0 }?.let { if (it == 1L) "1 hora" else "$it horas" },
            minutes.takeIf { it > 0 }?.let { if (it == 1L) "1 minuto" else "$it minutos" },
            remainder.takeIf { it > 0 }?.let { if (it == 1L) "1 segundo" else "$it segundos" },
        )

    return when (parts.size) {
        0 -> "0 segundos"
        1 -> parts.single()
        else -> parts.dropLast(1).joinToString(", ") + " y " + parts.last()
    }
}
