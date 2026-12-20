package com.groovycow.misionessecundarias.di

import com.groovycow.misionessecundarias.data.repository.GamificationErrorMapper
import com.groovycow.misionessecundarias.data.repository.GamificationRepositoryImpl
import com.groovycow.misionessecundarias.domain.repository.GamificationRepository
import com.groovycow.misionessecundarias.domain.usecase.EquipFrameUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetMyProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.GetPublicProgressUseCase
import com.groovycow.misionessecundarias.domain.usecase.MarkXpSeenUseCase
import com.groovycow.misionessecundarias.domain.usecase.UnequipFrameUseCase
import com.groovycow.misionessecundarias.ui.profile.backpack.BackpackViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Módulo Koin de gamificación (XP, niveles y marcos): repositorio, traductor de errores y casos de uso.
 * Incluye el `BackpackViewModel` de la Mochila.
 */
val gamificationModule =
    module {
        single { GamificationErrorMapper() }
        single<GamificationRepository> { GamificationRepositoryImpl(get(), get()) }

        factory { GetMyProgressUseCase(get()) }
        factory { MarkXpSeenUseCase(get()) }
        factory { EquipFrameUseCase(get()) }
        factory { UnequipFrameUseCase(get()) }
        factory { GetPublicProgressUseCase(get()) }

        viewModel { BackpackViewModel(get(), get(), get(), get()) }
    }
