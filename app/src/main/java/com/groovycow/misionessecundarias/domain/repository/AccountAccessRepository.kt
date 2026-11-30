package com.groovycow.misionessecundarias.domain.repository

interface AccountAccessRepository {
    suspend fun getMyAccountStatus(): String

    suspend fun submitAppeal(reason: String)
}
