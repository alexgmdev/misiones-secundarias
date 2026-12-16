package com.groovycow.misionessecundarias.ui.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.ui.admin.AdminMenuViewModel
import com.groovycow.misionessecundarias.ui.admin.AdminPanelScreen
import com.groovycow.misionessecundarias.ui.admin.PublicationMetricsScreen
import com.groovycow.misionessecundarias.ui.applications.MyApplicationsScreen
import com.groovycow.misionessecundarias.ui.auth.AccountAppealScreen
import com.groovycow.misionessecundarias.ui.auth.SessionViewModel
import com.groovycow.misionessecundarias.ui.auth.StartDestination
import com.groovycow.misionessecundarias.ui.auth.WelcomeScreen
import com.groovycow.misionessecundarias.ui.auth.login.LoginScreen
import com.groovycow.misionessecundarias.ui.auth.recovery.RequestCodeScreen
import com.groovycow.misionessecundarias.ui.auth.recovery.ResetPasswordScreen
import com.groovycow.misionessecundarias.ui.auth.register.RegisterScreen
import com.groovycow.misionessecundarias.ui.components.FramedAvatar
import com.groovycow.misionessecundarias.ui.components.framedContentSize
import com.groovycow.misionessecundarias.ui.missions.MissionDetailRoute
import com.groovycow.misionessecundarias.ui.missions.MissionForumScreen
import com.groovycow.misionessecundarias.ui.missions.MissionListScreen
import com.groovycow.misionessecundarias.ui.missions.PostulantesScreen
import com.groovycow.misionessecundarias.ui.missions.create.CreateMissionScreen
import com.groovycow.misionessecundarias.ui.missions.edit.EditMissionScreen
import com.groovycow.misionessecundarias.ui.missions.live.LiveMissionPanelScreen
import com.groovycow.misionessecundarias.ui.moderation.AccountAppealsScreen
import com.groovycow.misionessecundarias.ui.moderation.ModerationReportsScreen
import com.groovycow.misionessecundarias.ui.moderation.ModeratorPermissionsScreen
import com.groovycow.misionessecundarias.ui.moderation.ReportedMissionDetailScreen
import com.groovycow.misionessecundarias.ui.moderation.ReportedUserDetailScreen
import com.groovycow.misionessecundarias.ui.notifications.NotificationsScreen
import com.groovycow.misionessecundarias.ui.notifications.NotificationsUiState
import com.groovycow.misionessecundarias.ui.notifications.NotificationsViewModel
import com.groovycow.misionessecundarias.ui.profile.ProfileSummaryViewModel
import com.groovycow.misionessecundarias.ui.profile.components.ProfileAvatar
import com.groovycow.misionessecundarias.ui.profile.publicprofile.PublicProfileSheet
import com.groovycow.misionessecundarias.ui.profile.setup.InitialProfileScreen
import com.groovycow.misionessecundarias.ui.reports.MyReportsScreen
import com.groovycow.misionessecundarias.ui.settings.ChangePasswordScreen
import com.groovycow.misionessecundarias.ui.settings.CommunityRulesScreen
import com.groovycow.misionessecundarias.ui.settings.SettingsScreen
import com.groovycow.misionessecundarias.ui.support.SupportInboxScreen
import org.koin.androidx.compose.koinViewModel

/** Destinos de la navegación manual de la aplicación. */
sealed interface AppDestination {
    /** Portada para elegir entre iniciar sesión y crear una cuenta. */
    data object Welcome : AppDestination

    /** Inicio de sesión (HU-002). */
    data object Login : AppDestination

    /** Registro de cuenta (HU-001). */
    data object Register : AppDestination

    /** Solicitud del código de recuperación de contraseña (HU-003). */
    data object RequestCode : AppDestination

    /**
     * Ingreso del código y nueva contraseña (HU-004).
     *
     * @property email Correo al que se envió el código.
     */
    data class ResetPassword(val email: String) : AppDestination

    /** Configuración inicial de perfil obligatoria, "Crea tu perfil" (HU-005). */
    data object InitialProfile : AppDestination

    /** Transitorio tras iniciar sesión: consulta si el perfil está completo (gate, D10). */
    data object CheckingProfile : AppDestination

    /** Acceso limitado para presentar apelación por suspensión de cuenta. */
    data object AccountAppeal : AppDestination

    /** Menú principal (`menu-principal`). */
    data object MainMenu : AppDestination

    /** Bandeja de notificaciones personales. */
    data object Notifications : AppDestination

    /** Lista de misiones. */
    data object MissionList : AppDestination

    /** Formulario para crear un borrador de misión (HU-016). */
    data object PublishMission : AppDestination

    /** Detalle de la misión seleccionada. */
    data object MissionDetail : AppDestination

    data object MissionForum : AppDestination

    /** Edición de una misión seleccionada por su publicador. */
    data object EditMission : AppDestination

    /** Misiones creadas por el usuario, alcanzable desde el estado de las misiones. */
    data object MyMissions : AppDestination

    /** Gestión de postulantes de la misión seleccionada (HU-041, HU-044 y HU-045). */
    data object MissionApplicants : AppDestination

    /** Panel de ejecución en vivo con avatares de los solucionadores (HU-051). */
    data object LiveMissionPanel : AppDestination

    /** Postulaciones del usuario. */
    data object MyApplications : AppDestination

    /** Ajustes de la aplicación y cierre de sesión. */
    data object Settings : AppDestination

    /** Cambio de contraseña con la sesión activa, abierto desde Ajustes → Seguridad (HU-010). */
    data object ChangePassword : AppDestination

    /** Normas comunitarias estáticas, abiertas desde Ajustes (HU-121). */
    data object CommunityRules : AppDestination

    /** Permisos del rol de moderador (HU-120). */
    data object ModeratorPermissions : AppDestination

    data object SupportInbox : AppDestination

    /** Seguimiento de los reportes enviados por el usuario (HU-103). */
    data object MyReports : AppDestination

    /** Panel Administrativo exclusivo para moderadores y administradores. */
    data object AdminPanel : AppDestination

    /** Métricas agregadas de publicaciones y reportes. */
    data object PublicationMetrics : AppDestination

    /** Cola de Reportes de Moderación (HU - Moderación y Seguridad). */
    data object ModerationReports : AppDestination

    data object AccountAppeals : AppDestination

    /** Contexto de una misión denunciada para auditoría. */
    data class ReportedMissionDetail(val report: ModerationReport) : AppDestination

    /** Expediente de un usuario denunciado para auditoría. */
    data class ReportedUserDetail(val report: ModerationReport) : AppDestination

    /**
     * Pantalla de funcionalidad aún no implementada.
     *
     * @property menuDestination Opción del menú que la originó.
     */
    data class Placeholder(val menuDestination: MainMenuDestination) : AppDestination
}

/**
 * Raíz de la navegación: espera a conocer la sesión guardada, fija el destino inicial una sola vez
 * (Welcome sin sesión, MainMenu con sesión) y luego enruta entre destinos.
 */
@Composable
fun AppNavigation() {
    val sessionViewModel: SessionViewModel = koinViewModel()
    val startDestination by sessionViewModel.startDestination.collectAsState()
    val isLoggedIn by sessionViewModel.isLoggedIn.collectAsState()
    val isAccountSuspended by sessionViewModel.isAccountSuspended.collectAsState()
    val isSessionResolved by sessionViewModel.isSessionResolved.collectAsState()
    val accountDeactivatedNotice by sessionViewModel.accountDeactivatedNotice.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val selectedMissionState = remember { mutableStateOf<Mission?>(null) }
    var selectedMission by selectedMissionState
    val detailOriginState = remember { mutableStateOf<AppDestination>(AppDestination.MissionList) }
    var detailOrigin by detailOriginState
    val destinationState = remember { mutableStateOf<AppDestination?>(null) }
    var destination by destinationState
    val loginNoticeState = remember { mutableStateOf<String?>(null) }
    var loginNotice by loginNoticeState

    LaunchedEffect(startDestination) {
        destination = resolveInitialDestination(destination, startDestination)
    }

    DisposableEffect(lifecycleOwner, isLoggedIn) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && isLoggedIn) sessionViewModel.refreshAccountAccess()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isLoggedIn, isAccountSuspended, destination) {
        val needsAppeal = isLoggedIn && isAccountSuspended && destination != AppDestination.AccountAppeal
        val resolvedSuspension = isLoggedIn && !isAccountSuspended && destination == AppDestination.AccountAppeal
        if (needsAppeal) {
            destination = AppDestination.AccountAppeal
        } else if (resolvedSuspension) {
            destination = AppDestination.CheckingProfile
        }
    }

    SessionRedirectEffect(isSessionResolved, isLoggedIn, destination) { expiredDestination ->
        selectedMission = null
        loginNotice =
            if (expiredDestination == AppDestination.Settings) {
                SIGNED_OUT_NOTICE
            } else {
                SESSION_REQUIRED_NOTICE
            }
        destination = AppDestination.Welcome
    }

    AccountDeactivatedEffect(accountDeactivatedNotice) {
        selectedMission = null
        loginNotice = ACCOUNT_DEACTIVATED_NOTICE
        destination = AppDestination.Login
        sessionViewModel.consumeAccountDeactivatedNotice()
    }

    val currentDestination = destination
    if (currentDestination == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    BackHandler(enabled = currentDestination == AppDestination.Login || currentDestination == AppDestination.Register) {
        destination = AppDestination.Welcome
    }
    BackHandler(enabled = currentDestination == AppDestination.ChangePassword || currentDestination == AppDestination.MyReports) {
        destination = AppDestination.Settings
    }
    BackHandler(enabled = currentDestination == AppDestination.SupportInbox) {
        destination = AppDestination.Settings
    }
    BackHandler(
        enabled = currentDestination is AppDestination.ReportedMissionDetail || currentDestination is AppDestination.ReportedUserDetail,
    ) {
        destination = AppDestination.ModerationReports
    }
    BackHandler(enabled = currentDestination == AppDestination.AccountAppeals) {
        destination = AppDestination.AdminPanel
    }
    BackHandler(enabled = currentDestination == AppDestination.PublicationMetrics) {
        destination = AppDestination.AdminPanel
    }
    BackHandler(enabled = currentDestination == AppDestination.MissionForum) {
        destination = AppDestination.MissionDetail
    }
    BackHandler(enabled = currentDestination == AppDestination.EditMission) {
        destination = AppDestination.MissionDetail
    }
    BackHandler(enabled = currentDestination == AppDestination.RequestCode) {
        destination = AppDestination.Login
    }
    BackHandler(enabled = currentDestination == AppDestination.AccountAppeal) { }
    BackHandler(enabled = currentDestination == AppDestination.Notifications) {
        destination = AppDestination.MainMenu
    }

    AppNavigationDestinationHost(
        currentDestination = currentDestination,
        sessionViewModel = sessionViewModel,
        selectedMissionState = selectedMissionState,
        detailOriginState = detailOriginState,
        destinationState = destinationState,
        loginNoticeState = loginNoticeState,
    )
}

@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod")
private fun AppNavigationDestinationHost(
    currentDestination: AppDestination,
    sessionViewModel: SessionViewModel,
    selectedMissionState: MutableState<Mission?>,
    detailOriginState: MutableState<AppDestination>,
    destinationState: MutableState<AppDestination?>,
    loginNoticeState: MutableState<String?>,
) {
    var selectedMission by selectedMissionState
    var detailOrigin by detailOriginState
    var destination by destinationState
    var loginNotice by loginNoticeState
    var publicProfileUserId by remember { mutableStateOf<String?>(null) }
    val signOutToLogin = {
        sessionViewModel.updateLoginState(false)
        loginNotice = SIGNED_OUT_NOTICE
        destination = AppDestination.Login
    }

    when (currentDestination) {
        AppDestination.Welcome -> {
            WelcomeScreen(
                onLogin = {
                    loginNotice = null
                    destination = AppDestination.Login
                },
                onRegister = { destination = AppDestination.Register },
                notice = loginNotice,
                onNoticeDismissed = { loginNotice = null },
            )
        }

        AppDestination.Login -> {
            LoginDestination(
                sessionViewModel = sessionViewModel,
                onNavigate = { destination = it },
                onForgotPassword = {
                    loginNotice = null
                    destination = AppDestination.RequestCode
                },
                notice = loginNotice,
                onNoticeDismissed = { loginNotice = null },
            )
        }

        AppDestination.RequestCode -> {
            RequestCodeScreen(
                onCodeSent = { email -> destination = AppDestination.ResetPassword(email) },
                onBack = { destination = AppDestination.Login },
            )
        }

        is AppDestination.ResetPassword -> {
            ResetPasswordDestination(
                email = currentDestination.email,
                onPasswordChanged = {
                    loginNotice = PASSWORD_CHANGED_NOTICE
                    destination = AppDestination.Login
                },
                onBack = { destination = AppDestination.RequestCode },
            )
        }

        AppDestination.Register -> {
            RegisterScreen(
                onRegistered = {
                    sessionViewModel.updateLoginState(true)
                    destination = AppDestination.InitialProfile
                },
                onBack = { destination = AppDestination.Welcome },
            )
        }

        AppDestination.CheckingProfile -> {
            LaunchedEffect(Unit) {
                sessionViewModel.checkAccountAccess { suspended ->
                    if (suspended) {
                        destination = AppDestination.AccountAppeal
                    } else {
                        sessionViewModel.checkProfileGate { isComplete ->
                            destination = if (isComplete) AppDestination.MainMenu else AppDestination.InitialProfile
                        }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        AppDestination.AccountAppeal -> AccountAppealScreen(onSignedOut = { signOutToLogin() })

        AppDestination.InitialProfile -> {
            InitialProfileScreen(
                // Punto único de navegación tras guardar el perfil inicial.
                onProfileCompleted = { destination = ProfileFlowDestination.Onboarding(fromSettings = false) },
            )
        }

        is ProfileFlowDestination -> {
            ProfileFlowRoute(
                destination = currentDestination,
                onBack = { destination = AppDestination.MainMenu },
                onEditProfile = { destination = ProfileFlowDestination.EditProfile },
                onOpenHistory = { destination = ProfileFlowDestination.MissionHistory },
                onOpenBackpack = { destination = ProfileFlowDestination.Backpack(fromProfile = true) },
                onBackpackBack = { fromProfile ->
                    destination = if (fromProfile) ProfileFlowDestination.MyProfile else AppDestination.MainMenu
                },
                onProfileEdited = { destination = ProfileFlowDestination.MyProfile },
                onHistoryBack = { destination = ProfileFlowDestination.MyProfile },
                onOnboardingFinished = { fromSettings ->
                    destination = if (fromSettings) AppDestination.Settings else AppDestination.MainMenu
                },
            )
        }

        AppDestination.MainMenu ->
            MainMenuDestinationScreen(
                onNavigate = { menuDestination -> destination = menuDestination.toAppDestination() },
                onOpenNotifications = { destination = AppDestination.Notifications },
            )

        AppDestination.Notifications -> NotificationsScreen(onBack = { destination = AppDestination.MainMenu })

        AppDestination.MissionList, AppDestination.MyMissions -> {
            val startWithMine = destination == AppDestination.MyMissions
            val origin = if (startWithMine) AppDestination.MyMissions else AppDestination.MissionList
            MissionListScreen(
                onMissionClick = { mission ->
                    selectedMission = mission
                    detailOrigin = origin
                    destination = AppDestination.MissionDetail
                },
                onMyApplicationsClick = { destination = AppDestination.MyApplications },
                onBack = { destination = if (startWithMine) AppDestination.MyApplications else AppDestination.MainMenu },
                onPublishClick = { destination = AppDestination.PublishMission },
                startWithMyMissions = startWithMine,
            )
        }

        AppDestination.PublishMission -> {
            CreateMissionScreen(
                onBack = { destination = AppDestination.MainMenu },
                onDraftSaved = { destination = AppDestination.MainMenu },
            )
        }

        AppDestination.MissionDetail -> {
            MissionDetailDestination(
                mission = selectedMission,
                onMissingMission = { destination = AppDestination.MissionList },
                onBack = {
                    selectedMission = null
                    destination = detailOrigin
                },
                onManageApplicants = { destination = AppDestination.MissionApplicants },
                onEditMission = { destination = AppDestination.EditMission },
                onPublisherClick = { publisherId -> publicProfileUserId = publisherId },
                onMissionPublished = { published -> selectedMission = published },
                onOpenForum = { destination = AppDestination.MissionForum },
            )
        }

        AppDestination.MissionForum ->
            MissionForumDestination(
                selectedMission?.id,
                selectedMission?.title,
                destinationState,
            )
        AppDestination.EditMission ->
            EditMissionDestination(
                mission = selectedMission,
                onBack = { destination = AppDestination.MissionDetail },
                onMissingMission = { destination = AppDestination.MissionList },
                onSaved = { updatedMission ->
                    selectedMission = updatedMission
                    destination = AppDestination.MissionDetail
                },
            )

        AppDestination.MissionApplicants -> {
            MissionApplicantsDestination(
                mission = selectedMission,
                onNavigate = { destination = it },
                onMissionStarted = { started ->
                    selectedMission = started
                    destination = AppDestination.LiveMissionPanel
                },
                onMissionCancelled = { cancelled ->
                    selectedMission = cancelled
                    destination = AppDestination.MyMissions
                },
            )
        }
        AppDestination.LiveMissionPanel -> {
            val mission = selectedMission
            if (mission == null) {
                destination = AppDestination.MissionList
            } else {
                LiveMissionPanelScreen(
                    missionId = mission.id,
                    missionTitle = mission.title,
                    missionInProgress = mission.status == "En progreso",
                    onBack = { destination = AppDestination.MissionApplicants },
                    onMissionCompleted = { completed ->
                        selectedMission = completed
                        destination = AppDestination.MissionApplicants
                    },
                )
            }
        }

        AppDestination.MyApplications -> {
            val localContext = LocalContext.current
            MyApplicationsScreen(
                onBack = { destination = AppDestination.MainMenu },
                onExploreMissions = { destination = AppDestination.MissionList },
                onMyMissions = { destination = AppDestination.MyMissions },
                onLeftMission = { notice ->
                    Toast.makeText(localContext, notice, Toast.LENGTH_LONG).show()
                    destination = AppDestination.MainMenu
                },
            )
        }

        AppDestination.Settings -> {
            SettingsScreen(
                onBack = { destination = AppDestination.MainMenu },
                onChangePassword = { destination = AppDestination.ChangePassword },
                onOpenCommunityRules = { destination = AppDestination.CommunityRules },
                onOpenMyReports = { destination = AppDestination.MyReports },
                onOpenSupportInbox = { destination = AppDestination.SupportInbox },
                onOpenGuide = { destination = ProfileFlowDestination.Onboarding(fromSettings = true) },
                onSignedOut = {
                    sessionViewModel.updateLoginState(false)
                    loginNotice = SIGNED_OUT_NOTICE
                    destination = AppDestination.Welcome
                },
                onAccountDeactivated = {
                    sessionViewModel.updateLoginState(false)
                    loginNotice = ACCOUNT_DEACTIVATED_SELF_NOTICE
                    destination = AppDestination.Welcome
                },
            )
        }

        AppDestination.SupportInbox -> {
            SupportInboxScreen(onBack = { destination = AppDestination.Settings })
        }

        AppDestination.MyReports -> {
            MyReportsScreen(onBack = { destination = AppDestination.Settings })
        }

        AppDestination.ChangePassword -> {
            ChangePasswordScreen(onBack = { destination = AppDestination.Settings })
        }

        AppDestination.CommunityRules -> {
            CommunityRulesScreen(onBack = { destination = AppDestination.Settings })
        }

        AppDestination.AdminPanel -> {
            AdminPanelScreen(
                onBack = { destination = AppDestination.MainMenu },
                onOpenReports = { destination = AppDestination.ModerationReports },
                onNavigateToReport = { report ->
                    destination =
                        when {
                            report.targetType.equals("Usuario", ignoreCase = true) -> AppDestination.ReportedUserDetail(report)
                            else -> AppDestination.ReportedMissionDetail(report)
                        }
                },
                onSignedOut = { signOutToLogin() },
                onOpenPublicationMetrics = { destination = AppDestination.PublicationMetrics },
                onOpenAppeals = { destination = AppDestination.AccountAppeals },
                onOpenPermissions = { destination = AppDestination.ModeratorPermissions },
            )
        }

        AppDestination.ModeratorPermissions -> {
            ModeratorPermissionsScreen(onBack = { destination = AppDestination.AdminPanel })
        }

        AppDestination.AccountAppeals -> {
            AccountAppealsScreen(onBack = { destination = AppDestination.AdminPanel })
        }

        AppDestination.PublicationMetrics -> {
            PublicationMetricsScreen(onBack = { destination = AppDestination.AdminPanel })
        }

        AppDestination.ModerationReports -> {
            ModerationReportsScreen(
                onBack = { destination = AppDestination.MainMenu },
                onOpenReport = { report ->
                    destination =
                        when {
                            report.targetType.equals("Misión", ignoreCase = true) -> AppDestination.ReportedMissionDetail(report)
                            report.targetType.equals("Usuario", ignoreCase = true) -> AppDestination.ReportedUserDetail(report)
                            else -> AppDestination.ModerationReports
                        }
                },
            )
        }

        is AppDestination.ReportedMissionDetail -> {
            ReportedMissionDetailScreen(
                report = currentDestination.report,
                onBack = { destination = AppDestination.ModerationReports },
            )
        }

        is AppDestination.ReportedUserDetail -> {
            ReportedUserDetailScreen(
                report = currentDestination.report,
                onBack = { destination = AppDestination.ModerationReports },
            )
        }

        is AppDestination.Placeholder -> {
            FeaturePlaceholderScreen(
                title = currentDestination.menuDestination.title,
                onBack = { destination = AppDestination.MainMenu },
            )
        }
    }

    // Ficha pública de otro usuario (HU-007), superpuesta sobre la pantalla de origen.
    publicProfileUserId?.let { userId ->
        PublicProfileSheet(userId = userId, onDismiss = { publicProfileUserId = null })
    }
}

/**
 * Cuenta desactivada detectada al iniciar, al volver a la app o tras el login (HU-012): Login con aviso, nunca la apelación.
 * Se declara después de [SessionRedirectEffect] para que su destino prevalezca sobre la redirección a Welcome.
 */
@Composable
private fun AccountDeactivatedEffect(
    notice: Boolean,
    onDeactivated: () -> Unit,
) {
    LaunchedEffect(notice) { if (notice) onDeactivated() }
}

@Composable
private fun MissionApplicantsDestination(
    mission: Mission?,
    onNavigate: (AppDestination) -> Unit,
    onMissionStarted: (Mission) -> Unit,
    onMissionCancelled: (Mission) -> Unit,
) {
    if (mission == null) {
        onNavigate(AppDestination.MissionList)
    } else {
        PostulantesScreen(
            missionId = mission.id,
            missionTitle = mission.title,
            onBack = { onNavigate(AppDestination.MissionDetail) },
            missionStatus = mission.status,
            maxParticipants = mission.maxParticipants,
            onOpenLivePanel = { onNavigate(AppDestination.LiveMissionPanel) },
            onMissionStarted = onMissionStarted,
            onMissionCancelled = onMissionCancelled,
        )
    }
}

@Composable
private fun SessionRedirectEffect(
    isSessionResolved: Boolean,
    isLoggedIn: Boolean,
    destination: AppDestination?,
    onSessionExpired: (AppDestination?) -> Unit,
) {
    LaunchedEffect(isSessionResolved, isLoggedIn, destination) {
        if (shouldRedirectToWelcome(isSessionResolved, isLoggedIn, destination)) {
            onSessionExpired(destination)
        }
    }
}

@Composable
private fun LoginDestination(
    sessionViewModel: SessionViewModel,
    onNavigate: (AppDestination) -> Unit,
    onForgotPassword: () -> Unit,
    notice: String?,
    onNoticeDismissed: () -> Unit,
) {
    LoginScreen(
        onSignedIn = {
            sessionViewModel.updateLoginState(true)
            onNavigate(AppDestination.CheckingProfile)
        },
        onRegister = { onNavigate(AppDestination.Register) },
        onForgotPassword = onForgotPassword,
        notice = notice,
        onNoticeDismissed = onNoticeDismissed,
    )
}

@Composable
private fun ResetPasswordDestination(
    email: String,
    onPasswordChanged: () -> Unit,
    onBack: () -> Unit,
) {
    ResetPasswordScreen(
        email = email,
        onPasswordChanged = onPasswordChanged,
        onBack = onBack,
    )
}

@Composable
private fun MainMenuDestinationScreen(
    onNavigate: (MainMenuDestination) -> Unit,
    onOpenNotifications: () -> Unit,
) {
    val profileSummaryViewModel: ProfileSummaryViewModel = koinViewModel()
    val summary by profileSummaryViewModel.uiState.collectAsState()
    val adminMenuViewModel: AdminMenuViewModel = koinViewModel()
    val canShowAdminPanel by adminMenuViewModel.canShowAdminPanel.collectAsState()
    val notificationsViewModel: NotificationsViewModel = koinViewModel()
    val notificationsState by notificationsViewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { profileSummaryViewModel.refresh() }
    LaunchedEffect(adminMenuViewModel) { adminMenuViewModel.refreshAccess() }
    LaunchedEffect(notificationsViewModel) { notificationsViewModel.load() }
    DisposableEffect(adminMenuViewModel) {
        onDispose(adminMenuViewModel::hideAdminPanelEntry)
    }
    MainMenuScreen(
        onNavigate = onNavigate,
        onOpenNotifications = onOpenNotifications,
        unreadNotifications =
            (notificationsState as? NotificationsUiState.Success)
                ?.notifications
                ?.count { it.readAt == null }
                ?: 0,
        username = summary.nickname,
        showAdminPanel = canShowAdminPanel,
        progress = summary.progress,
        onXpAnimationFinished = profileSummaryViewModel::markXpSeen,
        avatar =
            summary.avatarId?.let { avatarId ->
                {
                    FramedAvatar(frame = summary.progress.equippedFrame, size = 148.dp) {
                        ProfileAvatar(avatar = avatarId, size = framedContentSize(summary.progress.equippedFrame, 148.dp))
                    }
                }
            },
    )
}

/** Mensaje mostrado en el login tras restablecer la contraseña. */
private const val PASSWORD_CHANGED_NOTICE = "Contraseña actualizada. Inicia sesión con tu nueva contraseña"
private const val SESSION_REQUIRED_NOTICE = "Debes iniciar sesión para ingresar a la aplicación"
private const val SIGNED_OUT_NOTICE = "Sesión cerrada correctamente"
private const val ACCOUNT_DEACTIVATED_NOTICE = "Esta cuenta está desactivada"
private const val ACCOUNT_DEACTIVATED_SELF_NOTICE = "Tu cuenta fue desactivada"

private fun resolveInitialDestination(
    current: AppDestination?,
    startDestination: StartDestination,
): AppDestination? = current ?: startDestination.toAppDestination()

private fun shouldRedirectToWelcome(
    isSessionResolved: Boolean,
    isLoggedIn: Boolean,
    destination: AppDestination?,
): Boolean {
    if (!isSessionResolved || isLoggedIn) return false
    return when (destination) {
        null,
        AppDestination.Welcome,
        AppDestination.Login,
        AppDestination.Register,
        AppDestination.RequestCode,
        is AppDestination.ResetPassword,
        -> false

        else -> true
    }
}

/** Traduce el destino inicial resuelto por [SessionViewModel] (`null` mientras carga la sesión). */
private fun StartDestination.toAppDestination(): AppDestination? =
    when (this) {
        StartDestination.LOADING -> null
        StartDestination.LOGIN -> AppDestination.Welcome
        StartDestination.MAIN_MENU -> AppDestination.MainMenu
        StartDestination.PROFILE_SETUP -> AppDestination.InitialProfile
        StartDestination.ACCOUNT_APPEAL -> AppDestination.AccountAppeal
    }

/** Traduce una opción del menú principal al destino de navegación correspondiente. */
private fun MainMenuDestination.toAppDestination(): AppDestination =
    when (this) {
        MainMenuDestination.SEARCH_MISSIONS -> AppDestination.MissionList
        MainMenuDestination.PUBLISH_MISSION -> AppDestination.PublishMission
        MainMenuDestination.MY_APPLICATIONS -> AppDestination.MyApplications
        MainMenuDestination.SETTINGS -> AppDestination.Settings
        MainMenuDestination.PROFILE -> ProfileFlowDestination.MyProfile
        MainMenuDestination.AVATAR -> ProfileFlowDestination.EditProfile
        MainMenuDestination.HISTORY -> ProfileFlowDestination.MissionHistory
        MainMenuDestination.COLLECTIONS -> ProfileFlowDestination.Backpack(fromProfile = false)
        MainMenuDestination.ADMIN_PANEL -> AppDestination.AdminPanel
        else -> AppDestination.Placeholder(this)
    }

/**
 * Detalle de misión; si no hay misión seleccionada invoca [onMissingMission] para volver a la lista.
 *
 * @param mission Misión seleccionada, o `null` si no hay ninguna.
 * @param onMissingMission Acción cuando no hay misión seleccionada.
 * @param onBack Acción al volver desde el detalle.
 */
@Composable
private fun MissionDetailDestination(
    mission: Mission?,
    onMissingMission: () -> Unit,
    onBack: () -> Unit,
    onManageApplicants: () -> Unit,
    onEditMission: () -> Unit,
    onPublisherClick: (String) -> Unit,
    onMissionPublished: (Mission) -> Unit,
    onOpenForum: () -> Unit,
) {
    if (mission == null) {
        onMissingMission()
        return
    }
    MissionDetailRoute(
        missionId = mission.id,
        publisherId = mission.publisherId,
        missionLocationWkt = mission.location,
        missionTitle = mission.title,
        missionDescription = mission.description,
        missionDateTime = mission.dateTime,
        maxParticipants = mission.maxParticipants,
        missionCapacityPolicy = mission.capacityPolicy,
        modality = mission.modality,
        category = mission.category,
        requirements = mission.requirements,
        missionReward = mission.reward,
        missionStatus = mission.status,
        missionMeetingPoint = mission.meetingPoint,
        publisherName = mission.publisherProfile?.fullName ?: "Usuario Desconocido",
        approximateZone = "Barrio San Fernando, Cali",
        onBack = onBack,
        onManageApplicants = onManageApplicants,
        onEditMission = onEditMission,
        onPublisherClick = { onPublisherClick(mission.publisherId) },
        onMissionPublished = onMissionPublished,
        onOpenForum = onOpenForum,
    )
}

@Composable
private fun EditMissionDestination(
    mission: Mission?,
    onBack: () -> Unit,
    onMissingMission: () -> Unit,
    onSaved: (Mission) -> Unit,
) {
    if (mission == null) {
        onMissingMission()
        return
    }
    EditMissionScreen(
        mission = mission,
        onBack = onBack,
        onSaved = onSaved,
    )
}

@Composable
private fun MissionForumDestination(
    missionId: String?,
    missionTitle: String?,
    destinationState: MutableState<AppDestination?>,
) {
    if (missionId == null || missionTitle == null) {
        destinationState.value = AppDestination.MissionList
    } else {
        MissionForumScreen(
            missionId = missionId,
            missionTitle = missionTitle,
            onBack = { destinationState.value = AppDestination.MissionDetail },
        )
    }
}
