package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.R
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_MESSAGE
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_TITLE
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.moderation.ModeratorSignOutViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla principal del Panel Administrativo de Moderador en estilo Pixel Art Retro (HU-088 a HU-093).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    onBack: () -> Unit,
    onOpenReports: () -> Unit = {},
    onNavigateToReport: (ModerationReport) -> Unit = {},
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AdminPanelViewModel = koinViewModel(),
    onOpenPublicationMetrics: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val signOutViewModel: ModeratorSignOutViewModel = koinViewModel()
    val signOutState by signOutViewModel.uiState.collectAsState()
    LaunchedEffect(signOutViewModel) {
        signOutViewModel.events.collect { onSignedOut() }
    }
    if (signOutState.showConfirm || signOutState.isSigningOut) {
        SignOutConfirmDialog(
            title = MODERATOR_SIGN_OUT_TITLE,
            message = MODERATOR_SIGN_OUT_MESSAGE,
            onConfirm = signOutViewModel::confirm,
            onDismiss = signOutViewModel::dismiss,
            isLoading = signOutState.isSigningOut,
        )
    }
    signOutState.error?.let { message ->
        AlertDialog(
            onDismissRequest = signOutViewModel::dismissError,
            title = { Text("No fue posible cerrar sesión") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = signOutViewModel::dismissError) { Text("Aceptar") } },
        )
    }

    Scaffold(
        containerColor = PixelBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "PANEL ADMINISTRATIVO",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = signOutViewModel::requestSignOut) {
                        Text("SALIR", color = PixelCoral, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    IconButton(onClick = viewModel::loadMetrics) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Recargar métricas",
                            tint = PixelGold,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PixelBg),
            )
        },
    ) { paddingValues ->
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
            ) {
                if (uiState != AdminPanelUiState.AccessDenied && onOpenPublicationMetrics != null) {
                    PixelArtButton(
                        onClick = onOpenPublicationMetrics,
                        backgroundColor = PixelBlue,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Text(
                            text = "MÉTRICAS AGREGADAS",
                            color = PixelBorder,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (val state = uiState) {
                        is AdminPanelUiState.Loading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center),
                                color = PixelGold,
                            )
                        }

                        is AdminPanelUiState.AccessDenied -> {
                            AccessDeniedView(
                                onBack = onBack,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }

                        is AdminPanelUiState.Error -> {
                            ErrorView(
                                onRetry = viewModel::loadMetrics,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }

                        is AdminPanelUiState.Success -> {
                            MetricsDashboard(
                                metrics = state.metrics,
                                selectedPeriod = state.selectedPeriod,
                                selectedCategory = state.selectedCategory,
                                onUpdatePeriod = viewModel::updatePeriod,
                                onUpdateCategory = viewModel::updateCategory,
                                onOpenReports = onOpenReports,
                                onNavigateToReport = onNavigateToReport,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            PixelGroundFooter(modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Dashboard ejecutivo con indicadores, filtros y gráficos operativos estilo Pixel Art. */
@Composable
private fun MetricsDashboard(
    metrics: AdminMetrics,
    selectedPeriod: AdminTimePeriod,
    selectedCategory: String?,
    onUpdatePeriod: (AdminTimePeriod) -> Unit,
    onUpdateCategory: (String?) -> Unit,
    onOpenReports: () -> Unit,
    onNavigateToReport: (ModerationReport) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 14.dp)
                .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ExecutiveHeader()

        // HU-091 & HU-092: Filtros de Período de Tiempo y Categoría Temática
        FiltersSection(
            selectedPeriod = selectedPeriod,
            selectedCategory = selectedCategory,
            onUpdatePeriod = onUpdatePeriod,
            onUpdateCategory = onUpdateCategory,
        )

        // HU-088: Las 6 tarjetas obligatorias con colores consistentes
        Text(
            text = "RESUMEN OPERATIVO (6 TARJETAS)",
            color = PixelGold,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCard(
                title = "Usuarios registrados",
                value = metrics.totalUsers,
                icon = Icons.Default.Person,
                accentColor = Color(0xFFA0AABF),
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones publicadas",
                value = metrics.publishedMissions,
                icon = null,
                painterResId = R.drawable.ic_compass,
                accentColor = PixelGold,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCard(
                title = "Misiones activas",
                value = metrics.activeMissions,
                icon = Icons.Default.PlayArrow,
                accentColor = PixelBlue,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones completadas",
                value = metrics.completedMissions,
                icon = Icons.Default.CheckCircle,
                accentColor = PixelGreen,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCard(
                title = "Reportes pendientes",
                value = metrics.pendingReports,
                icon = null,
                painterResId = R.drawable.ic_settings,
                accentColor = PixelOrange,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones suspendidas",
                value = metrics.suspendedMissions,
                icon = Icons.Default.Lock,
                accentColor = PixelCoral,
                modifier = Modifier.weight(1f),
            )
        }

        // HU-089: Gráfico de distribución de misiones por estado (Excluye 'Borrador')
        MissionStatusDistributionChart(metrics)

        // HU-090 & HU-093: Vista previa 'Reportes que requieren atención' y redirección 'Revisar'
        PriorityReportsPreviewSection(
            reports = metrics.priorityReports,
            onOpenReports = onOpenReports,
            onNavigateToReport = onNavigateToReport,
        )

        Spacer(modifier = Modifier.height(4.dp))
    }
}

/** Sección de filtros por Período de Tiempo (HU-091) y Categoría Temática (HU-092). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltersSection(
    selectedPeriod: AdminTimePeriod,
    selectedCategory: String?,
    onUpdatePeriod: (AdminTimePeriod) -> Unit,
    onUpdateCategory: (String?) -> Unit,
) {
    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "FILTROS DEL PANEL",
                color = PixelGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )

            // Filtro por Período de Tiempo (HU-091)
            Text(
                text = "Período de tiempo:",
                color = Color(0xFFA0AABF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AdminTimePeriod.entries.forEach { period ->
                    val isSelected = selectedPeriod == period
                    Box(
                        modifier =
                            Modifier
                                .clickable { onUpdatePeriod(period) }
                                .background(if (isSelected) PixelGreen else PixelBg)
                                .border(2.dp, PixelBorder)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = period.label,
                            color = if (isSelected) PixelBorder else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Filtro por Categoría Temática (HU-092)
            Text(
                text = "Categoría temática (Afecta solo misiones):",
                color = Color(0xFFA0AABF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            val categories = listOf("Todas", "Ecológica", "Social", "Educación", "Tecnología", "Mascotas")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { cat ->
                    val isAll = cat == "Todas"
                    val isSelected = (isAll && selectedCategory == null) || selectedCategory == cat
                    Box(
                        modifier =
                            Modifier
                                .clickable { onUpdateCategory(if (isAll) null else cat) }
                                .background(if (isSelected) PixelBlue else PixelBg)
                                .border(2.dp, PixelBorder)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = cat,
                            color = if (isSelected) PixelBorder else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** HU-089: Gráfico de distribución de misiones por estado (Excluye 'Borrador'). */
@Composable
private fun MissionStatusDistributionChart(metrics: AdminMetrics) {
    val totalMissions = metrics.statusDistribution.sumOf { it.count }

    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChartHeading(
                title = "DISTRIBUCIÓN POR ESTADO",
                subtitle = "Flujo global de actividades (Excluye misiones en borrador)",
            )

            metrics.statusDistribution.forEach { item ->
                val ratio =
                    if (totalMissions > 0) {
                        (item.count.toFloat() / totalMissions.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                val color =
                    when (item.status) {
                        "Publicada" -> PixelGold
                        "Asignada" -> PixelBlue
                        "En progreso" -> PixelBlue
                        "Completada" -> PixelGreen
                        "Cancelada" -> Color(0xFFA0AABF)
                        "Reportada" -> PixelOrange
                        "Suspendida" -> PixelCoral
                        else -> Color(0xFFA0AABF)
                    }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(item.status, fontSize = 12.sp, color = Color(0xFFA0AABF), fontWeight = FontWeight.Bold)
                        Text(
                            text = "${item.count}",
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(10.dp).border(1.dp, PixelBorder),
                        color = color,
                        trackColor = PixelBg,
                    )
                }
            }
        }
    }
}

/** HU-090 & HU-093: Vista previa de reportes prioritarios con acción 'Revisar'. */
@Composable
private fun PriorityReportsPreviewSection(
    reports: List<ModerationReport>,
    onOpenReports: () -> Unit,
    onNavigateToReport: (ModerationReport) -> Unit,
) {
    PixelArtCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "REPORTES PRIORITARIOS",
                        color = PixelGold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Casos urgentes que requieren atención",
                        color = Color(0xFFA0AABF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(onClick = onOpenReports) {
                    Text("VER TODOS", color = PixelBlue, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            if (reports.isEmpty()) {
                Text(
                    text = "No hay reportes prioritarios pendientes en este momento.",
                    color = Color(0xFFA0AABF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                reports.forEach { report ->
                    PixelArtCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = Color(0xFF161B30),
                        shadowOffset = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .background(if (report.priority == "Alta") PixelCoral else PixelOrange)
                                                .border(1.dp, PixelBorder)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "PRIORIDAD ${report.priority.uppercase()}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = report.targetType,
                                        color = PixelBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = report.reason,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                )
                                report.createdAt?.let { date ->
                                    Text(
                                        text = date.take(16).replace('T', ' '),
                                        color = Color(0xFFA0AABF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            // HU-093: Acción 'Revisar' que redirige directamente al reporte
                            PixelArtButton(
                                onClick = { onNavigateToReport(report) },
                                backgroundColor = PixelGreen,
                                paddingHorizontal = 10.dp,
                                paddingVertical = 6.dp,
                                shadowOffset = 3.dp,
                            ) {
                                Text(
                                    text = "REVISAR",
                                    color = PixelBorder,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExecutiveHeader() {
    PixelArtCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = PixelCardBg,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PANEL DE CONTROL",
                    color = PixelGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Resumen operativo",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Actividad y participación de la plataforma",
                    color = Color(0xFFA0AABF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier =
                    Modifier
                        .background(PixelGreen)
                        .border(2.dp, PixelBorder)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "AUTORIZADO",
                    color = PixelBorder,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

/** Tarjeta compacta para una métrica de resumen. */
@Composable
private fun MetricCard(
    title: String,
    value: Int,
    icon: ImageVector? = null,
    painterResId: Int? = null,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    PixelArtCard(
        modifier = modifier.heightIn(min = 120.dp),
        backgroundColor = PixelCardBg,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .background(accentColor.copy(alpha = 0.2f))
                        .border(1.dp, PixelBorder),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (painterResId != null) {
                    Icon(
                        painter = painterResource(painterResId),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value.toString(),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title.uppercase(),
                color = Color(0xFFA0AABF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 13.sp,
            )
        }
    }
}

@Composable
private fun ChartHeading(
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = PixelGold,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = subtitle,
            color = Color(0xFFA0AABF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Vista de Acceso Denegado cuando el rol no es autorizado. */
@Composable
private fun AccessDeniedView(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PixelArtCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = PixelCoral,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "ACCESO RESTRINGIDO",
                color = PixelCoral,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Esta sección está reservada exclusivamente para personal con rol de Moderador o Administrador.",
                color = Color(0xFFA0AABF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            PixelArtButton(
                onClick = onBack,
                backgroundColor = PixelGreen,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "VOLVER",
                    color = PixelBorder,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Vista de error genérico. */
@Composable
private fun ErrorView(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PixelArtCard(modifier = modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "No se pudieron cargar las métricas operativas.",
                color = PixelCoral,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            PixelArtButton(
                onClick = onRetry,
                backgroundColor = PixelGreen,
            ) {
                Text(
                    text = "REINTENTAR",
                    color = PixelBorder,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun PixelArtCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(borderColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(borderWidth, borderColor)
                    .padding(14.dp),
            content = content,
        )
    }
}

@Composable
private fun PixelArtButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = PixelCardBg,
    borderColor: Color = PixelBorder,
    borderWidth: Dp = 4.dp,
    shadowOffset: Dp = 4.dp,
    paddingHorizontal: Dp = 14.dp,
    paddingVertical: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .background(borderColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(backgroundColor)
                    .border(borderWidth, borderColor)
                    .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
            content = content,
        )
    }
}

@Composable
private fun PixelGroundFooter(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .height(24.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(PixelGrass),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(PixelDirt),
        )
    }
}

// Colores de la paleta Pixel Art
private val PixelBg = Color(0xFF12172A)
private val PixelCardBg = Color(0xFF1E2542)
private val PixelBorder = Color(0xFF0B0D18)
private val PixelGreen = Color(0xFF6FD45A)
private val PixelGold = Color(0xFFF2B632)
private val PixelBlue = Color(0xFF5BB3F0)
private val PixelOrange = Color(0xFFE58A3A)
private val PixelCoral = Color(0xFFE85D3F)
private val PixelGrass = Color(0xFF5FB544)
private val PixelDirt = Color(0xFF6B4A2F)
