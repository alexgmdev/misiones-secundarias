package com.groovycow.misionessecundarias.ui.applications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.OwnMissionStrike
import com.groovycow.misionessecundarias.ui.missions.formatMissionDateTime
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun MyStrikesDialog(
    onDismiss: () -> Unit,
    viewModel: MyStrikesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var selectedStrike by remember { mutableStateOf<OwnMissionStrike?>(null) }
    var justification by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var isReady by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        viewModel.load()
        isReady = true
    }

    val selected = selectedStrike
    val isSubmitting = state.submittingStrikeId != null
    if (selected != null) {
        StrikeAppealDialog(
            strike = selected,
            justification = justification,
            isSubmitting = isSubmitting,
            error = state.submissionError,
            onChange = {
                justification = it
                viewModel.clearSubmissionError()
            },
            onSubmit = {
                scope.launch {
                    if (viewModel.submit(selected.id, justification)) {
                        selectedStrike = null
                        justification = ""
                    }
                }
            },
            onBack = {
                if (!isSubmitting) selectedStrike = null
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mis Strikes") },
        text = {
            when {
                !isReady || state.isLoading -> CircularProgressIndicator()
                state.strikes.isEmpty() && !state.hasLoadError -> Text("No tienes strikes registrados.")
                else ->
                    MyStrikesList(
                        state = state,
                        onRetry = { attempt++ },
                        onSelect = {
                            selectedStrike = it
                            justification = ""
                            viewModel.clearSubmissionError()
                        },
                    )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun MyStrikesList(
    state: MyStrikesUiState,
    onRetry: () -> Unit,
    onSelect: (OwnMissionStrike) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.hasLoadError) {
            item {
                Text("No pudimos consultar tus strikes y descargos.")
                TextButton(onClick = onRetry) { Text("Reintentar consulta") }
            }
        }
        items(state.strikes, key = { it.id }) { strike ->
            Column {
                StrikeDetails(strike)
                val appeal = strike.appeal
                when {
                    appeal != null -> {
                        Text("Descargo enviado", style = MaterialTheme.typography.titleSmall)
                        Text(formatMissionDateTime(appeal.submittedAt))
                        Text(appeal.justification)
                    }

                    strike.id in state.confirmedStrikeIds -> Text("Descargo enviado")
                    else -> TextButton(onClick = { onSelect(strike) }) { Text("Justificar tardanza") }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun StrikeDetails(strike: OwnMissionStrike) {
    Text(strike.missionTitle ?: "Misión", style = MaterialTheme.typography.titleSmall)
    Text("Fecha del strike: ${formatMissionDateTime(strike.assignedAt)}")
    Text("Motivo del strike: ${strike.reason}")
}

@Composable
private fun StrikeAppealDialog(
    strike: OwnMissionStrike,
    justification: String,
    isSubmitting: Boolean,
    error: String?,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text("Justificar tardanza") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StrikeDetails(strike)
                OutlinedTextField(
                    value = justification,
                    onValueChange = onChange,
                    label = { Text("Motivo de la tardanza") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    isError = error != null,
                    minLines = 3,
                    maxLines = 6,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = !isSubmitting && justification.isNotBlank()) {
                Text(if (isSubmitting) "Enviando…" else "Enviar descargo")
            }
        },
        dismissButton = {
            TextButton(onClick = onBack, enabled = !isSubmitting) { Text("Volver") }
        },
    )
}
