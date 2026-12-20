package com.groovycow.misionessecundarias.ui.safety

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import com.groovycow.misionessecundarias.ui.theme.pixelBlock
import org.koin.androidx.compose.koinViewModel

/**
 * Botón "SOS" pixel (bloque Redstone de 76 dp) con confirmación de un toque y reintento (HU-073).
 *
 * Mostrarlo solo mientras la misión está `En progreso`. Antes de enviar pide el permiso de ubicación si falta, pero
 * nunca bloquea: si se niega, la alerta se envía sin coordenadas.
 *
 * @param missionId Misión en la que se activa la alerta.
 */
@Composable
fun PanicButton(
    missionId: String,
    modifier: Modifier = Modifier,
    viewModel: PanicViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.confirm() }

    Box(
        modifier =
            modifier
                .padding(bottom = 5.dp)
                .size(76.dp)
                .pixelBlock(PixelColors.Redstone)
                .clearAndSetSemantics {
                    contentDescription = "Botón de pánico: enviar alerta de emergencia"
                    role = Role.Button
                    onClick {
                        viewModel.request(missionId)
                        true
                    }
                }
                .clickable(role = Role.Button) { viewModel.request(missionId) },
        contentAlignment = Alignment.Center,
    ) {
        Text("SOS", style = PixelTitleStyle.copy(fontSize = 14.sp), color = PixelColors.OnRedstone)
    }

    if (state.showConfirm || state.isSending) {
        PanicConfirmDialog(
            isSending = state.isSending,
            onDismiss = viewModel::dismiss,
            onConfirm = {
                val granted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
                if (granted) viewModel.confirm() else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            },
        )
    }

    state.message?.let { message ->
        PanicResultDialog(
            message = message,
            isError = state.isError,
            canRetry = state.canRetry,
            onRetry = viewModel::retry,
            onDismiss = viewModel::dismissMessage,
        )
    }
}
