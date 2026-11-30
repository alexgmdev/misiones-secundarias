package com.groovycow.misionessecundarias.di

import com.groovycow.misionessecundarias.data.repository.MoodRepositoryImpl
import com.groovycow.misionessecundarias.domain.repository.MoodRepository
import com.groovycow.misionessecundarias.domain.usecase.GetMissionMoodsUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyMoodUseCase
import com.groovycow.misionessecundarias.domain.usecase.SetMyMoodUseCase
import com.groovycow.misionessecundarias.ui.missions.live.MoodAlertsViewModel
import com.groovycow.misionessecundarias.ui.missions.live.SolverMoodViewModel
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
    }
