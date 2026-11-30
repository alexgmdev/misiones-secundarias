package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.missions.live.LogbookUiState
import com.groovycow.misionessecundarias.ui.missions.live.MissionLogbookViewModel
import com.groovycow.misionessecundarias.ui.missions.toMessage
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun ParticipantReflectionSection(
    missionId: String,
    refreshAfterVerification: Boolean,
    onVerify: () -> Unit,
    onOpenSummary: () -> Unit,
    viewModel: MissionLogbookViewModel = koinViewModel(key = "participant-logbook:$missionId"),
) {
    val state by viewModel.uiState.collectAsState()
    var retry by remember(missionId) { mutableIntStateOf(0) }
    var formOpen by remember(missionId) { mutableStateOf(false) }
    val saved = state.savedLogbook

    LaunchedEffect(missionId, refreshAfterVerification, retry) {
        viewModel.loadParticipantReflection(missionId)
    }

    when {
        state.isLoadingParticipantReflection -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
        state.hasParticipantLoadError -> {
            Text("No pudimos consultar tu reflexión.")
            TextButton(onClick = { retry++ }) { Text("Reintentar consulta") }
            if (!state.isParticipationVerified) VerifyParticipationButton(onVerify)
        }

        !state.isParticipationVerified -> VerifyParticipationButton(onVerify)
        saved != null -> {
            Text("Tu reflexión", style = MaterialTheme.typography.titleSmall)
            Text(saved.entry)
        }

        else ->
            OutlinedButton(onClick = { formOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Añadir palabras")
            }
    }

    if (state.isParticipationVerified) {
        OutlinedButton(onClick = onOpenSummary, modifier = Modifier.fillMaxWidth()) {
            Text("Ver resumen")
        }
    }

    LaunchedEffect(saved?.id) {
        if (saved != null) formOpen = false
    }

    if (formOpen && state.isParticipationVerified && saved == null) {
        ParticipantReflectionDialog(
            state = state,
            onChange = viewModel::onEntryChanged,
            onSave = { viewModel.saveParticipantLogbook(missionId) },
            onDismiss = {
                if (!state.isSaving) {
                    viewModel.onEntryChanged("")
                    formOpen = false
                }
            },
        )
    }
}

@Composable
private fun VerifyParticipationButton(onVerify: () -> Unit) {
    OutlinedButton(onClick = onVerify, modifier = Modifier.fillMaxWidth()) {
        Text("Validar participación")
    }
}

@Composable
private fun ParticipantReflectionDialog(
    state: LogbookUiState,
    onChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir palabras") },
        text = {
            Column {
                OutlinedTextField(
                    value = state.entry,
                    onValueChange = onChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Reflexión opcional") },
                    enabled = !state.isSaving,
                    isError = state.error != null,
                    minLines = 3,
                    maxLines = 6,
                )
                state.error?.let { Text(it.toMessage(), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !state.isSaving && state.entry.isNotBlank()) {
                Text(if (state.isSaving) "Guardando…" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) { Text("Ahora no") }
        },
    )
}
