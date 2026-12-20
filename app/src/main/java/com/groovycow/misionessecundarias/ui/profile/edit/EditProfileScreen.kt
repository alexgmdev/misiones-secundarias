package com.groovycow.misionessecundarias.ui.profile.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelGround
import org.koin.androidx.compose.koinViewModel

/**
 * Pantalla "Editar Perfil" (HU-008). Carga el perfil al entrar y vuelve a Mi perfil al guardar.
 *
 * @param onBack Acción al volver (flecha) sin guardar.
 * @param onSaved Acción cuando los cambios se guardaron.
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: EditProfileViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }
    EditProfileContent(state = state, viewModel = viewModel, onBack = onBack)
}

@Composable
private fun EditProfileContent(
    state: EditProfileUiState,
    viewModel: EditProfileViewModel,
    onBack: () -> Unit,
) {
    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            EditProfileHeader(onBack)
            when {
                state.isLoaded -> EditForm(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
                state.loadError != null ->
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        EditLoadErrorPanel(error = state.loadError, onRetry = viewModel::load)
                    }
                else -> Column(Modifier.weight(1f).padding(horizontal = 16.dp)) { EditLoadingPanel() }
            }
            PixelGround()
        }
    }
}
