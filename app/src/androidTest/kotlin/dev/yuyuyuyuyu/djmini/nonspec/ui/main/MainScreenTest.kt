package dev.yuyuyuyuyu.djmini.nonspec.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.yuyuyuyuyu.djmini.ui.main.GeminiAvailability
import dev.yuyuyuyuyu.djmini.ui.main.MainScreen
import dev.yuyuyuyuyu.djmini.ui.main.MusicAccess
import dev.yuyuyuyuyu.djmini.ui.main.SupportUiState
import dev.yuyuyuyuyu.djmini.ui.main.TipOffers
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setup() {
        composeTestRule.setContent {
            MainScreen(
                data = FAKE_DATA,
                geminiAvailability = GeminiAvailability.Available,
                musicAccess = MusicAccess.Granted,
                onRequestMusicAccess = {},
                excludedTitlePatterns = emptyList(),
                onAddExcludedTitlePattern = {},
                onRemoveExcludedTitlePattern = {},
                support = SupportUiState(offers = TipOffers.Loading, lastResult = null),
                onTip = {},
            )
        }
    }

    @Test
    fun firstItem_exists() {
        FAKE_DATA.forEach { composeTestRule.onNodeWithText("Hello $it!").assertExists() }
    }
}

private val FAKE_DATA = listOf("Sample1", "Sample2", "Sample3")
