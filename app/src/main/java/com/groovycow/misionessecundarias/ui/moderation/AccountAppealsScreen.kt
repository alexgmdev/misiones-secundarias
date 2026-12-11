package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.AccountAppeal
import com.groovycow.misionessecundarias.domain.model.AppealStatus
import com.groovycow.misionessecundarias.ui.components.PixelQuote
import com.groovycow.misionessecundarias.ui.components.PixelTextArea
import com.groovycow.misionessecundarias.ui.components.formatAppealDate
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/** Bandeja "Apelaciones de cuenta" de moderación (HU-107, 112 y 113). */
@Composable
fun AccountAppealsScreen(
    onBack: () -> Unit,
    viewModel: AccountAppealsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) { viewModel.load() }

    state.decision?.let { DecisionDialog(state, it, viewModel) }

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelTextButton("<", onBack)
                Text("APELACIONES DE CUENTA", style = PixelTitleStyle, color = PixelColors.Text)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabButton("PENDIENTES\n${state.pendingCount}", state.tab == AppealTab.PENDING, Modifier.weight(1f)) {
                    viewModel.selectTab(AppealTab.PENDING)
                }
                TabButton("RESUELTAS\n${state.resolvedCount}", state.tab == AppealTab.RESOLVED, Modifier.weight(1f)) {
                    viewModel.selectTab(AppealTab.RESOLVED)
                }
            }
            val loadError = state.loadError
            when {
                state.isLoading ->
                    CircularProgressIndicator(Modifier.size(32.dp).align(Alignment.CenterHorizontally), color = PixelColors.Gold)
                loadError != null -> {
                    PixelPanel { Text(loadError, style = PixelBodyStyle, color = PixelColors.Redstone) }
                    PixelTextButton("REINTENTAR", viewModel::load, Modifier.fillMaxWidth())
                }
                state.visible.isEmpty() -> EmptyInbox(state.tab)
                else ->
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(state.visible, key = { it.id }) { appeal ->
                            AppealCard(appeal, { viewModel.askApprove(appeal) }, { viewModel.askReject(appeal) })
                        }
                    }
            }
        }
    }
}

@Composable
private fun TabButton(
    text: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    PixelTextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        color = if (selected) PixelColors.Gold else PixelColors.Panel,
        textColor = if (selected) PixelColors.OnGold else PixelColors.Text,
    )
}

@Composable
private fun EmptyInbox(tab: AppealTab) {
    PixelPanel {
        Text(
            if (tab == AppealTab.PENDING) "NO HAY APELACIONES PENDIENTES" else "TODAVÍA NO HAY APELACIONES RESUELTAS",
            style = PixelTitleStyle,
            color = PixelColors.Text,
        )
        if (tab == AppealTab.PENDING) {
            Text(
                "Cuando una cuenta suspendida envíe su descargo aparecerá aquí.",
                modifier = Modifier.padding(top = 10.dp),
                style = PixelBodyStyle,
                color = PixelColors.MutedText,
            )
        }
    }
}

@Composable
private fun AppealCard(
    appeal: AccountAppeal,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(appeal.nickname, style = PixelTitleStyle, color = PixelColors.Text)
            Text(formatAppealDate(appeal.createdAt), style = PixelBodyStyle, color = PixelColors.MutedText)
            appeal.cause?.let { Text("Suspendida por: $it", style = PixelBodyStyle, color = PixelColors.Redstone) }
            PixelQuote("DESCARGO", appeal.reason)
            if (appeal.isPending) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelTextButton("APROBAR", onApprove, Modifier.weight(1f), PixelColors.Grass, PixelColors.OnGrass)
                    PixelTextButton("RECHAZAR", onReject, Modifier.weight(1f), PixelColors.Redstone, PixelColors.OnRedstone)
                }
            } else {
                val rejected = appeal.status == AppealStatus.REJECTED
                Text(
                    appeal.status.uppercase(),
                    style = PixelTitleStyle,
                    color = if (rejected) PixelColors.Redstone else PixelColors.Grass,
                )
                appeal.response?.let { PixelQuote("RESPUESTA", it) }
            }
        }
    }
}

@Composable
private fun DecisionDialog(
    state: AccountAppealsUiState,
    decision: AppealDecision,
    viewModel: AccountAppealsViewModel,
) {
    val nickname = decision.appeal.nickname
    PixelDialog(
        title = if (decision.approve) "¿APROBAR?" else "¿RECHAZAR?",
        titleColor = if (decision.approve) PixelColors.Grass else PixelColors.Redstone,
        message =
            if (decision.approve) {
                "La cuenta de $nickname volverá a estar activa y recibirá un aviso dentro de la app."
            } else {
                "La suspensión queda definitiva. $nickname no podrá volver a apelar."
            },
        onDismiss = viewModel::dismiss,
        error = state.actionError,
    ) {
        if (!decision.approve) {
            PixelTextArea(
                label = "RESPUESTA AL USUARIO",
                value = state.response,
                onValueChange = viewModel::onResponseChange,
                hint = "10 a 500 caracteres",
                minHeight = 96.dp,
                enabled = !state.isResolving,
            )
        }
        val enabledColor = if (decision.approve) PixelColors.Grass else PixelColors.Redstone
        val enabledText = if (decision.approve) PixelColors.OnGrass else PixelColors.OnRedstone
        PixelTextButton(
            text =
                when {
                    state.isResolving -> "GUARDANDO..."
                    decision.approve -> "SÍ, REACTIVAR"
                    else -> "RECHAZAR APELACIÓN"
                },
            onClick = viewModel::confirm,
            modifier = Modifier.fillMaxWidth(),
            color = if (state.canConfirm) enabledColor else PixelColors.Slot,
            textColor = if (state.canConfirm) enabledText else PixelColors.MutedText,
        )
        PixelTextButton("CANCELAR", viewModel::dismiss, Modifier.fillMaxWidth())
    }
}
