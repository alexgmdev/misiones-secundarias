package com.groovycow.misionessecundarias.di

import com.groovycow.misionessecundarias.data.repository.AccountAccessRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.AdminRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.AppealRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ApplicationRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ArrivalConfirmationRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ChecklistRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ExactMissionLocationRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.LogbookRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionCompletionVerificationRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionForumProposalRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionForumReplyRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionForumRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.MissionStrikeRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ModerationRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.OfflineMissionCatalogImpl
import com.groovycow.misionessecundarias.data.repository.PauseRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.RatingRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.UserNotificationRepositoryImpl
import com.groovycow.misionessecundarias.domain.model.ModerationReport
import com.groovycow.misionessecundarias.domain.model.ReportTarget
import com.groovycow.misionessecundarias.domain.repository.AccountAccessRepository
import com.groovycow.misionessecundarias.domain.repository.AdminRepository
import com.groovycow.misionessecundarias.domain.repository.AppealRepository
import com.groovycow.misionessecundarias.domain.repository.ApplicationRepository
import com.groovycow.misionessecundarias.domain.repository.ArrivalConfirmationRepository
import com.groovycow.misionessecundarias.domain.repository.ChecklistRepository
import com.groovycow.misionessecundarias.domain.repository.ExactMissionLocationRepository
import com.groovycow.misionessecundarias.domain.repository.LogbookRepository
import com.groovycow.misionessecundarias.domain.repository.MissionCompletionVerificationRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumProposalRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumReplyRepository
import com.groovycow.misionessecundarias.domain.repository.MissionForumRepository
import com.groovycow.misionessecundarias.domain.repository.MissionRepository
import com.groovycow.misionessecundarias.domain.repository.MissionStrikeRepository
import com.groovycow.misionessecundarias.domain.repository.ModerationRepository
import com.groovycow.misionessecundarias.domain.repository.PauseRepository
import com.groovycow.misionessecundarias.domain.repository.RatingRepository
import com.groovycow.misionessecundarias.domain.repository.UserNotificationRepository
import com.groovycow.misionessecundarias.domain.usecase.AbandonMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.AddChecklistItemUseCase
import com.groovycow.misionessecundarias.domain.usecase.ApplyToMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.AssignMissionLatenessStrikeUseCase
import com.groovycow.misionessecundarias.domain.usecase.CanAccessAdminPanelUseCase
import com.groovycow.misionessecundarias.domain.usecase.CancelApplicationUseCase
import com.groovycow.misionessecundarias.domain.usecase.CancelMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.CheckMissionOwnershipUseCase
import com.groovycow.misionessecundarias.domain.usecase.CompareOperationalMetricsUseCase
import com.groovycow.misionessecundarias.domain.usecase.CompleteMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.ConfirmArrivalUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumProposalUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumQuestionUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionForumReplyUseCase
import com.groovycow.misionessecundarias.domain.usecase.CreateMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeleteChecklistItemUseCase
import com.groovycow.misionessecundarias.domain.usecase.DeleteMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.usecase.DismissModerationReportUseCase
import com.groovycow.misionessecundarias.domain.usecase.GenerateVerificationCodeUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetAccountAppealsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetAccountStatusUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetActivePausesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetAdminMetricsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetApplicantPublicProfileUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetChecklistUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetLivePanelParticipantsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionActivityUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionApplicantsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionCategoryDistributionUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumProposalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumQuestionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionForumRepliesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionStrikeCandidatesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetModerationReportsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyAccountStatusUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyApplicationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyDraftsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMissionsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyNotificationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyReportsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetOwnMissionStrikesUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPendingArrivalConfirmationsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPostMissionSummaryUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicationMetricsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublisherReputationUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetReportedMissionContextUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetReportedUserAuditUseCase
import com.groovycow.misionessecundarias.domain.usecase.LoadParticipantReflectionUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkArrivedUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkNotificationReadUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkOnWayUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkReportInReviewUseCase
import com.groovycow.misionessecundarias.domain.usecase.ModeratorDeactivateUserUseCase
import com.groovycow.misionessecundarias.domain.usecase.ProposeMissionDateChangeUseCase
import com.groovycow.misionessecundarias.domain.usecase.PublishMissionByIdUseCase
import com.groovycow.misionessecundarias.domain.usecase.PublishMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.RatePublisherUseCase
import com.groovycow.misionessecundarias.domain.usecase.ResolveAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SaveMissionLogbookUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetChecklistItemDoneUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetMissionPauseUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetReportedMissionVisibilityUseCase
import com.groovycow.misionessecundarias.domain.usecase.StartMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitAccountAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitMissionStrikeAppealUseCase
import com.groovycow.misionessecundarias.domain.usecase.SubmitReportUseCase
import com.groovycow.misionessecundarias.domain.usecase.SuspendReportedMissionUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateApplicationStatusUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDetailsUseCase
import com.groovycow.misionessecundarias.domain.usecase.UpdateMissionDraftUseCase
import com.groovycow.misionessecundarias.domain.usecase.VerifyMissionCompletionUseCase
import com.groovycow.misionessecundarias.domain.usecase.VoteOnMissionForumProposalUseCase
import com.groovycow.misionessecundarias.domain.validation.MissionDraftValidator
import com.groovycow.misionessecundarias.ui.admin.AdminMenuViewModel
import com.groovycow.misionessecundarias.ui.admin.AdminPanelViewModel
import com.groovycow.misionessecundarias.ui.admin.PublicationMetricsViewModel
import com.groovycow.misionessecundarias.ui.applications.ApplicationViewModel
import com.groovycow.misionessecundarias.ui.applications.MissionCompletionVerificationViewModel
import com.groovycow.misionessecundarias.ui.applications.MyApplicationsViewModel
import com.groovycow.misionessecundarias.ui.applications.MyStrikesViewModel
import com.groovycow.misionessecundarias.ui.auth.AccountAppealViewModel
import com.groovycow.misionessecundarias.ui.missions.ApplicantsViewModel
import com.groovycow.misionessecundarias.ui.missions.ArrivalConfirmationViewModel
import com.groovycow.misionessecundarias.ui.missions.MissionForumProposalViewModel
import com.groovycow.misionessecundarias.ui.missions.MissionForumThreadViewModel
import com.groovycow.misionessecundarias.ui.missions.MissionForumViewModel
import com.groovycow.misionessecundarias.ui.missions.MissionViewModel
import com.groovycow.misionessecundarias.ui.missions.PublicProfileViewModel
import com.groovycow.misionessecundarias.ui.missions.create.CreateMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.edit.EditMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.live.AbandonMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.live.CancelMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.live.ChecklistViewModel
import com.groovycow.misionessecundarias.ui.missions.live.CompleteMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.live.GenerateCodeViewModel
import com.groovycow.misionessecundarias.ui.missions.live.LivePanelViewModel
import com.groovycow.misionessecundarias.ui.missions.live.MissionLogbookViewModel
import com.groovycow.misionessecundarias.ui.missions.live.PausesViewModel
import com.groovycow.misionessecundarias.ui.missions.live.StartMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.publish.PublishMissionViewModel
import com.groovycow.misionessecundarias.ui.missions.rating.PublisherReputationViewModel
import com.groovycow.misionessecundarias.ui.missions.rating.RatePublisherViewModel
import com.groovycow.misionessecundarias.ui.moderation.AccountAppealsViewModel
import com.groovycow.misionessecundarias.ui.moderation.DismissReportViewModel
import com.groovycow.misionessecundarias.ui.moderation.ModerationReportsViewModel
import com.groovycow.misionessecundarias.ui.moderation.ModeratorDeactivateAccountViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportStatusActionViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportedMissionDetailViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportedMissionSuspensionViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportedMissionVisibilityViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportedUserDetailViewModel
import com.groovycow.misionessecundarias.ui.moderation.ReportedUserSuspensionViewModel
import com.groovycow.misionessecundarias.ui.notifications.NotificationsViewModel
import com.groovycow.misionessecundarias.ui.reports.MyReportsViewModel
import com.groovycow.misionessecundarias.ui.reports.ReportViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module
import java.time.Clock
import java.time.ZoneId

val repositoryModule =
    module {
        // Repositorios
        single<MissionRepository> { MissionRepositoryImpl(get()) }
        single<MissionForumRepository> { MissionForumRepositoryImpl(get()) }
        single<MissionForumReplyRepository> { MissionForumReplyRepositoryImpl(get()) }
        single<MissionStrikeRepository> { MissionStrikeRepositoryImpl(get()) }
        single<MissionCompletionVerificationRepository> { MissionCompletionVerificationRepositoryImpl(get()) }
        single<ApplicationRepository> { ApplicationRepositoryImpl(get()) }
        single<ArrivalConfirmationRepository> { ArrivalConfirmationRepositoryImpl(get()) }
        single<AdminRepository> { AdminRepositoryImpl(get()) }
        single<ChecklistRepository> { ChecklistRepositoryImpl(get()) }
        single<PauseRepository> { PauseRepositoryImpl(get()) }
        single<LogbookRepository> { LogbookRepositoryImpl(get()) }
        single<RatingRepository> { RatingRepositoryImpl(get()) }
        single<ModerationRepository> { ModerationRepositoryImpl(get()) }
        single<AccountAccessRepository> { AccountAccessRepositoryImpl(get()) }
        single<AppealRepository> { AppealRepositoryImpl(get()) }
        single<UserNotificationRepository> { UserNotificationRepositoryImpl(get()) }

        // Casos de Uso
        factory { GetMissionsUseCase(get(), get()) }
        factory { CreateMissionUseCase(get()) }
        factory { GetMyMissionsUseCase(get()) }
        factory { GetMyDraftsUseCase(get()) }
        factory { PublishMissionUseCase(get(), Clock.system(ZoneId.of("America/Bogota"))) }
        factory { PublishMissionByIdUseCase(get(), get()) }
        factory { UpdateMissionDraftUseCase(get()) }
        factory { DeleteMissionDraftUseCase(get()) }
        factory { ApplyToMissionUseCase(get()) }
        factory { CancelApplicationUseCase(get()) }
        factory { CancelMissionUseCase(get()) }
        factory { GetMyApplicationsUseCase(get()) }
        factory { GetPostMissionSummaryUseCase(get()) }
        factory { CheckMissionOwnershipUseCase(get()) }
        factory { GetMissionApplicantsUseCase(get()) }
        factory { GetMissionStrikeCandidatesUseCase(get()) }
        factory { AssignMissionLatenessStrikeUseCase(get()) }
        factory { GetOwnMissionStrikesUseCase(get()) }
        factory { SubmitMissionStrikeAppealUseCase(get()) }
        factory { UpdateApplicationStatusUseCase(get()) }
        factory { AbandonMissionUseCase(get()) }
        factory { GetLivePanelParticipantsUseCase(get()) }
        factory { GetApplicantPublicProfileUseCase(get()) }
        factory { GetChecklistUseCase(get()) }
        factory { GetActivePausesUseCase(get()) }
        factory { SetMissionPauseUseCase(get()) }
        factory { AddChecklistItemUseCase(get()) }
        factory { SetChecklistItemDoneUseCase(get()) }
        factory { DeleteChecklistItemUseCase(get()) }
        factory { StartMissionUseCase(get(), get(), Clock.system(ZoneId.of("America/Bogota"))) }
        factory { CompleteMissionUseCase(get(), get()) }
        factory { GenerateVerificationCodeUseCase(get()) }
        factory { VerifyMissionCompletionUseCase(get()) }
        factory { GetAdminMetricsUseCase(get()) }
        factory { GetPublicationMetricsUseCase(get()) }
        factory { GetMissionActivityUseCase(get()) }
        factory { GetMissionCategoryDistributionUseCase(get()) }
        factory { CompareOperationalMetricsUseCase(get()) }
        factory { CanAccessAdminPanelUseCase(get()) }
        factory { SaveMissionLogbookUseCase(get()) }
        factory { LoadParticipantReflectionUseCase(get(), get()) }
        factory { GetModerationReportsUseCase(get()) }
        factory { SubmitReportUseCase(get()) }
        factory { GetMyReportsUseCase(get()) }
        factory { GetReportedMissionContextUseCase(get(), get()) }
        factory { GetReportedUserAuditUseCase(get()) }
        factory { GetMyAccountStatusUseCase(get()) }
        factory { GetAccountStatusUseCase(get()) }
        factory { ModeratorDeactivateUserUseCase(get()) }
        factory { SubmitAccountAppealUseCase(get()) }
        factory { GetMyAppealUseCase(get()) }
        factory { GetAccountAppealsUseCase(get()) }
        factory { ResolveAppealUseCase(get()) }
        factory { MarkReportInReviewUseCase(get()) }
        factory { DismissModerationReportUseCase(get()) }
        factory { SetReportedMissionVisibilityUseCase(get()) }
        factory { SuspendReportedMissionUseCase(get()) }
        factory { GetMyNotificationsUseCase(get()) }
        factory { MarkNotificationReadUseCase(get()) }
        factory { MissionDraftValidator(Clock.system(ZoneId.of("America/Bogota"))) }
        factory { MarkOnWayUseCase(get()) }
        factory { MarkArrivedUseCase(get()) }
        factory { GetPendingArrivalConfirmationsUseCase(get()) }
        factory { ConfirmArrivalUseCase(get()) }
        factory { UpdateMissionDetailsUseCase(get(), get()) }
        factory { ProposeMissionDateChangeUseCase(get(), get(), get(), Clock.system(ZoneId.of("America/Bogota"))) }
        factory { RatePublisherUseCase(get(), get(), get()) }
        factory { GetPublisherReputationUseCase(get()) }
        factory { GetMissionForumQuestionsUseCase(get(), get()) }
        factory { CreateMissionForumQuestionUseCase(get()) }
        factory { GetMissionForumRepliesUseCase(get(), get()) }
        factory { CreateMissionForumReplyUseCase(get()) }

        // ViewModels
        single { OfflineMissionCatalogImpl(androidContext(), get(), get(), get()) }
        viewModel { MissionViewModel(get(), get(), offlineCatalog = get<OfflineMissionCatalogImpl>()) }
        viewModel { CreateMissionViewModel(get(), get(), get(), get(), get()) }
        viewModel { PublishMissionViewModel(get(), get()) }
        viewModel { MissionForumViewModel(get(), get()) }
        viewModel { MissionForumThreadViewModel(get(), get()) }

        single<MissionForumProposalRepository> { MissionForumProposalRepositoryImpl(get()) }
        factory { GetMissionForumProposalsUseCase(get()) }
        factory { CreateMissionForumProposalUseCase(get()) }
        factory { VoteOnMissionForumProposalUseCase(get()) }
        viewModel { MissionForumProposalViewModel(get(), get(), get()) }
        viewModel { EditMissionViewModel(get(), get()) }
        viewModel { RatePublisherViewModel(get()) }
        viewModel { PublisherReputationViewModel(get()) }
        single<ExactMissionLocationRepository> { ExactMissionLocationRepositoryImpl(get()) }
        viewModel { ApplicationViewModel(get(), get(), get(), get(), get(), get()) }
        viewModel { ArrivalConfirmationViewModel(get(), get()) }
        viewModel { MyApplicationsViewModel(get(), get(), get(), get()) }
        viewModel { MyStrikesViewModel(get(), get()) }
        viewModel { MissionCompletionVerificationViewModel(get()) }
        viewModel { ApplicantsViewModel(get(), get(), get(), get(), get()) }
        viewModel { PublicProfileViewModel(get(), get()) }
        viewModel { LivePanelViewModel(get(), get()) }
        viewModel { ChecklistViewModel(get(), get(), get(), get()) }
        viewModel { PausesViewModel(get(), get()) }
        viewModel { StartMissionViewModel(get()) }
        viewModel { CancelMissionViewModel(get()) }
        viewModel { CompleteMissionViewModel(get()) }
        viewModel { GenerateCodeViewModel(get()) }
        viewModel { AdminPanelViewModel(get()) }
        viewModel {
            PublicationMetricsViewModel(get(), get(), get(), get(), Clock.system(ZoneId.of("America/Bogota")))
        }
        viewModel { AdminMenuViewModel(get()) }
        viewModel { MissionLogbookViewModel(get(), get()) }
        viewModel { ModerationReportsViewModel(get()) }
        viewModel { MyReportsViewModel(get()) }
        viewModel { AbandonMissionViewModel(get()) }
        viewModel { parameters -> ReportViewModel(parameters.get<ReportTarget>(), get()) }
        viewModel { parameters ->
            DismissReportViewModel(parameters.get<ModerationReport>(), get())
        }
        viewModel { parameters ->
            ReportedMissionDetailViewModel(parameters.get<ModerationReport>(), get())
        }
        viewModel { parameters ->
            ReportedUserDetailViewModel(parameters.get<ModerationReport>(), get())
        }
        viewModel { parameters ->
            ReportedUserSuspensionViewModel(parameters.get<ModerationReport>(), get())
        }
        viewModel { parameters ->
            ModeratorDeactivateAccountViewModel(parameters.get<ModerationReport>().id, get())
        }
        viewModel { AccountAppealViewModel(get(), get()) }
        viewModel { AccountAppealsViewModel(get(), get()) }
        viewModel { parameters ->
            ReportStatusActionViewModel(parameters.get<ModerationReport>(), get())
        }
        viewModel { NotificationsViewModel(get(), get()) }
        viewModel { parameters ->
            ReportedMissionVisibilityViewModel(
                parameters.get<ModerationReport>(),
                parameters.get<Boolean>(),
                get(),
            )
        }
        viewModel { parameters ->
            ReportedMissionSuspensionViewModel(
                parameters.get<ModerationReport>(),
                get(),
            )
        }
    }
