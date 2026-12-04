package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.validation.ReportValidator
import com.groovycow.misionessecundarias.ui.profile.components.PixelTextField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Hoja inferior para reportar una misión o un usuario (HU-098, HU-099).
 *
 * @param target Destino del reporte; define el título y el catálogo de motivos.
 * @param onDismiss Se invoca al cerrar la hoja sin enviar.
 * @param onSent Se invoca con el mensaje de éxito cuando el reporte se registró.
 * @param viewModel ViewModel del formulario.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    target: ReportTarget,
    onDismiss: () -> Unit,
    onSent: (String) -> Unit,
    viewModel: ReportViewModel = koinViewModel(key = "report-${target.dbType}-${target.id}") { parametersOf(target) },
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReportEvent.Sent -> onSent(event.message)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.isSubmitting) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PixelColors.Panel,
        shape = RectangleShape,
        dragHandle = null,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(PixelColors.Redstone))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (target is ReportTarget.Mission) "REPORTAR MISIÓN" else "REPORTAR USUARIO",
                style = PixelTitleStyle,
                color = ReportPink,
            )
            Text("¿CUÁL ES EL MOTIVO?", style = PixelBodyStyle.copy(fontSize = 8.sp), color = PixelColors.MutedText)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.reasons.forEach { reason ->
                    ReasonRow(reason, state.selectedReason == reason, !state.isSubmitting) { viewModel.selectReason(reason) }
                }
            }
            state.reasonError?.let { ReportErrorBox(it) }

            val required = state.selectedReason?.isOther == true
            PixelTextField(
                value = state.details,
                onValueChange = viewModel::updateDetails,
                label = if (required) "DESCRIBE LO QUE PASÓ (OBLIGATORIO)" else "DESCRIBE LO QUE PASÓ",
                singleLine = false,
                minLines = 3,
                errorText = state.detailsError,
                counterText = "${state.details.length}/${ReportValidator.MAX_DETAILS}",
            )
            state.error?.let { ReportErrorBox(it) }

            SendReportButton(enabled = !state.isSubmitting, isSubmitting = state.isSubmitting, onClick = viewModel::submit)
        }
    }
}
