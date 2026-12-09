package com.groovycow.misionessecundarias.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.AdminError
import com.groovycow.misionessecundarias.domain.model.PublicationMetrics
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel

/** Vista de las métricas agregadas de publicaciones (HU-094). */
@Composable
fun PublicationMetricsScreen(
    onBack: () -> Unit,
    viewModel: PublicationMetricsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val activity by viewModel.activity.collectAsState()
    val categories by viewModel.categoryDistribution.collectAsState()
    val comparison by viewModel.periodComparison.collectAsState()
    DisposableEffect(viewModel) {
        viewModel.loadMetrics()
        onDispose(viewModel::clearMetrics)
    }

    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PublicationMetricsHeader(onBack)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val currentState = state) {
                    PublicationMetricsUiState.Loading -> PublicationMetricsLoading()
                    PublicationMetricsUiState.AccessDenied -> PublicationMetricsMessage(AdminError.AccessDenied)
                    is PublicationMetricsUiState.Error -> PublicationMetricsMessage(currentState.error, viewModel::loadMetrics)
                    is PublicationMetricsUiState.Success -> {
                        PublicationMetricCards(currentState.metrics)
                        PixelTextButton(
                            text = "Comparar períodos",
                            onClick = viewModel::openComparison,
                            modifier = Modifier.fillMaxWidth(),
                            color = PixelColors.Diamond,
                            textColor = PixelColors.OnDiamond,
                        )
                        comparison?.let { dialogState ->
                            ComparePeriodsDialog(
                                state = dialogState,
                                onSelectPeriods = viewModel::selectComparisonPeriods,
                                onCompare = viewModel::comparePeriods,
                                onDismiss = viewModel::closeComparison,
                            )
                        }
                        LaunchedEffect(viewModel) {
                            viewModel.loadActivity()
                            viewModel.loadCategoryDistribution()
                        }
                        activity?.let { chartState ->
                            MissionActivityChart(
                                state = chartState,
                                onPreviousMonth = { viewModel.moveActivityMonth(-1) },
                                onNextMonth = { viewModel.moveActivityMonth(1) },
                                onRetry = viewModel::loadActivity,
                            )
                        }
                        MissionCategoryChart(categories, onRetry = viewModel::loadCategoryDistribution)
                    }
                }
            }
            PixelGround()
        }
    }
}

@Composable
private fun PublicationMetricsHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Text(
            text = "Métricas agregadas",
            style = PixelTitleStyle,
            color = PixelColors.Text,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
    }
}

@Composable
private fun PublicationMetricCards(metrics: PublicationMetrics) {
    PublicationMetricCard("Misiones publicadas", metrics.publishedMissions, PixelColors.Diamond)
    PublicationMetricCard("Misiones completadas", metrics.completedMissions, PixelColors.Grass)
    PublicationMetricCard("Misiones en actividad", metrics.activeMissions, PixelColors.Gold)
    PublicationMetricCard("Reportes recibidos", metrics.receivedReports, PixelColors.Redstone)
}

@Composable
private fun PublicationMetricCard(
    label: String,
    count: Long,
    accent: Color,
) {
    PixelPanel(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = PixelBodyStyle, color = PixelColors.Text)
            Text(count.toString(), style = PixelTitleStyle.copy(fontSize = 20.sp, lineHeight = 28.sp), color = accent)
        }
    }
}

@Composable
private fun PublicationMetricsLoading() {
    PixelPanel {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(color = PixelColors.Diamond)
            Text("Cargando métricas…", style = PixelBodyStyle, color = PixelColors.Text)
        }
    }
}

@Composable
internal fun PublicationMetricsMessage(
    error: AdminError,
    onRetry: (() -> Unit)? = null,
) {
    val message =
        when (error) {
            AdminError.AccessDenied -> "Solo los moderadores pueden consultar estas métricas."
            AdminError.SessionRequired -> "Inicia sesión para consultar las métricas."
            AdminError.NoConnection -> "Comprueba tu conexión e inténtalo de nuevo."
            AdminError.ServerError -> "No pudimos cargar las métricas."
        }

    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = PixelBodyStyle, color = PixelColors.Text)
            if (onRetry != null) {
                PixelTextButton(
                    text = "Reintentar",
                    onClick = onRetry,
                    color = PixelColors.Diamond,
                    textColor = PixelColors.OnDiamond,
                )
            }
        }
    }
}
