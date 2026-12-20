package ch.rodriges17.steptrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*

class StartTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @Before fun waitForStartup() {
        ui.waitUntil(30000) { ui.onAllNodesWithText("Heute").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun startsOfflineOnToday() {
        ui.onNodeWithText("Heute").assertIsDisplayed()
    }
    @Test fun preferencesSurviveRotationAndBackGoesHome() {
        ui.onNodeWithText("Einstellungen").performClick()
        ui.onNodeWithText("Dunkel").performScrollTo().performClick()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Dunkel") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        ui.activityRule.scenario.recreate()
        waitForStartup()
        ui.onNodeWithText("Dunkel").assertIsSelected()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Heute").assertIsSelected()
    }
    @Test fun calendarFromStatistics() {
        ui.onNodeWithText("Statistiken").performClick()
        ui.onNodeWithText("Kalender").performScrollTo().performClick()
        ui.onNodeWithText("Kalender").assertIsSelected()
    }
    @Test fun diagnosticsIsCollapsed() {
        ui.onNodeWithText("Einstellungen").performClick()
        ui.onNodeWithText("Schrittsensor",substring=true).assertDoesNotExist()
        ui.onNodeWithText("Diagnose").performScrollTo().performClick()
        ui.onNodeWithText("Schrittsensor",substring=true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Version 0.1.0").performScrollTo().assertIsDisplayed()
    }
}
