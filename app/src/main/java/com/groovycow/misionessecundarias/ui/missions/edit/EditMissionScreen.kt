package com.groovycow.misionessecundarias.ui.missions.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.ui.missions.formatMissionDateTime
import com.groovycow.misionessecundarias.ui.missions.toMessage
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Edición de los datos descriptivos y de la fecha de una misión publicada
 * (HU-032 y HU-033).
 *
 * @param mission Misión seleccionada por el publicador.
 * @param onBack Acción para volver al detalle sin guardar.
 * @param onSaved Acción al guardar correctamente, con la misión actualizada.
 * @param viewModel ViewModel del formulario.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMissionScreen(
    mission: Mission,
    onBack: () -> Unit,
    onSaved: (Mission) -> Unit,
    viewModel: EditMissionViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(mission.id) { viewModel.load(mission) }

    val savedMission = state.savedMission
    LaunchedEffect(savedMission) {
        savedMission?.let(onSaved)
    }

    Scaffold(
        containerColor = SandBackground,
        topBar = {
            TopAppBar(
                title = { Text("Editar misión", color = ForestGreen, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = EarthOrange,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SandBackground),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DescriptiveMissionSection(
                state = state,
                onTitleChange = viewModel::onTitleChange,
                onDescriptionChange = viewModel::onDescriptionChange,
                onRequirementsChange = viewModel::onRequirementsChange,
                onCategoryChange = viewModel::onCategoryChange,
                onRewardChange = viewModel::onRewardChange,
                onSave = viewModel::save,
            )
            Spacer(modifier = Modifier.height(12.dp))
            DateChangeSection(
                state = state,
                onDateClick = { showDatePicker = true },
                onTimeClick = { showTimePicker = true },
                onReasonChange = viewModel::onReasonChange,
                onPropose = viewModel::proposeDateChange,
            )
        }
    }

    if (showDatePicker) {
        MissionDatePickerDialog(
            initialDate = state.dateChangeDate,
            onDateSelected = viewModel::onDateChange,
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        MissionTimePickerDialog(
            initialTime = state.dateChangeTime,
            onTimeSelected = viewModel::onTimeChange,
            onDismiss = { showTimePicker = false },
        )
    }
}

@Composable
private fun DescriptiveMissionSection(
    state: EditMissionUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onRequirementsChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onRewardChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Text(
        text =
            "Los datos descriptivos solo se editan sin participantes aceptados. " +
                "El cambio de fecha se somete a votación si ya hay participantes.",
        color = BarkBrown,
        style = MaterialTheme.typography.bodyMedium,
    )
    EditField(
        label = "Título",
        value = state.title,
        onValueChange = onTitleChange,
        enabled = !state.isSaving,
    )
    EditField(
        label = "Descripción",
        value = state.description,
        onValueChange = onDescriptionChange,
        singleLine = false,
        enabled = !state.isSaving,
    )
    EditField(
        label = "Requisitos",
        value = state.requirements,
        onValueChange = onRequirementsChange,
        singleLine = false,
        enabled = !state.isSaving,
    )
    EditField(
        label = "Categoría (opcional)",
        value = state.category,
        onValueChange = onCategoryChange,
        enabled = !state.isSaving,
    )
    EditField(
        label = "Recompensa informativa (opcional)",
        value = state.reward,
        onValueChange = onRewardChange,
        singleLine = false,
        enabled = !state.isSaving,
    )
    Text(
        text = "Las recompensas son informativas: la plataforma no procesa pagos ni transacciones económicas.",
        color = BarkBrown,
        style = MaterialTheme.typography.bodySmall,
    )

    state.error?.let { error ->
        Text(error.toMessage(), color = AlertCoral)
    }

    Spacer(modifier = Modifier.height(4.dp))
    Button(
        onClick = onSave,
        enabled = !state.isSaving,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Text("Guardar cambios", fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun DateChangeSection(
    state: EditMissionUiState,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onReasonChange: (String) -> Unit,
    onPropose: () -> Unit,
) {
    Text(
        text = "Cambio de fecha",
        color = ForestGreen,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
    )
    Text(
        text = "Fecha actual: ${formatMissionDateTime(state.currentDateTime)}",
        color = BarkBrown,
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        text =
            "Si la misión tiene participantes aceptados, se abrirá una votación en el foro. " +
                "Si no los tiene, la fecha se actualizará directamente.",
        color = BarkBrown,
        style = MaterialTheme.typography.bodySmall,
    )

    OutlinedButton(
        onClick = onDateClick,
        enabled = !state.isProposingDateChange && state.dateChangeMessage == null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(state.dateChangeDate?.format(DATE_FORMAT) ?: "Seleccionar nueva fecha")
    }
    OutlinedButton(
        onClick = onTimeClick,
        enabled = !state.isProposingDateChange && state.dateChangeMessage == null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(state.dateChangeTime?.format(TIME_FORMAT) ?: "Seleccionar nueva hora")
    }
    OutlinedTextField(
        value = state.dateChangeReason,
        onValueChange = onReasonChange,
        label = { Text("Motivo del cambio") },
        minLines = 2,
        maxLines = 3,
        enabled = !state.isProposingDateChange && state.dateChangeMessage == null,
        modifier = Modifier.fillMaxWidth(),
    )

    state.dateChangeError?.let { error ->
        Text(error.toMessage(), color = AlertCoral)
    }
    state.dateChangeMessage?.let { message ->
        Text(message, color = ForestGreen, fontWeight = FontWeight.Bold)
    }

    Button(
        onClick = onPropose,
        enabled = !state.isProposingDateChange && state.dateChangeMessage == null,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (state.isProposingDateChange) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Text("Proponer cambio de fecha", fontWeight = FontWeight.ExtraBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MissionDatePickerDialog(
    initialDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val selectedDateMillis =
        initialDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onDateSelected(
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                        )
                    }
                    onDismiss()
                },
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MissionTimePickerDialog(
    initialTime: LocalTime?,
    onTimeSelected: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState =
        rememberTimePickerState(
            initialHour = initialTime?.hour ?: 9,
            initialMinute = initialTime?.minute ?: 0,
            is24Hour = true,
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selecciona la hora") },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(
                onClick = {
                    onTimeSelected(LocalTime.of(pickerState.hour, pickerState.minute))
                    onDismiss()
                },
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun EditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}

private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es", "CO"))
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private val ForestGreen = Color(0xFF214E34)
private val EarthOrange = Color(0xFFE58A3A)
private val SandBackground = Color(0xFFF7F3E8)
private val BarkBrown = Color(0xFF594A3C)
private val AlertCoral = Color(0xFFE85D3F)
