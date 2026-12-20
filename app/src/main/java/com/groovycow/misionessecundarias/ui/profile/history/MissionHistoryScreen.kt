package com.groovycow.misionessecundarias.ui.profile.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.profile.ProfileMessages
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla "Histórico de Misiones" (HU-011): tarjetas expandibles con filtro por rol.
 *
 * @param onBack Acción al volver a Mi perfil.
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun MissionHistoryScreen(
    onBack: () -> Unit,
    viewModel: MissionHistoryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    MissionHistoryContent(state, onBack, viewModel::retry, viewModel::toggle)
}

@Composable
private fun MissionHistoryContent(
    state: MissionHistoryUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggle: (String) -> Unit,
) {
    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            HistoryHeader(onBack)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    state.isLoading -> LoadingPanel()
                    state.error != null -> ErrorPanel(ProfileMessages.error(state.error), onRetry)
                    state.entries.isEmpty() ->
                        PixelPanel {
                            Text(
                                HistoryFilter.ALL.emptyText,
                                style = PixelBodyStyle,
                                color = PixelColors.Text,
                            )
                        }
                    else -> HistoryList(state, onToggle)
                }
            }
            PixelGround()
        }
    }
}

@Composable
private fun HistoryHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("HISTÓRICO", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HistoryList(
    state: MissionHistoryUiState,
    onToggle: (String) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    HistoryTabs(state, filter) { filter = it }
    val visible = state.entries.filteredBy(filter)
    if (visible.isEmpty()) {
        PixelPanel { Text(filter.emptyText, style = PixelBodyStyle, color = PixelColors.Text) }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(visible, key = { it.missionId }) { entry ->
            HistoryCard(
                entry = entry,
                expanded = state.expandedId == entry.missionId,
                logbook = state.logbooks[entry.missionId],
                onToggle = { onToggle(entry.missionId) },
            )
        }
    }
}

@Composable
private fun HistoryTabs(
    state: MissionHistoryUiState,
    selected: HistoryFilter,
    onSelect: (HistoryFilter) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryFilter.entries.forEach { tab ->
            val on = tab == selected
            val color =
                when {
                    !on -> PixelColors.Panel
                    tab == HistoryFilter.ALL -> PixelColors.Stone
                    tab == HistoryFilter.PUBLISHED -> PixelColors.Gold
                    else -> PixelColors.Diamond
                }
            val textColor = if (on) PixelColors.Edge else PixelColors.Text
            PixelButton(onClick = { onSelect(tab) }, modifier = Modifier.weight(1f), color = color) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tab.label, style = PixelBodyStyle, color = textColor)
                    Text(state.entries.countFor(tab).toString(), style = PixelTitleStyle, color = textColor)
                }
            }
        }
    }
}

@Composable
private fun LoadingPanel() {
    PixelPanel {
        Text("Estoy buscando tu historial...", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp), color = PixelColors.Grass, trackColor = PixelColors.Slot)
    }
}

@Composable
private fun ErrorPanel(
    message: String,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Text(message, style = PixelBodyStyle, color = PixelColors.Redstone)
        Spacer(Modifier.height(12.dp))
        PixelTextButton("Reintentar", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
    }
}
