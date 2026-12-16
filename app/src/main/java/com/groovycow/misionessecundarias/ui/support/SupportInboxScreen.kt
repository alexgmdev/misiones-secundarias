package com.groovycow.misionessecundarias.ui.support

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel

/** Nombre visible de la categoría; el valor guardado en la base de datos va sin tilde. */
private fun categoryLabel(category: String) = if (category == "Problema tecnico") "Problema técnico" else category

@Composable
fun SupportInboxScreen(
    onBack: () -> Unit,
    viewModel: SupportInboxViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val categories =
        listOf(
            "Consulta",
            "Problema tecnico",
            "Queja",
            "Reclamo",
            "Sugerencia",
        )
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onBack) {
                Text("Volver")
            }

            Text(
                text = "Buzón de Quejas y Reclamos",
                style = MaterialTheme.typography.headlineSmall,
            )

            if (state.radicado != null) {
                Text(
                    text = "¡Solicitud enviada correctamente!",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("Tu número de radicado es:")
                Text(
                    text = state.radicado.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text("Conserva este número para consultar tu solicitud.")

                Button(
                    onClick = viewModel::newTicket,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Enviar otra solicitud")
                }
            } else {
                Text("Selecciona el tipo de solicitud:")

                Column {
                    Button(
                        onClick = { categoryMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(categoryLabel(state.category))
                    }

                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                    ) {
                        categories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(categoryLabel(category)) },
                                onClick = {
                                    viewModel.updateCategory(category)
                                    categoryMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.subject,
                    onValueChange = viewModel::updateSubject,
                    label = { Text("Asunto") },
                    supportingText = { Text("${state.subject.length}/120 (mínimo 5)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = state.message,
                    onValueChange = viewModel::updateMessage,
                    label = { Text("Describe tu solicitud") },
                    supportingText = { Text("${state.message.length}/2000 (mínimo 10)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 8,
                )

                state.error?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = viewModel::submit,
                    enabled =
                        !state.isSubmitting &&
                            state.subject.trim().length in 5..120 &&
                            state.message.trim().length in 10..2000,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator()
                    } else {
                        Text("Enviar Queja/Reclamo")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
