package com.groovycow.misionessecundarias

import android.app.Application
import com.groovycow.misionessecundarias.di.authModule
import com.groovycow.misionessecundarias.di.gamificationModule
import com.groovycow.misionessecundarias.di.liveSignalsModule
import com.groovycow.misionessecundarias.di.profileModule
import com.groovycow.misionessecundarias.di.repositoryModule
import com.groovycow.misionessecundarias.di.supabaseModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.maplibre.android.MapLibre

class MisionesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        startKoin {
            androidContext(this@MisionesApp)
            modules(supabaseModule, repositoryModule, authModule, profileModule, liveSignalsModule, gamificationModule)
        }
    }
}
