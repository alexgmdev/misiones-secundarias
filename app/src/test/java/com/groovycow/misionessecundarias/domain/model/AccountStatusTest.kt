package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountStatusTest {
    @Test
    fun parsesActiveSuspendedAndDeactivated() {
        assertEquals(AccountStatus.ACTIVE, AccountStatus.fromRemote("Activa"))
        assertEquals(AccountStatus.SUSPENDED, AccountStatus.fromRemote("Suspendida"))
        assertEquals(AccountStatus.DEACTIVATED, AccountStatus.fromRemote("Desactivada"))
    }

    @Test
    fun parsingIgnoresCaseAndSurroundingSpaces() {
        assertEquals(AccountStatus.SUSPENDED, AccountStatus.fromRemote(" suspendida "))
        assertEquals(AccountStatus.DEACTIVATED, AccountStatus.fromRemote("DESACTIVADA"))
    }

    @Test
    fun unknownOrNullValuesAreTreatedAsActive() {
        assertEquals(AccountStatus.ACTIVE, AccountStatus.fromRemote("Otra"))
        assertEquals(AccountStatus.ACTIVE, AccountStatus.fromRemote(""))
        assertEquals(AccountStatus.ACTIVE, AccountStatus.fromRemote(null))
    }
}
