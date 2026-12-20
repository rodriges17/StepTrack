package ch.rodriges17.steptrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*

class StartTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @Test fun startsOfflineOnToday() {
        ui.onNodeWithText("Heute").assertIsDisplayed()
    }
}
