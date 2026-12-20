package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportStatus
import com.groovycow.misionessecundarias.ui.components.PixelAccentPanel
import com.groovycow.misionessecundarias.ui.components.PixelActionButton
import com.groovycow.misionessecundarias.ui.components.PixelMetaStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ReportedMissionVisibilityAction(
    report: ModerationReport,
    isHidden: Boolean,
    viewModel: ReportedMissionVisibilityViewModel =
        koinViewModel(key = "mission-visibility-${report.id}") { parametersOf(report, isHidden) },
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(isHidden) { viewModel.syncVisibility(isHidden) }

    val canHide = report.reportStatus == ReportStatus.PENDIENTE || report.reportStatus == ReportStatus.EN_REVISION
    if (!state.isHidden && !canHide) return

    PixelAccentPanel(PixelColors.Gold) {
        Text(
            if (state.isHidden) {
                "La misión está oculta del público hasta que el equipo restaure su visibilidad."
            } else {
                "Retírala temporalmente de listas y búsquedas."
            },
            style = PixelMetaStyle,
            color = PixelColors.MutedText,
        )
        PixelActionButton(
            text =
                when {
                    state.isUpdating -> "ACTUALIZANDO..."
                    state.isHidden -> "RESTAURAR VISIBILIDAD"
                    else -> "OCULTAR TEMPORALMENTE"
                },
            onClick = { viewModel.setHidden(!state.isHidden) },
            color = if (state.isHidden) PixelColors.Grass else PixelColors.Gold,
            textColor = if (state.isHidden) PixelColors.OnGrass else PixelColors.OnGold,
            enabled = !state.isUpdating,
        )
        state.message?.let {
            Text(it, style = PixelMetaStyle, color = if (state.hasError) PixelColors.Redstone else PixelColors.Grass)
        }
    }
}
