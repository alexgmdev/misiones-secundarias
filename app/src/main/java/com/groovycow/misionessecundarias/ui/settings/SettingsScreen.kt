package com.groovycow.misionessecundarias.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.components.SignOutConfirmDialog
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onChangePassword: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenMyReports: () -> Unit = {},
    onAccountDeactivated: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
    deactivateViewModel: DeactivateAccountViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == SettingsEvent.SignedOut) onSignedOut()
        }
    }

    Scaffold(
        containerColor = SandBackground,
        topBar = {
            TopAppBar(
                title = { Text("Ajustes", color = ForestGreen, fontWeight = FontWeight.ExtraBold) },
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
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(3.dp, ForestGreen),
                colors = CardDefaults.cardColors(containerColor = CreamSurface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Seguridad",
                        color = ForestGreen,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Actualiza la contraseña de tu cuenta.",
                        color = BarkBrown,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onChangePassword,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = CreamSurface,
                            ),
                    ) {
                        Text("Cambiar contraseña", fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Consulta el estado de los reportes que enviaste.",
                        color = BarkBrown,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenMyReports,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = RiverTeal,
                                contentColor = CreamSurface,
                            ),
                    ) {
                        Text("Mis reportes", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(3.dp, Color(0xFFF2C94C)),
                colors = CardDefaults.cardColors(containerColor = CreamSurface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Ayuda",
                        color = ForestGreen,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Repasa cómo funcionan las misiones, las postulaciones y la convivencia.",
                        color = BarkBrown,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onOpenGuide,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = CreamSurface,
                            ),
                    ) {
                        Text("Ver guía de la app", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(3.dp, RiverTeal),
                colors = CardDefaults.cardColors(containerColor = CreamSurface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Privacidad",
                        color = ForestGreen,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Consulta cómo se tratan tu ubicación y tus datos personales.",
                        color = BarkBrown,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onOpenPrivacyPolicy,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = CreamSurface,
                            ),
                    ) {
                        Text("Políticas de Privacidad", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(3.dp, EarthOrange),
                colors = CardDefaults.cardColors(containerColor = CreamSurface),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Cuenta",
                        color = ForestGreen,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Cierra tu sesión para volver a la pantalla de ingreso.",
                        color = BarkBrown,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = viewModel::requestSignOut,
                        enabled = !state.isSigningOut,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = AlertCoral,
                                contentColor = CreamSurface,
                            ),
                    ) {
                        if (state.isSigningOut) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = CreamSurface,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Cerrar sesión", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    DeactivateAccountButton(onClick = deactivateViewModel::open, enabled = !state.isSigningOut)
                }
            }
        }
    }

    if (state.showConfirm || state.isSigningOut) {
        SignOutConfirmDialog(
            onConfirm = viewModel::signOut,
            onDismiss = viewModel::dismissConfirm,
            isLoading = state.isSigningOut,
        )
    }

    DeactivateAccountDialogHost(deactivateViewModel, onAccountDeactivated)

    state.error?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            containerColor = CreamSurface,
            title = { Text("No fue posible cerrar sesión", color = AlertCoral) },
            text = { Text(message, color = BarkBrown) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissError) {
                    Text("Aceptar", color = ForestGreen, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun DeactivateAccountButton(
    onClick: () -> Unit,
    enabled: Boolean,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, AlertCoral),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral),
    ) {
        Text("Eliminar / Desactivar cuenta", fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun DeactivateAccountDialogHost(
    viewModel: DeactivateAccountViewModel,
    onAccountDeactivated: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == DeactivateAccountEvent.Deactivated) onAccountDeactivated()
        }
    }
    if (state.isDialogVisible) {
        DeactivateAccountDialog(
            state = state,
            onPasswordChange = viewModel::onPasswordChange,
            onConfirm = viewModel::confirm,
            onDismiss = viewModel::dismiss,
        )
    }
}

private val ForestGreen = Color(0xFF214E34)
private val EarthOrange = Color(0xFFE58A3A)
private val SandBackground = Color(0xFFF7F3E8)
private val CreamSurface = Color(0xFFFFFCF3)
private val BarkBrown = Color(0xFF594A3C)
private val RiverTeal = Color(0xFF38A89D)
private val AlertCoral = Color(0xFFE85D3F)
