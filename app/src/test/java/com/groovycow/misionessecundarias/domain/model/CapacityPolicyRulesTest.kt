package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapacityPolicyRulesTest {
    @Test
    fun closesApplicationsWhenPolicyIsClose() {
        assertTrue(CapacityPolicyRules.closesApplicationsWhenFull(CapacityPolicy.CERRAR.databaseValue))
    }

    @Test
    fun keepsApplicationsOpenWhenPolicyIsWaitlist() {
        assertFalse(
            CapacityPolicyRules.closesApplicationsWhenFull(CapacityPolicy.LISTA_ESPERA.databaseValue),
        )
    }
}
