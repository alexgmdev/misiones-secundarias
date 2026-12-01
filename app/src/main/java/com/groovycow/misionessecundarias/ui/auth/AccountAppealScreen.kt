package com.groovycow.misionessecundarias.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountAppealScreen(viewModel: AccountAppealViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var reason by remember { mutableStateOf("") }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Cuenta suspendida", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Text(
                "El acceso a las funciones de la aplicación está suspendido. " +
                    "Puedes presentar una apelación para que el equipo revise la decisión.",
            )
            if (!state.submitted) {
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 2000) reason = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Motivo de la apelación") },
                    supportingText = { Text("${reason.length}/2000 · mínimo 10 caracteres") },
                    minLines = 4,
                    maxLines = 7,
                    enabled = !state.isSubmitting,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.submit(reason) },
                    enabled = reason.trim().length >= 10 && !state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Enviar apelación")
                    }
                }
            }
            state.message?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = if (state.submitted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }
    }
}
