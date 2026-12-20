package ch.rodriges17.steptrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*

class StartTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @Test fun startsOfflineOnToday() {
        ui.onNodeWithText("Heute").assertIsDisplayed()
    }
    @Test fun preferencesSurviveRotationAndBackGoesHome() {
        ui.onNodeWithText("Einstellungen").performClick()
        ui.onNodeWithText("Dunkel").performClick()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Dunkel").assertIsSelected()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Heute").assertIsSelected()
    }
    @Test fun calendarFromStatistics() {
        ui.onNodeWithText("Statistiken").performClick()
        ui.onNodeWithText("Kalender").performScrollTo().performClick()
        ui.onNodeWithText("Kalender").assertIsSelected()
    }
}
