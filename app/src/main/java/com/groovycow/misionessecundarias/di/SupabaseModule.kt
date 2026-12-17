package com.groovycow.misionessecundarias.di

import com.groovycow.misionessecundarias.BuildConfig
import com.groovycow.misionessecundarias.data.local.EncryptedSessionManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.SettingsSessionManager
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val supabaseModule =
    module {
        single<SupabaseClient> {
            val appContext = androidContext()
            val endpoint = BuildConfig.SUPABASE_URL
            createSupabaseClient(
                supabaseUrl = endpoint,
                supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
            ) {
                install(Auth) {
                    val legacyKey = "sb-${endpoint.removeSuffix("/").replace('/', '-').replace('.', '-')}-session"
                    sessionManager = EncryptedSessionManager(appContext, SettingsSessionManager(key = legacyKey), endpoint)
                }
                install(Postgrest)
                install(Realtime)
                install(Functions)
                install(Storage)
            }
        }
    }
