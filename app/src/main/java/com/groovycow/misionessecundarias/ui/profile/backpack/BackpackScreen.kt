package com.groovycow.misionessecundarias.ui.profile.backpack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.CollectibleFrame
import com.groovycow.misionessecundarias.domain.model.PlayerProgress
import com.groovycow.misionessecundarias.ui.components.FramedAvatar
import com.groovycow.misionessecundarias.ui.components.framedContentSize
import com.groovycow.misionessecundarias.ui.profile.components.PixelAvatarBlock
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelDialog
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

private val PreviewSize = 72.dp

/**
 * Mochila: muestra los cinco marcos coleccionables, los bloqueados con su nivel requerido,
 * y permite equipar o desequipar. Recarga el progreso al entrar.
 *
 * @param onBack Acción al volver (a Mi perfil o al menú según el origen).
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun BackpackScreen(
    onBack: () -> Unit,
    viewModel: BackpackViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            BackpackHeader(onBack)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                when {
                    state.loadError != null ->
                        BackpackErrorPanel(message = state.loadError.orEmpty(), onRetry = viewModel::retry)
                    state.isLoading && state.progress == PlayerProgress.EMPTY -> BackpackLoadingPanel()
                    else -> BackpackList(state = state, onEquip = viewModel::equip, onUnequip = viewModel::unequip)
                }
            }
            PixelGround()
        }
    }
    state.actionError?.let { error ->
        PixelDialog(
            title = "NO SE PUDO",
            titleColor = PixelColors.Redstone,
            message = error,
            onDismiss = viewModel::dismissError,
        ) {
            PixelTextButton("ENTENDIDO", viewModel::dismissError, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
        }
    }
    state.message?.let { message ->
        PixelDialog(title = "LISTO", titleColor = PixelColors.Grass, message = message, onDismiss = viewModel::dismissMessage) {
            PixelTextButton("OK", viewModel::dismissMessage, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
        }
    }
}

@Composable
private fun BackpackHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("MOCHILA", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun BackpackList(
    state: BackpackUiState,
    onEquip: (CollectibleFrame) -> Unit,
    onUnequip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Nivel ${state.progress.level.level}: desbloquea marcos para tu avatar.",
            style = PixelBodyStyle,
            color = PixelColors.MutedText,
        )
        state.frames.forEach { slot ->
            FrameCard(slot = slot, state = state, onEquip = { onEquip(slot.frame) }, onUnequip = onUnequip)
        }
    }
}

@Composable
private fun FrameCard(
    slot: FrameSlot,
    state: BackpackUiState,
    onEquip: () -> Unit,
    onUnequip: () -> Unit,
) {
    PixelPanel(color = if (slot.unlocked) PixelColors.Panel else PixelColors.Slot) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            FramedAvatar(frame = slot.frame, size = PreviewSize) {
                PixelAvatarBlock(
                    photoUrl = state.photoUrl,
                    avatar = state.avatarId,
                    size = framedContentSize(slot.frame, PreviewSize),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(slot.frame.displayName.uppercase(), style = PixelTitleStyle, color = PixelColors.Gold)
                when {
                    !slot.unlocked -> {
                        Text(slot.lockedLabel, style = PixelBodyStyle, color = PixelColors.MutedText)
                        LockedButton()
                    }
                    slot.equipped ->
                        PixelTextButton(
                            "DESEQUIPAR",
                            onUnequip,
                            Modifier.fillMaxWidth(),
                            PixelColors.Redstone,
                            PixelColors.OnRedstone,
                        )
                    else -> PixelTextButton("EQUIPAR", onEquip, Modifier.fillMaxWidth(), PixelColors.Grass, PixelColors.OnGrass)
                }
            }
        }
    }
}

@Composable
private fun LockedButton() {
    PixelButton(onClick = {}, modifier = Modifier.fillMaxWidth().semantics { disabled() }, color = PixelColors.Slot) {
        Text("BLOQUEADO", style = PixelTitleStyle, color = PixelColors.MutedText)
    }
}

@Composable
private fun BackpackLoadingPanel() {
    PixelPanel {
        Text("Abriendo tu mochila...", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp), color = PixelColors.Grass, trackColor = PixelColors.Slot)
    }
}

@Composable
private fun BackpackErrorPanel(
    message: String,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Text(message, style = PixelBodyStyle, color = PixelColors.Redstone)
        Spacer(Modifier.height(12.dp))
        PixelTextButton("REINTENTAR", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
    }
}
