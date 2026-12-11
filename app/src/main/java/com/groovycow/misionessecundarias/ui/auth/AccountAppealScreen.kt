package com.groovycow.misionessecundarias.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.groovycow.misionessecundarias.ui.components.PixelQuote
import com.groovycow.misionessecundarias.ui.components.PixelTextArea
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.components.formatAppealDate
import com.groovycow.misionessecundarias.ui.settings.SettingsViewModel
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

private const val MIN_APPEAL = 10
private const val MAX_APPEAL = 2000

/** Cuenta suspendida: enviar la apelación y consultar su estado (HU-102). */
@Composable
fun AccountAppealScreen(
    onSignedOut: () -> Unit,
    viewModel: AccountAppealViewModel = koinViewModel(),
    sessionActions: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val signOutState by sessionActions.uiState.collectAsState()
    var reason by rememberSaveable { mutableStateOf("") }

    // Recarga al entrar y al volver a la app, por si moderación ya respondió.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.load() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(sessionActions) {
        sessionActions.events.collect { onSignedOut() }
    }
    if (signOutState.showConfirm || signOutState.isSigningOut) {
        SignOutConfirmDialog(
            onConfirm = sessionActions::signOut,
            onDismiss = sessionActions::dismissConfirm,
            isLoading = signOutState.isSigningOut,
        )
    }

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("CUENTA SUSPENDIDA", style = PixelTitleStyle, color = PixelColors.Redstone)
            when (state.stage) {
                AppealStage.LOADING -> CircularProgressIndicator(color = PixelColors.Gold)
                AppealStage.FORM -> AppealForm(state, reason, { reason = it.take(MAX_APPEAL) }) { viewModel.submit(reason) }
                AppealStage.IN_REVIEW -> AppealInReview(state)
                AppealStage.REJECTED -> AppealRejected(state)
            }
            signOutState.error?.let { Text(it, style = PixelBodyStyle, color = PixelColors.Redstone) }
            PixelTextButton("CERRAR SESIÓN", sessionActions::requestSignOut, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AppealForm(
    state: AccountAppealUiState,
    reason: String,
    onReasonChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    PixelPanel {
        Text(
            "Tu cuenta fue suspendida por moderación. Puedes pedir que revisen el caso.",
            style = PixelBodyStyle,
            color = PixelColors.MutedText,
        )
    }
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelTextArea(
                label = "TU DESCARGO",
                value = reason,
                onValueChange = onReasonChange,
                hint = "${reason.length} / $MAX_APPEAL · mínimo $MIN_APPEAL",
                minHeight = 150.dp,
                enabled = !state.isSubmitting,
            )
            state.message?.let { Text(it, style = PixelBodyStyle, color = PixelColors.Redstone) }
            val ready = reason.trim().length >= MIN_APPEAL && !state.isSubmitting
            PixelTextButton(
                text = if (state.isSubmitting) "ENVIANDO..." else "ENVIAR APELACIÓN",
                onClick = { if (ready) onSubmit() },
                modifier = Modifier.fillMaxWidth(),
                color = if (ready) PixelColors.Grass else PixelColors.Slot,
                textColor = if (ready) PixelColors.OnGrass else PixelColors.MutedText,
            )
        }
    }
}

@Composable
private fun AppealInReview(state: AccountAppealUiState) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("APELACIÓN EN REVISIÓN", style = PixelTitleStyle, color = PixelColors.Gold)
            val sentAt = formatAppealDate(state.appeal?.createdAt)
            Text(
                (if (sentAt.isEmpty()) "" else "Enviada el $sentAt. ") + "Aquí verás la respuesta de moderación.",
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
            state.appeal?.let { PixelQuote("TU DESCARGO", it.reason) }
        }
    }
}

@Composable
private fun AppealRejected(state: AccountAppealUiState) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("APELACIÓN RECHAZADA", style = PixelTitleStyle, color = PixelColors.Redstone)
            Text(
                "La suspensión es definitiva. Ya no puedes enviar otra apelación.",
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
            state.appeal?.response?.let { PixelQuote("RESPUESTA DE MODERACIÓN", it) }
            val reviewedAt = formatAppealDate(state.appeal?.reviewedAt)
            if (reviewedAt.isNotEmpty()) Text(reviewedAt, style = PixelBodyStyle, color = PixelColors.Stone)
        }
    }
}
