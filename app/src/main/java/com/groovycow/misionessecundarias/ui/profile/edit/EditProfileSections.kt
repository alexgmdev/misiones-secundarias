package com.groovycow.misionessecundarias.ui.profile.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ProfileError
import com.groovycow.misionessecundarias.domain.validation.DescriptionValidator
import com.groovycow.misionessecundarias.domain.validation.ProfileField
import com.groovycow.misionessecundarias.ui.profile.ProfileMessages
import com.groovycow.misionessecundarias.ui.profile.components.PixelAvatarBlock
import com.groovycow.misionessecundarias.ui.profile.components.PixelAvatarGrid
import com.groovycow.misionessecundarias.ui.profile.components.PixelGenderSelector
import com.groovycow.misionessecundarias.ui.profile.components.PixelTextField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelPanel
import com.groovycow.misionessecundarias.ui.theme.PixelTextButton
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

@Composable
internal fun EditProfileHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = PixelColors.Edge)
        }
        Spacer(Modifier.width(12.dp))
        Text("EDITAR PERFIL", style = PixelTitleStyle, color = PixelColors.Text, modifier = Modifier.weight(1f))
    }
}

/** Formulario con el contenido desplazable y la barra de guardado fija al pie. */
@Composable
internal fun EditForm(
    state: EditProfileUiState,
    viewModel: EditProfileViewModel,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AvatarPhotoPanel(state = state, viewModel = viewModel)
            DataPanel(state = state, viewModel = viewModel)
            Spacer(Modifier.height(4.dp))
        }
        SaveBar(state = state, onSave = viewModel::save)
    }
}

private enum class AvatarTab(val label: String) { AVATAR("AVATAR"), PHOTO("FOTO") }

@Composable
private fun AvatarPhotoPanel(
    state: EditProfileUiState,
    viewModel: EditProfileViewModel,
) {
    // La pestaña inicial es solo de presentación: ambos valores (foto y avatar) se siguen editando y guardando.
    var tab by rememberSaveable { mutableStateOf(if (state.photoUrl != null) AvatarTab.PHOTO else AvatarTab.AVATAR) }
    PixelPanel {
        Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarTab.entries.forEach { entry ->
                PixelTab(entry.label, selected = tab == entry, onClick = { tab = entry }, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        if (tab == AvatarTab.AVATAR) {
            PixelAvatarGrid(
                selected = state.avatarId,
                onSelect = viewModel::onAvatarChange,
                errorText = state.fieldErrors[ProfileField.Avatar]?.let { ProfileMessages.fieldError(ProfileField.Avatar, it) },
            )
        } else {
            PhotoTab(state = state, onPhotoPicked = viewModel::onPhotoPicked)
        }
    }
}

@Composable
private fun PixelTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .padding(bottom = 4.dp)
                .pixelBlock(if (selected) PixelColors.Gold else PixelColors.Slot, depth = 4.dp)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(label, style = PixelTitleStyle, color = if (selected) PixelColors.OnGold else PixelColors.Text)
    }
}

@Composable
private fun PhotoTab(
    state: EditProfileUiState,
    onPhotoPicked: (String) -> Unit,
) {
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { onPhotoPicked(it.toString()) }
        }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PixelAvatarBlock(photoUrl = state.photoPreviewUri ?: state.photoUrl, avatar = null, size = 112.dp)
        PixelButton(
            onClick = {
                if (!state.isLoading) photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth().semantics { if (state.isLoading) disabled() },
            color = if (state.isLoading) PixelColors.Slot else PixelColors.Diamond,
        ) {
            Text("CAMBIAR FOTO", style = PixelTitleStyle, color = if (state.isLoading) PixelColors.MutedText else PixelColors.OnDiamond)
        }
        if (state.photoError != null) {
            Text(
                text = ProfileMessages.error(state.photoError),
                style = PixelBodyStyle,
                color = PixelColors.Redstone,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DataPanel(
    state: EditProfileUiState,
    viewModel: EditProfileViewModel,
) {
    val errors = state.fieldErrors
    val nicknameError =
        if (state.error == ProfileError.NicknameTaken) {
            ProfileMessages.error(ProfileError.NicknameTaken)
        } else {
            errors[ProfileField.Nickname]?.let { ProfileMessages.fieldError(ProfileField.Nickname, it) }
        }
    val descriptionError = errors[ProfileField.Description]?.let { ProfileMessages.fieldError(ProfileField.Description, it) }
    PixelPanel {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PixelTextField(
                value = state.nickname,
                onValueChange = viewModel::onNicknameChange,
                label = "APODO",
                errorText = nicknameError,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GÉNERO", style = PixelBodyStyle, color = PixelColors.Gold)
                PixelGenderSelector(
                    selected = state.gender,
                    onSelect = viewModel::onGenderChange,
                    errorText = errors[ProfileField.Gender]?.let { ProfileMessages.fieldError(ProfileField.Gender, it) },
                )
            }
            PixelTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                label = "DESCRIPCIÓN (OPCIONAL)",
                singleLine = false,
                minLines = 4,
                errorText = descriptionError,
                counterText = "${state.description.length}/${DescriptionValidator.MAX_LENGTH}",
            )
        }
    }
}

@Composable
private fun SaveBar(
    state: EditProfileUiState,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.error != null) {
            Text(
                text = ProfileMessages.error(state.error),
                style = PixelBodyStyle,
                color = PixelColors.Redstone,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        PixelButton(
            onClick = { if (!state.isLoading) onSave() },
            modifier = Modifier.fillMaxWidth().semantics { if (state.isLoading) disabled() },
            color = if (state.isLoading) PixelColors.Slot else PixelColors.Grass,
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = PixelColors.Text, strokeWidth = 3.dp)
            } else {
                Text("GUARDAR CAMBIOS", style = PixelTitleStyle, color = PixelColors.OnGrass)
            }
        }
    }
}

@Composable
internal fun EditLoadingPanel() {
    PixelPanel {
        Text("Cargando tu perfil...", style = PixelBodyStyle, color = PixelColors.Text)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp), color = PixelColors.Grass, trackColor = PixelColors.Slot)
    }
}

@Composable
internal fun EditLoadErrorPanel(
    error: ProfileError,
    onRetry: () -> Unit,
) {
    PixelPanel {
        Text(ProfileMessages.error(error), style = PixelBodyStyle, color = PixelColors.Redstone)
        Spacer(Modifier.height(12.dp))
        PixelTextButton("REINTENTAR", onRetry, Modifier.fillMaxWidth(), PixelColors.Redstone, PixelColors.OnRedstone)
    }
}
