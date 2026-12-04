package com.groovycow.misionessecundarias.ui.missions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.DateWindow
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.model.MissionSort
import com.groovycow.misionessecundarias.domain.model.ModalityFilter
import com.groovycow.misionessecundarias.domain.model.RewardFilter
import com.groovycow.misionessecundarias.domain.model.TeamSizeFilter
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle

private val DISTANCES_KM = listOf<Int?>(null, 2, 5, 10)
private val OWN_STATUSES = listOf(null, "Borrador", "Publicada", "Asignada", "En progreso", "Completada", "Cancelada")

/** Panel a pantalla completa para filtrar y ordenar; los cambios se aplican al instante. */
@Composable
internal fun MissionFilterPanel(
    uiState: MissionUiState,
    onChange: (MissionFilters) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(PixelColors.Night)
                // Evita que los toques lleguen a la lista y al mapa que quedan detrás.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("FILTROS", style = PixelTitleStyle, color = PixelColors.Gold, modifier = Modifier.weight(1f))
            PixelButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar filtros", tint = PixelColors.Edge)
            }
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FilterGroups(uiState, onChange)
            Spacer(Modifier.height(4.dp))
        }
        val total = uiState.results.size
        Row(
            modifier = Modifier.fillMaxWidth().background(PixelColors.Panel).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PixelTextButton(text = "LIMPIAR", onClick = { onChange(uiState.filters.cleared()) }, modifier = Modifier.weight(2f))
            PixelTextButton(
                text = if (total == 1) "VER 1 MISIÓN" else "VER $total MISIONES",
                onClick = onClose,
                modifier = Modifier.weight(3f),
                color = PixelColors.Grass,
                textColor = PixelColors.OnGrass,
            )
        }
    }
}

@Composable
private fun FilterGroups(
    uiState: MissionUiState,
    onChange: (MissionFilters) -> Unit,
) {
    val filters = uiState.filters
    val mine = uiState.showOnlyMine
    val sorts = MissionSort.entries.filter { !mine || it != MissionSort.CERCANAS }
    SingleChoice("ORDENAR POR", sorts, filters.effectiveFor(mine).sort, { it.label }) { onChange(filters.copy(sort = it)) }
    if (mine) {
        SingleChoice("ESTADO DE MI MISIÓN", OWN_STATUSES, filters.status, { it ?: "Todos" }) {
            onChange(filters.copy(status = it))
        }
    }
    SingleChoice("MODALIDAD", ModalityFilter.entries, filters.modality, { it.label }) { onChange(filters.copy(modality = it)) }
    if (!mine) {
        SingleChoice("DISTANCIA MÁXIMA", DISTANCES_KM, filters.maxDistanceKm, { km -> km?.let { "$it km" } ?: "Sin límite" }) {
            onChange(filters.copy(maxDistanceKm = it))
        }
        FilterNote(
            if (filters.needsLocation && uiState.userLocation == null) {
                "Sin tu ubicación no se aplica la distancia. Revisa el permiso y el GPS."
            } else {
                "La distancia es aproximada y solo incluye misiones de campo."
            },
        )
    }
    SingleChoice("CUÁNDO", DateWindow.entries, filters.date, { it.label }) { onChange(filters.copy(date = it)) }
    CategoryChoice(uiState, onChange)
    SingleChoice("RECOMPENSA", RewardFilter.entries, filters.reward, { it.label }) { onChange(filters.copy(reward = it)) }
    SingleChoice("PERSONAS QUE BUSCA", TeamSizeFilter.entries, filters.teamSize, { it.label }) {
        onChange(filters.copy(teamSize = it))
    }
}

@Composable
private fun CategoryChoice(
    uiState: MissionUiState,
    onChange: (MissionFilters) -> Unit,
) {
    val filters = uiState.filters
    val options = (uiState.categories + filters.categories).distinct()
    FilterGroup("CATEGORÍA (ELIGE VARIAS)") {
        if (options.isEmpty()) FilterNote("Las misiones cargadas no tienen categorías.")
        options.forEach { category ->
            val selected = category in filters.categories
            FilterChip(category, selected) {
                val categories = if (selected) filters.categories - category else filters.categories + category
                onChange(filters.copy(categories = categories))
            }
        }
    }
}

@Composable
private fun <T> SingleChoice(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    FilterGroup(title) {
        options.forEach { option -> FilterChip(label(option), option == selected) { onSelect(option) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(
    title: String,
    chips: @Composable () -> Unit,
) {
    Column {
        Text(title, style = PixelTitleStyle, color = PixelColors.MutedText)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { chips() }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .filterChipBlock(selected)
                .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = PixelBodyStyle, color = if (selected) PixelColors.OnGrass else PixelColors.Text)
    }
}

@Composable
private fun FilterNote(text: String) {
    Text(text, style = PixelBodyStyle, color = PixelColors.MutedText)
}
