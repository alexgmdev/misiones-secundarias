package com.groovycow.misionessecundarias.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ModerationSanction
import com.groovycow.misionessecundarias.domain.model.ReceivedUserReport
import com.groovycow.misionessecundarias.domain.model.ReportedUserAudit
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportedUserDetailScreen(
    report: ModerationReport,
    onBack: () -> Unit,
    viewModel: ReportedUserDetailViewModel = koinViewModel(key = "reported-user-${report.id}") { parametersOf(report) },
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = UserAuditSand,
        topBar = {
            TopAppBar(
                title = { Text("Expediente de usuario", color = UserAuditForest, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = UserAuditForest)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = UserAuditSand),
            )
        },
    ) { padding ->
        when (val current = state) {
            ReportedUserDetailUiState.Loading ->
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = UserAuditForest)
                }

            ReportedUserDetailUiState.AccessDenied ->
                UserAuditMessage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    title = "Acceso restringido",
                    message = "Este expediente está disponible únicamente para moderadores autorizados.",
                    actionLabel = "Volver",
                    onAction = onBack,
                )

            is ReportedUserDetailUiState.Error ->
                UserAuditMessage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    title = "No se pudo cargar el expediente",
                    message =
                        if (current.error == com.groovycow.misionessecundarias.domain.model.ModerationError.NoConnection) {
                            "Revisa tu conexión e inténtalo de nuevo."
                        } else {
                            "Ocurrió un error al consultar las denuncias y sanciones."
                        },
                    actionLabel = "Reintentar",
                    onAction = viewModel::load,
                )

            is ReportedUserDetailUiState.Success -> {
                val audit = current.audit
                if (audit == null) {
                    UserAuditMessage(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        title = "Usuario no disponible",
                        message = "No se encontró el perfil asociado a este reporte.",
                        actionLabel = "Volver a reportes",
                        onAction = onBack,
                    )
                } else {
                    UserAuditContent(
                        audit = audit,
                        report = report,
                        onReportStatusChanged = viewModel::load,
                        onAccountSuspended = viewModel::load,
                        modifier = Modifier.fillMaxSize().padding(padding),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserAuditContent(
    audit: ReportedUserAudit,
    report: ModerationReport,
    onReportStatusChanged: () -> Unit,
    onAccountSuspended: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountSuspended = audit.sanctions.any { it.sanctionType == "Suspensión de cuenta" && it.status == "Activa" }
    val accountDeactivated = audit.sanctions.any { it.sanctionType == "Desactivación de cuenta" && it.status == "Activa" }
    val effectiveReport = if (accountSuspended || accountDeactivated) report.copy(status = "Resuelto") else report
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ReportedProfileCard(audit, report) }
        item { ReportStatusAction(effectiveReport, onStatusUpdated = onReportStatusChanged) }
        item {
            AuditCard {
                Text(
                    text = "Desestimar denuncia",
                    style = MaterialTheme.typography.titleMedium,
                    color = UserAuditForest,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(10.dp))
                DismissReportAction(
                    report = report,
                    onDismissed = onReportStatusChanged,
                )
            }
        }
        item {
            AuditCard {
                Text(
                    text = "Acción sobre la cuenta",
                    style = MaterialTheme.typography.titleMedium,
                    color = UserAuditForest,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(10.dp))
                if (!accountDeactivated) {
                    ReportedUserSuspensionAction(
                        report = report,
                        accountStatus = if (accountSuspended) "Suspendida" else "Activa",
                        onSuspended = onAccountSuspended,
                    )
                    Spacer(Modifier.height(16.dp))
                    ModeratorDeactivateAccountAction(
                        report = report,
                        nickname = audit.profile.nickname ?: audit.profile.fullName ?: "este usuario",
                        onDeactivated = onAccountSuspended,
                    )
                } else {
                    Text("Cuenta desactivada", color = UserAuditForest, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            SectionHeader(
                title = "Denuncias recibidas",
                subtitle = "${audit.reports.size} reportes asociados al perfil",
            )
        }
        if (audit.reports.isEmpty()) {
            item { EmptyAuditSection("No se encontraron denuncias asociadas a este perfil.") }
        } else {
            items(audit.reports, key = { it.id }) { receivedReport ->
                ReceivedReportCard(receivedReport)
            }
        }
        item {
            SectionHeader(
                title = "Historial de sanciones",
                subtitle = "${audit.sanctions.size} antecedentes registrados",
            )
        }
        if (audit.sanctions.isEmpty()) {
            item { EmptyAuditSection("No hay sanciones previas registradas.") }
        } else {
            items(audit.sanctions, key = { it.id }) { sanction ->
                SanctionCard(sanction)
            }
        }
    }
}

@Composable
private fun ReportedProfileCard(
    audit: ReportedUserAudit,
    report: ModerationReport,
) {
    AuditCard {
        Text("Perfil investigado", style = MaterialTheme.typography.titleMedium, color = UserAuditForest, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        Text(
            audit.profile.fullName ?: audit.profile.nickname ?: "Usuario",
            style = MaterialTheme.typography.titleLarge,
            color = UserAuditForest,
            fontWeight = FontWeight.Bold,
        )
        AuditField("Alias", audit.profile.nickname)
        AuditField("Descripción pública", audit.profile.description)
        AuditField("Miembro desde", audit.profile.createdAt?.take(10))
        AuditField(
            "Estado de la cuenta",
            when {
                audit.sanctions.any { it.sanctionType == "Desactivación de cuenta" && it.status == "Activa" } -> "Desactivada"
                audit.sanctions.any { it.sanctionType == "Suspensión de cuenta" && it.status == "Activa" } -> "Suspendida"
                else -> "Activa"
            },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Reporte investigado #${report.id.takeLast(8)}", style = MaterialTheme.typography.labelMedium, color = UserAuditBrown)
            Text(
                "${audit.reports.size} denuncias · ${audit.sanctions.size} sanciones",
                style = MaterialTheme.typography.labelMedium,
                color = UserAuditForest,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Se muestran únicamente datos públicos del perfil y registros de moderación.",
            style = MaterialTheme.typography.labelSmall,
            color = UserAuditBrown,
        )
    }
}

@Composable
private fun ReceivedReportCard(report: ReceivedUserReport) {
    AuditCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                report.reason,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = UserAuditForest,
                fontWeight = FontWeight.Bold,
            )
            Text(report.status, style = MaterialTheme.typography.labelSmall, color = UserAuditForest, fontWeight = FontWeight.Bold)
        }
        report.details?.takeIf(String::isNotBlank)?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = UserAuditBrown)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Prioridad ${report.priority}", style = MaterialTheme.typography.labelSmall, color = UserAuditBrown)
            Text(
                report.createdAt?.take(16)?.replace('T', ' ') ?: "Fecha no disponible",
                style = MaterialTheme.typography.labelSmall,
                color = UserAuditBrown,
            )
        }
    }
}

@Composable
private fun SanctionCard(sanction: ModerationSanction) {
    AuditCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                sanction.sanctionType,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = UserAuditForest,
                fontWeight = FontWeight.Bold,
            )
            Text(sanction.status, style = MaterialTheme.typography.labelSmall, color = UserAuditForest, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(sanction.reason, style = MaterialTheme.typography.bodyMedium, color = UserAuditBrown)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Registrada · ${sanction.createdAt.take(16).replace('T', ' ')}",
                style = MaterialTheme.typography.labelSmall,
                color = UserAuditBrown,
            )
            sanction.endsAt?.let {
                Text("Hasta · ${it.take(16).replace('T', ' ')}", style = MaterialTheme.typography.labelSmall, color = UserAuditBrown)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = UserAuditForest, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = UserAuditBrown)
    }
}

@Composable
private fun EmptyAuditSection(message: String) {
    AuditCard {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = UserAuditBrown)
    }
}

@Composable
private fun AuditField(
    label: String,
    value: String?,
) {
    value?.takeIf(String::isNotBlank)?.let {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = UserAuditBrown, fontWeight = FontWeight.Bold)
            Text(it, style = MaterialTheme.typography.bodyMedium, color = UserAuditForest)
        }
    }
}

@Composable
private fun AuditCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = UserAuditCream)) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun UserAuditMessage(
    modifier: Modifier,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = UserAuditForest,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = UserAuditBrown, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = UserAuditForest)) {
            if (actionLabel == "Reintentar") {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                Text(" ")
            }
            Text(actionLabel)
        }
    }
}

private val UserAuditForest = Color(0xFF214E34)
private val UserAuditSand = Color(0xFFF7F3E8)
private val UserAuditCream = Color(0xFFFFFCF3)
private val UserAuditBrown = Color(0xFF594A3C)
