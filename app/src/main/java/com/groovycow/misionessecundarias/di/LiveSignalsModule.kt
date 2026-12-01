package com.groovycow.misionessecundarias.di

import com.groovycow.misionessecundarias.data.repository.MoodRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.ProgressSignalRepositoryImpl
import com.groovycow.misionessecundarias.data.repository.SurrenderRepositoryImpl
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import com.groovycow.misionessecundarias.domain.repository.ProgressSignalRepository
import com.groovycow.misionessecundarias.domain.repository.SurrenderRepository
import com.groovycow.misionessecundarias.domain.usecase.CastSurrenderVoteUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMissionMoodsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMoodUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetProgressSignalsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetSurrenderRequestUseCase
import com.groovycow.misionessecundarias.domain.usecase.RequestSurrenderUseCase
import com.groovycow.misionessecundarias.domain.usecase.SendProgressSignalUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetMyMoodUseCase
import com.groovycow.misionessecundarias.ui.missions.live.AlertPopupViewModel
import com.groovycow.misionessecundarias.ui.missions.live.MoodAlertsViewModel
import com.groovycow.misionessecundarias.ui.missions.live.ProgressSignalsViewModel
import com.groovycow.misionessecundarias.ui.missions.live.SendSignalViewModel
import com.groovycow.misionessecundarias.ui.missions.live.SolverMoodViewModel
import com.groovycow.misionessecundarias.ui.missions.live.SurrenderViewModel
import com.groovycow.misionessecundarias.ui.missions.live.SurrenderVoteViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/** Dependencias de las señales que se intercambian durante la ejecución de una misión. */
val liveSignalsModule =
    module {
        single<MoodRepository> { MoodRepositoryImpl(get()) }
        factory { GetMissionMoodsUseCase(get()) }
        factory { GetMyMoodUseCase(get()) }
        factory { SetMyMoodUseCase(get()) }
        viewModel { SolverMoodViewModel(get(), get()) }
        viewModel { MoodAlertsViewModel(get()) }
        single<ProgressSignalRepository> { ProgressSignalRepositoryImpl(get()) }
        factory { GetProgressSignalsUseCase(get()) }
        factory { SendProgressSignalUseCase(get()) }
        viewModel { SendSignalViewModel(get()) }
        viewModel { ProgressSignalsViewModel(get()) }
        viewModel { AlertPopupViewModel() }
        single<SurrenderRepository> { SurrenderRepositoryImpl(get()) }
        factory { GetSurrenderRequestUseCase(get()) }
        factory { RequestSurrenderUseCase(get()) }
        viewModel { SurrenderViewModel(get(), get()) }
        factory { CastSurrenderVoteUseCase(get()) }
        viewModel { SurrenderVoteViewModel(get(), get()) }
    }
