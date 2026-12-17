package com.groovycow.misionessecundarias.ui.missions

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.navigation.MainMenuScreen
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MissionNavigationAccessibilityTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun compactPixelButtonExposesRoleAndMinimumTouchBounds() {
        var clicks = 0
        composeTestRule.setContent {
            PixelButton(onClick = { clicks++ }) { Text("Atrás") }
        }

        composeTestRule.onNodeWithText("Atrás")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertWidthIsAtLeast(49.dp)
            .assertHeightIsAtLeast(49.dp)
            .performClick()
        composeTestRule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun missionTabsExposeAndUpdateTheirSelection() {
        val showMine = mutableStateOf(false)
        composeTestRule.setContent {
            MissionTabs(
                showOnlyMine = showMine.value,
                onAvailable = { showMine.value = false },
                onMine = { showMine.value = true },
            )
        }

        val available = composeTestRule.onNodeWithText("DISPONIBLES")
        val mine = composeTestRule.onNodeWithText("MIS MISIONES")
        available.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertIsSelected()
        mine.assertIsNotSelected().performClick()
        mine.assertIsSelected()
        available.assertIsNotSelected()
    }

    @Test
    fun notificationsExposeUnreadCountAndRetainTheirAction() {
        var opens = 0
        composeTestRule.setContent {
            MainMenuScreen(onNavigate = {}, onOpenNotifications = { opens++ }, unreadNotifications = 12)
        }

        composeTestRule.onNodeWithContentDescription("Notificaciones")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "12 sin leer"))
            .assertWidthIsAtLeast(49.dp)
            .assertHeightIsAtLeast(49.dp)
            .performClick()
        composeTestRule.runOnIdle { assertEquals(1, opens) }
    }
}
