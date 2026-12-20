package com.groovycow.misionessecundarias.ui.missions

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.MissionFilters
import com.groovycow.misionessecundarias.domain.usecase.MissionResult
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.ui.theme.MinimumTouchTarget
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MissionListScreen(
    onMissionClick: (Mission) -> Unit,
    onMyApplicationsClick: () -> Unit = {},
    onBack: () -> Unit = {},
    onPublishClick: () -> Unit = {},
    startWithMyMissions: Boolean = false,
    viewModel: MissionViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !filtersOpen, onBack = onBack)

    LaunchedEffect(startWithMyMissions) {
        if (startWithMyMissions) viewModel.loadMyMissions() else viewModel.loadMissions()
    }
    UserLocationEffect(needed = uiState.filters.needsLocation, onLocation = viewModel::onUserLocation)

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MissionHeader(onBack = onBack, onMyApplicationsClick = onMyApplicationsClick)
                MissionTabs(
                    showOnlyMine = uiState.showOnlyMine,
                    onAvailable = viewModel::loadMissions,
                    onMine = viewModel::loadMyMissions,
                )
                val effective = uiState.filters.effectiveFor(uiState.showOnlyMine)
                MissionSearchRow(
                    query = uiState.filters.query,
                    onQueryChange = { viewModel.onFiltersChange(uiState.filters.copy(query = it)) },
                    activeCount = effective.activeFilters().size,
                    onOpenFilters = { filtersOpen = true },
                )
                ActiveFilterChips(filters = effective, onChange = viewModel::onFiltersChange)
                val cachedAt = uiState.cachedAtMillis
                if (cachedAt == null) {
                    MissionMapScreen(
                        missions = uiState.results.map { it.mission },
                        onMissionClick = onMissionClick,
                        modifier = Modifier.fillMaxWidth().height(180.dp).border(4.dp, PixelColors.Edge).padding(4.dp),
                    )
                } else {
                    CachedMissionNotice(cachedAt, viewModel::reload)
                }
                ListHeading(uiState = uiState, onSortClick = { filtersOpen = true })
                MissionListContent(
                    uiState = uiState,
                    onMissionClick = onMissionClick.takeIf { cachedAt == null },
                    onRetry = viewModel::reload,
                    onClearFilters = { viewModel.onFiltersChange(MissionFilters()) },
                    onPublishClick = onPublishClick,
                )
            }
            PixelGround(modifier = Modifier.align(Alignment.BottomCenter))
            if (filtersOpen) {
                MissionFilterPanel(
                    uiState = uiState,
                    onChange = viewModel::onFiltersChange,
                    onClose = { filtersOpen = false },
                )
            }
        }
    }
}

/** Pide el permiso y entrega la ubicación cuando algún filtro la necesita. */
@SuppressLint("MissingPermission")
@Composable
private fun UserLocationEffect(
    needed: Boolean,
    onLocation: (GeoPoint) -> Unit,
) {
    val context = LocalContext.current
    val client = remember { LocationServices.getFusedLocationProviderClient(context) }

    fun deliver() {
        client.lastLocation.addOnSuccessListener { location ->
            if (location != null) onLocation(GeoPoint(location.latitude, location.longitude))
        }
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) deliver()
        }
    LaunchedEffect(needed) {
        if (!needed) return@LaunchedEffect
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            deliver()
        } else {
            launcher.launch(permission)
        }
    }
}

@Composable
private fun MissionHeader(
    onBack: () -> Unit,
    onMyApplicationsClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "MISIONES",
            style = PixelTitleStyle,
            color = PixelColors.Text,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        PixelTextButton(
            text = "ESTADO",
            onClick = onMyApplicationsClick,
            color = PixelColors.Diamond,
            textColor = PixelColors.OnDiamond,
        )
    }
}

@Composable
internal fun MissionTabs(
    showOnlyMine: Boolean,
    onAvailable: () -> Unit,
    onMine: () -> Unit,
) {
    Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelTextButton(
            text = "DISPONIBLES",
            onClick = onAvailable,
            modifier = Modifier.weight(1f).semantics { selected = !showOnlyMine },
            role = Role.Tab,
            color = if (showOnlyMine) PixelColors.Panel else PixelColors.Grass,
            textColor = if (showOnlyMine) PixelColors.Text else PixelColors.OnGrass,
        )
        PixelTextButton(
            text = "MIS MISIONES",
            onClick = onMine,
            modifier = Modifier.weight(1f).semantics { selected = showOnlyMine },
            role = Role.Tab,
            color = if (showOnlyMine) PixelColors.Diamond else PixelColors.Panel,
            textColor = if (showOnlyMine) PixelColors.OnDiamond else PixelColors.Text,
        )
    }
}

@Composable
private fun MissionSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    activeCount: Int,
    onOpenFilters: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .background(PixelColors.Edge)
                    .border(2.dp, PixelColors.Slot)
                    .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = PixelColors.MutedText)
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Buscar misión...", style = PixelBodyStyle, color = PixelColors.MutedText)
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = PixelBodyStyle.copy(color = PixelColors.Text),
                    cursorBrush = SolidColor(PixelColors.Text),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Buscar misión" },
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        PixelButton(onClick = onOpenFilters) {
            Icon(Icons.Default.Menu, contentDescription = "Filtrar y ordenar", tint = PixelColors.Edge)
            if (activeCount > 0) {
                Spacer(Modifier.width(6.dp))
                Text(activeCount.toString(), style = PixelTitleStyle, color = PixelColors.Edge)
            }
        }
    }
}

@Composable
private fun ActiveFilterChips(
    filters: MissionFilters,
    onChange: (MissionFilters) -> Unit,
) {
    val active = filters.activeFilters()
    if (active.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        active.forEach { filter ->
            PixelButton(onClick = { onChange(filter.without) }, color = PixelColors.Grass) {
                Text(filter.label, style = PixelBodyStyle, color = PixelColors.OnGrass)
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Quitar filtro",
                    tint = PixelColors.OnGrass,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ListHeading(
    uiState: MissionUiState,
    onSortClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = (if (uiState.showOnlyMine) "MIS MISIONES" else "DISPONIBLES") + " (${uiState.results.size})",
            style = PixelTitleStyle,
            color = PixelColors.Gold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = uiState.filters.effectiveFor(uiState.showOnlyMine).sort.label,
            style = PixelBodyStyle,
            color = PixelColors.MutedText,
            modifier =
                Modifier
                    .clickable(onClickLabel = "Cambiar el orden", role = Role.Button, onClick = onSortClick)
                    .sizeIn(minWidth = MinimumTouchTarget, minHeight = MinimumTouchTarget)
                    .wrapContentHeight(),
        )
    }
}

private val catalogDateFormat =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Bogota"))

@Composable
private fun CachedMissionNotice(
    updatedAtMillis: Long,
    onRetry: () -> Unit,
) {
    val date = catalogDateFormat.format(Instant.ofEpochMilli(updatedAtMillis))
    PixelPanel {
        Text("Copia guardada · $date (Cali)", style = PixelTitleStyle, color = PixelColors.Text)
        Spacer(Modifier.height(8.dp))
        Text("Actualiza con conexión para abrir una misión.", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(8.dp))
        PixelTextButton("ACTUALIZAR", onRetry)
    }
}

@Composable
private fun MissionListContent(
    uiState: MissionUiState,
    onMissionClick: ((Mission) -> Unit)?,
    onRetry: () -> Unit,
    onClearFilters: () -> Unit,
    onPublishClick: () -> Unit,
) {
    when {
        uiState.isLoading ->
            PixelPanel {
                Text("Buscando misiones...", style = PixelBodyStyle, color = PixelColors.Text)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(12.dp),
                    color = PixelColors.Grass,
                    trackColor = PixelColors.Slot,
                )
            }
        uiState.error != null ->
            MissionListMessage(uiState.error, "REINTENTAR", PixelColors.Redstone, PixelColors.OnRedstone, onRetry)
        uiState.showOnlyMine && uiState.missions.isEmpty() ->
            MissionListMessage(
                "Todavía no has creado misiones. ¡Publica la primera!",
                "PUBLICAR MISIÓN",
                PixelColors.Gold,
                PixelColors.OnGold,
                onPublishClick,
            )
        uiState.missions.isEmpty() ->
            MissionListMessage(
                "Aún no hay misiones disponibles.",
                "ACTUALIZAR",
                PixelColors.Stone,
                PixelColors.Edge,
                onRetry,
            )
        uiState.results.isEmpty() ->
            MissionListMessage(
                "No encontramos misiones con esos criterios.",
                "LIMPIAR FILTROS",
                PixelColors.Stone,
                PixelColors.Edge,
                onClearFilters,
            )
        else -> MissionResults(uiState, onMissionClick)
    }
}

@Composable
private fun MissionResults(
    uiState: MissionUiState,
    onMissionClick: ((Mission) -> Unit)?,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(uiState.results, key = { it.mission.id }) { result: MissionResult ->
            MissionCard(
                mission = result.mission,
                onClick = onMissionClick?.let { select -> { select(result.mission) } },
                distance = result.distanceKm,
                showStatus = uiState.showOnlyMine,
            )
        }
    }
}

@Composable
private fun MissionListMessage(
    message: String,
    action: String,
    actionColor: Color,
    actionTextColor: Color,
    onAction: () -> Unit,
) {
    PixelPanel {
        Text(message, style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(12.dp))
        PixelTextButton(
            text = action,
            onClick = onAction,
            modifier = Modifier.fillMaxWidth(),
            color = actionColor,
            textColor = actionTextColor,
        )
    }
}

@Composable
fun MissionCard(
    mission: Mission,
    onClick: (() -> Unit)?,
    distance: Double? = null,
    showStatus: Boolean = false,
) {
    val isRemote = mission.modality.equals("remota", ignoreCase = true)
    val cardModifier = onClick?.let { Modifier.clickable(onClickLabel = "Ver detalle", role = Role.Button, onClick = it) } ?: Modifier
    PixelPanel(modifier = cardModifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTag(
                text = if (isRemote) "Remota" else "Campo",
                color = if (isRemote) PixelColors.Diamond else PixelColors.Grass,
            )
            if (!mission.reward.isNullOrBlank()) PixelTag("Premio", PixelColors.Gold)
            Spacer(Modifier.weight(1f))
            if (distance != null) {
                Text(
                    text = "A ~" + String.format(Locale("es", "CO"), "%.1f", distance) + " km",
                    style = PixelBodyStyle,
                    color = PixelColors.Gold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = mission.title,
            style = PixelBodyStyle.copy(fontSize = PixelBodyStyle.fontSize * 1.2f, lineHeight = PixelBodyStyle.lineHeight * 1.2f),
            color = PixelColors.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        val people = if (mission.maxParticipants == 1) "1 cupo" else "${mission.maxParticipants} cupos"
        Text(
            text =
                listOfNotNull(formatMissionDateTime(mission.dateTime), mission.category?.takeIf { it.isNotBlank() }, people)
                    .joinToString(" · "),
            style = PixelBodyStyle,
            color = PixelColors.MutedText,
        )
        if (showStatus) {
            Spacer(Modifier.height(8.dp))
            PixelTag("Estado: ${mission.status}", PixelColors.Diamond)
        }
    }
}

@Composable
private fun PixelTag(
    text: String,
    color: Color,
) {
    Text(
        text = text,
        style = PixelBodyStyle,
        color = PixelColors.Edge,
        modifier =
            Modifier
                .background(color)
                .border(2.dp, PixelColors.Edge)
                .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Modificador de chip seleccionable compartido con el panel de filtros. */
internal fun Modifier.filterChipBlock(selected: Boolean): Modifier =
    pixelBlock(if (selected) PixelColors.Grass else PixelColors.Panel, depth = 3.dp, highlight = if (selected) 0.35f else 0.12f)
