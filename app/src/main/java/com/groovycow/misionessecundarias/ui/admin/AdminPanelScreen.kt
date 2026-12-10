package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.AdminMetrics
import com.groovycow.misionessecundarias.domain.model.AdminTimePeriod
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_MESSAGE
import com.groovycow.misionessecundarias.ui.components.MODERATOR_SIGN_OUT_TITLE
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import com.groovycow.misionessecundarias.ui.moderation.ModeratorSignOutViewModel
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla principal del Panel Administrativo de Moderador (HU-088 a HU-093).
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
        containerColor = AdminSand,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Panel Administrativo",
                        color = AdminForest,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = AdminForest,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = signOutViewModel::requestSignOut) {
                        Text("Salir", color = AdminForest, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = viewModel::loadMetrics) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Recargar métricas",
                            tint = AdminForest,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AdminSand),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
        ) {
            if (uiState != AdminPanelUiState.AccessDenied && onOpenPublicationMetrics != null) {
                PixelTextButton(
                    text = "Métricas agregadas",
                    onClick = onOpenPublicationMetrics,
                    modifier = Modifier.fillMaxWidth(),
                    color = PixelColors.Diamond,
                    textColor = PixelColors.OnDiamond,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val state = uiState) {
                    is AdminPanelUiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = AdminForest,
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
    }
}

/** Dashboard ejecutivo con indicadores, filtros y gráficos operativos. */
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
                .padding(vertical = 16.dp),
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
            text = "Resumen Operativo (6 Tarjetas)",
            style = MaterialTheme.typography.titleMedium,
            color = AdminForest,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCard(
                title = "Usuarios registrados",
                value = metrics.totalUsers,
                icon = Icons.Default.Person,
                accentColor = AdminBrown,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones publicadas",
                value = metrics.publishedMissions,
                icon = Icons.Default.Star,
                accentColor = AdminForest,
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
                accentColor = AdminTeal,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones completadas",
                value = metrics.completedMissions,
                icon = Icons.Default.CheckCircle,
                accentColor = AdminLeaf,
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
                icon = Icons.Default.Warning,
                accentColor = AdminOrange,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Misiones suspendidas",
                value = metrics.suspendedMissions,
                icon = Icons.Default.Lock,
                accentColor = AdminCoral,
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AdminCream),
        border = BorderStroke(1.dp, AdminBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Filtros del Panel",
                color = AdminForest,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
            )

            // Filtro por Período de Tiempo (HU-091)
            Text(
                text = "Período de tiempo:",
                color = AdminBrown,
                style = MaterialTheme.typography.labelMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AdminTimePeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { onUpdatePeriod(period) },
                        label = { Text(period.label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AdminForest,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }

            // Filtro por Categoría Temática (HU-092)
            Text(
                text = "Categoría temática (Afecta solo misiones):",
                color = AdminBrown,
                style = MaterialTheme.typography.labelMedium,
            )
            val categories = listOf("Todas", "Ecológica", "Social", "Educación", "Tecnología", "Mascotas")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                categories.forEach { cat ->
                    val isAll = cat == "Todas"
                    val isSelected = (isAll && selectedCategory == null) || selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { onUpdateCategory(if (isAll) null else cat) },
                        label = { Text(cat) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AdminTeal,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }
        }
    }
}

/** HU-089: Gráfico de distribución de misiones por estado (Excluye 'Borrador'). */
@Composable
private fun MissionStatusDistributionChart(metrics: AdminMetrics) {
    val totalMissions = metrics.statusDistribution.sumOf { it.count }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AdminBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChartHeading(
                title = "Distribución por Estado de Misión",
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
                        "Publicada" -> AdminForest
                        "Asignada" -> AdminTeal
                        "En progreso" -> AdminTeal
                        "Completada" -> AdminLeaf
                        "Cancelada" -> AdminBrown
                        "Reportada" -> AdminOrange
                        "Suspendida" -> AdminCoral
                        else -> AdminMuted
                    }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(item.status, style = MaterialTheme.typography.bodySmall, color = AdminBrown)
                        Text(
                            text = "${item.count}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AdminForest,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = color,
                        trackColor = AdminTrack,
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AdminBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Reportes que requieren atención",
                        color = AdminForest,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Casos urgentes priorizados",
                        color = AdminMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onOpenReports) {
                    Text("Ver todos", color = AdminForest, fontWeight = FontWeight.Bold)
                }
            }

            if (reports.isEmpty()) {
                Text(
                    text = "No hay reportes prioritarios pendientes en este momento.",
                    color = AdminBrown,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                reports.forEach { report ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = AdminCream),
                        border = BorderStroke(1.dp, AdminBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = if (report.priority == "Alta") AdminCoral else AdminOrange,
                                        shape = RoundedCornerShape(4.dp),
                                    ) {
                                        Text(
                                            text = "Prioridad ${report.priority}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = report.targetType,
                                        color = AdminBrown,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = report.reason,
                                    color = AdminForest,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                report.createdAt?.let { date ->
                                    Text(
                                        text = date.take(16).replace('T', ' '),
                                        color = AdminMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            // HU-093: Acción 'Revisar' que redirige directamente al reporte
                            OutlinedButton(
                                onClick = { onNavigateToReport(report) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminForest),
                            ) {
                                Text("Revisar", fontWeight = FontWeight.Bold)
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AdminForest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PANEL DE CONTROL",
                    color = AdminLightLeaf,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Resumen operativo",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Actividad y participación de la plataforma",
                    color = AdminHeaderText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                color = AdminBadge,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = "ACCESO AUTORIZADO",
                    color = AdminForest,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.heightIn(min = 120.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AdminBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(38.dp)
                        .background(accentColor.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value.toString(),
                color = AdminForest,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                color = AdminBrown,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ChartHeading(
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            color = AdminForest,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = subtitle,
            color = AdminMuted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Vista de Acceso Denegado cuando el rol no es autorizado. */
@Composable
private fun AccessDeniedView(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AdminCream),
        border = BorderStroke(2.dp, AdminCoral),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = AdminCoral,
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Acceso Restringido",
                color = AdminCoral,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Esta sección está reservada exclusivamente para personal con rol de Moderador o Administrador.",
                color = AdminBrown,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AdminForest),
            ) {
                Text("Volver", fontWeight = FontWeight.Bold)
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
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No se pudieron cargar las métricas operativas.",
            color = AdminCoral,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = AdminForest),
        ) {
            Text("Reintentar")
        }
    }
}

private val AdminForest = Color(0xFF214E34)
private val AdminLeaf = Color(0xFF64A95C)
private val AdminLightLeaf = Color(0xFFDCEFD3)
private val AdminSand = Color(0xFFF7F3E8)
private val AdminCream = Color(0xFFFFFCF3)
private val AdminBrown = Color(0xFF594A3C)
private val AdminCoral = Color(0xFFE85D3F)
private val AdminTeal = Color(0xFF38A89D)
private val AdminOrange = Color(0xFFE58A3A)
private val AdminHeaderText = Color(0xFFE5EFE8)
private val AdminBadge = Color(0xFFE5EFE8)
private val AdminBorder = Color(0xFFE4EAE5)
private val AdminMuted = Color(0xFF68766D)
private val AdminTrack = Color(0xFFE7ECE8)
