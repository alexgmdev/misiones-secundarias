package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.domain.model.PublicReportStatus
import com.groovycow.misionessecundarias.ui.theme.NaturePalette
import org.koin.androidx.compose.koinViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FORMAT = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es", "CO"))

/**
 * Pantalla "Mis reportes" (HU-103): estado de seguimiento de las denuncias enviadas por el usuario.
 *
 * @param onBack Acción al volver a Ajustes.
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun MyReportsScreen(
    onBack: () -> Unit,
    viewModel: MyReportsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    MyReportsContent(state, onBack, viewModel::refresh)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyReportsContent(
    state: MyReportsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Scaffold(
        containerColor = NaturePalette.SandBackground,
        topBar = {
            TopAppBar(
                title = { Text("Mis reportes", fontWeight = FontWeight.ExtraBold, color = NaturePalette.ForestGreen) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = NaturePalette.EarthOrange)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NaturePalette.SandBackground),
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                state.isLoading ->
                    Box(
                        Modifier.fillMaxSize(),
                        Alignment.Center,
                    ) { CircularProgressIndicator(color = NaturePalette.RiverTeal) }
                state.errorMessage != null -> MessageWithRetry(state.errorMessage, "Reintentar", onRefresh)
                state.reports.isEmpty() -> MessageWithRetry("Aún no has enviado reportes", null, onRefresh)
                else -> ReportList(state.reports)
            }
        }
    }
}

@Composable
private fun MessageWithRetry(
    message: String,
    retryLabel: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = NaturePalette.BarkBrown, textAlign = TextAlign.Center)
        if (retryLabel != null) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = NaturePalette.ForestGreen, contentColor = NaturePalette.CreamSurface),
            ) {
                Text(retryLabel, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun ReportList(reports: List<MyReport>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(reports, key = { it.id }) { ReportCard(it) }
    }
}

@Composable
private fun ReportCard(report: MyReport) {
    val color = statusColor(report.publicStatus)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NaturePalette.CreamSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(3.dp, color),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(formatDate(report.createdAt), color = NaturePalette.RiverTeal, fontWeight = FontWeight.Bold)
            Text("${report.targetType}: ${report.targetLabel}", color = NaturePalette.ForestGreen, fontWeight = FontWeight.ExtraBold)
            Text("Motivo: ${report.reason}", color = NaturePalette.BarkBrown)
            Text(
                text = report.publicStatus.label,
                color = NaturePalette.BarkBrown,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier.background(
                        color.copy(alpha = 0.3f),
                        RoundedCornerShape(50),
                    ).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

private fun statusColor(status: PublicReportStatus): Color =
    when (status) {
        PublicReportStatus.RECEIVED -> NaturePalette.SunYellow
        PublicReportStatus.IN_REVIEW -> NaturePalette.RiverTeal
        PublicReportStatus.RESOLVED -> NaturePalette.ForestGreen
    }

private fun formatDate(iso: String): String = runCatching { OffsetDateTime.parse(iso).format(DATE_FORMAT) }.getOrDefault(iso)
