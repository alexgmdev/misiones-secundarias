package com.groovycow.misionessecundarias.ui.moderation

import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del contenido informativo de HU-120 (permisos del rol de moderador). */
class ModeratorPermissionsContentTest {
    private val allItems get() = MODERATOR_PERMISSIONS_SECTIONS.flatMap { it.items }.joinToString(" ")

    @Test
    fun separatesWhatTheRoleCanDoFromItsLimits() {
        val titles = MODERATOR_PERMISSIONS_SECTIONS.map { it.title }

        assertTrue(titles.any { it.contains("PUEDES") })
        assertTrue(titles.any { it.contains("LÍMITES") })
    }

    @Test
    fun listsTheAuthorizedActions() {
        assertTrue(allItems.contains("reportes", ignoreCase = true))
        assertTrue(allItems.contains("Ocultar", ignoreCase = true))
        assertTrue(allItems.contains("Suspender", ignoreCase = true))
        assertTrue(allItems.contains("apelaciones", ignoreCase = true))
        assertTrue(allItems.contains("métricas", ignoreCase = true))
    }

    @Test
    fun explainsThatSanctionsNeedAReason() {
        assertTrue(allItems.contains("motivo", ignoreCase = true))
    }

    @Test
    fun everySectionHasTitleAndItems() {
        assertTrue(MODERATOR_PERMISSIONS_SECTIONS.isNotEmpty())
        MODERATOR_PERMISSIONS_SECTIONS.forEach { section ->
            assertTrue(section.title.isNotBlank())
            assertTrue(section.items.isNotEmpty())
            section.items.forEach { assertTrue(it.isNotBlank()) }
        }
    }
}
