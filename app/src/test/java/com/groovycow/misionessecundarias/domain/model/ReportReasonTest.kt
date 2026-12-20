package com.groovycow.misionessecundarias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportReasonTest {
    @Test
    fun missionReasonsAreTheFiveOfTheCatalogInOrder() {
        val labels = ReportReason.forTarget(ReportTarget.Mission("m1")).map { it.label }

        assertEquals(
            listOf("Información falsa", "Estafa o fraude", "Actividad peligrosa", "Contenido inapropiado", "Otro"),
            labels,
        )
    }

    @Test
    fun userReasonsAreTheFiveOfTheCatalogInOrder() {
        val labels = ReportReason.forTarget(ReportTarget.User("u1")).map { it.label }

        assertEquals(
            listOf("Conducta irrespetuosa", "Acoso", "Suplantación", "Comportamiento peligroso", "Otro"),
            labels,
        )
    }

    @Test
    fun onlyDangerousReasonsAreHighPriority() {
        val high = ReportReason.entries.filter { it.isHighPriority }.map { it.label }

        assertEquals(listOf("Actividad peligrosa", "Acoso", "Comportamiento peligroso"), high)
        assertTrue(ReportReason.DANGEROUS_ACTIVITY.isHighPriority)
        assertFalse(ReportReason.MISSION_OTHER.isHighPriority)
    }

    @Test
    fun otherReasonsAreFlagged() {
        assertTrue(ReportReason.MISSION_OTHER.isOther)
        assertTrue(ReportReason.USER_OTHER.isOther)
        assertFalse(ReportReason.SCAM.isOther)
    }

    @Test
    fun targetTypesMatchTheDatabaseValues() {
        assertEquals("Misión", ReportTarget.Mission("m1").dbType)
        assertEquals("Usuario", ReportTarget.User("u1").dbType)
    }
}
