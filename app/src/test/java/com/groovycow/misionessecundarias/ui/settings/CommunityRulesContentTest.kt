package com.groovycow.misionessecundarias.ui.settings

import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del contenido informativo de HU-121 (normas comunitarias). */
class CommunityRulesContentTest {
    @Test
    fun includesRespectRiskAndPublishingTopics() {
        val titles = COMMUNITY_RULES_SECTIONS.map { it.title }

        assertTrue(titles.any { it.contains("RESPETO") })
        assertTrue(titles.any { it.contains("RIESGO") })
        assertTrue(titles.any { it.contains("PUBLICACIÓN") })
    }

    @Test
    fun prohibitsIllegalContentAndDangerousActivities() {
        val body = COMMUNITY_RULES_SECTIONS.joinToString(" ") { it.body }

        assertTrue(body.contains("ilegal", ignoreCase = true))
        assertTrue(body.contains("integridad física", ignoreCase = true))
        assertTrue(body.contains("Cali", ignoreCase = true))
    }

    @Test
    fun everySectionHasTitleAndBody() {
        assertTrue(COMMUNITY_RULES_SECTIONS.isNotEmpty())
        COMMUNITY_RULES_SECTIONS.forEach { section ->
            assertTrue(section.title.isNotBlank())
            assertTrue(section.body.isNotBlank())
        }
    }
}
