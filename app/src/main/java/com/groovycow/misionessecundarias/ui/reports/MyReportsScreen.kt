package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.MyReport
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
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
    Column(Modifier.fillMaxSize().background(PixelColors.Night).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = PixelColors.Edge)
            }
            Text("MIS REPORTES", style = PixelTitleStyle, color = PixelColors.Text)
        }
        ReportStepsLegend(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp))
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            when {
                state.isLoading ->
                    Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = PixelColors.Gold) }
                state.errorMessage != null -> MessageWithRetry(state.errorMessage, "Reintentar", onRefresh)
                state.reports.isEmpty() -> MessageWithRetry("Aún no has enviado reportes", null, onRefresh)
                else -> ReportList(state.reports)
            }
        }
        PixelGround()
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
        Text(message, style = PixelBodyStyle, color = PixelColors.MutedText, textAlign = TextAlign.Center)
        if (retryLabel != null) {
            PixelTextButton(text = retryLabel.uppercase(), onClick = onRetry, color = PixelColors.Grass, textColor = PixelColors.OnGrass)
        }
    }
}

@Composable
private fun ReportList(reports: List<MyReport>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(reports, key = { it.id }) { ReportCard(it, formatDate(it.createdAt)) }
    }
}

private fun formatDate(iso: String): String = runCatching { OffsetDateTime.parse(iso).format(DATE_FORMAT) }.getOrDefault(iso)
