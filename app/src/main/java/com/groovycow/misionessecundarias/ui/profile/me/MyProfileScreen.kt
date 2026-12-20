package com.groovycow.misionessecundarias.ui.profile.me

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
 * Pantalla "Mi perfil" (HU-006). Recarga el perfil cada vez que se entra a ella.
 *
 * @param onBack Acción al volver al menú.
 * @param onEditProfile Acción del botón "Editar Perfil".
 * @param onOpenHistory Acción del botón "Histórico de Misiones".
 * @param onOpenBackpack Acción del botón "MOCHILA".
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun MyProfileScreen(
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBackpack: () -> Unit,
    viewModel: MyProfileViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    MyProfileContent(
        state = state,
        onBack = onBack,
        onEditProfile = onEditProfile,
        onOpenHistory = onOpenHistory,
        onOpenBackpack = onOpenBackpack,
        onRetry = viewModel::retry,
    )
}

@Composable
private fun MyProfileContent(
    state: MyProfileUiState,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBackpack: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(containerColor = PixelColors.Night) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            MyProfileHeader(onBack)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                val profile = state.profile
                when {
                    profile != null ->
                        ProfileBody(
                            profile = profile,
                            progress = state.progress,
                            onEditProfile = onEditProfile,
                            onOpenHistory = onOpenHistory,
                            onOpenBackpack = onOpenBackpack,
                        )
                    state.error != null -> ProfileErrorPanel(error = state.error, onRetry = onRetry)
                    else -> ProfileLoadingPanel()
                }
            }
            PixelGround()
        }
    }
}
