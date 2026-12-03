package com.groovycow.misionessecundarias.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.validation.ReportValidator
import com.groovycow.misionessecundarias.ui.theme.NaturePalette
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
        containerColor = NaturePalette.CreamSurface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (target is ReportTarget.Mission) "Reportar misión" else "Reportar usuario",
                style = MaterialTheme.typography.titleLarge,
                color = NaturePalette.ForestGreen,
                fontWeight = FontWeight.ExtraBold,
            )
            Text("¿Cuál es el motivo?", color = NaturePalette.BarkBrown, fontWeight = FontWeight.Bold)

            state.reasons.forEach { reason ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.selectedReason == reason,
                                enabled = !state.isSubmitting,
                                role = Role.RadioButton,
                                onClick = { viewModel.selectReason(reason) },
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = state.selectedReason == reason,
                        onClick = null,
                        colors =
                            RadioButtonDefaults.colors(
                                selectedColor = NaturePalette.ForestGreen,
                                unselectedColor = NaturePalette.BarkBrown,
                            ),
                    )
                    Text(
                        reason.label,
                        color = NaturePalette.BarkBrown,
                        modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 10.dp),
                    )
                }
            }
            state.reasonError?.let { FieldErrorText(it) }

            OutlinedTextField(
                value = state.details,
                onValueChange = viewModel::updateDetails,
                label = { Text("Describe lo que pasó") },
                enabled = !state.isSubmitting,
                isError = state.detailsError != null,
                minLines = 3,
                maxLines = 6,
                supportingText = {
                    Text("${state.details.length}/${ReportValidator.MAX_DETAILS}")
                },
                shape = RoundedCornerShape(12.dp),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NaturePalette.ForestGreen,
                        unfocusedBorderColor = NaturePalette.BarkBrown,
                        errorBorderColor = NaturePalette.AlertCoral,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
            state.detailsError?.let { FieldErrorText(it) }
            state.error?.let { FieldErrorText(it) }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = viewModel::submit,
                enabled = !state.isSubmitting,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(3.dp, NaturePalette.ForestGreen),
                colors = ButtonDefaults.buttonColors(containerColor = NaturePalette.EarthOrange, contentColor = NaturePalette.CreamSurface),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = NaturePalette.CreamSurface)
                } else {
                    Text("Enviar reporte", fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FieldErrorText(message: String) {
    Text(message, color = NaturePalette.AlertCoral, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
}
