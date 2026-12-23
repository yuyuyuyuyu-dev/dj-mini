package dev.yuyuyuyuyu.djmini.nonspec.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.ui.main.GeminiAvailability
import dev.yuyuyuyuyu.djmini.ui.main.MainScreen
import dev.yuyuyuyuyu.djmini.ui.main.MusicAccess
import dev.yuyuyuyuyu.djmini.ui.main.SupportUiState
import dev.yuyuyuyuyu.djmini.ui.main.TipOffers
import org.junit.Rule
import org.junit.Test

class GeminiUnavailableScreenTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun shouldShowAnErrorInsteadOfTheMusicAccessButtonWhenGeminiCannotUseDjMini() {
        // Arrange
        val activity = composeTestRule.activity

        // Act
        composeTestRule.setContent {
            MainScreen(
                geminiAvailability = GeminiAvailability.Unavailable,
                musicAccess = MusicAccess.NotGranted,
                onRequestMusicAccess = {},
                excludedTitlePatterns = emptyList(),
                onAddExcludedTitlePattern = {},
                onRemoveExcludedTitlePattern = {},
                useWallpaperColors = false,
                onUseWallpaperColorsChange = {},
                support = SupportUiState(offers = TipOffers.Loading, lastResult = null),
                onTip = {},
                onOpenOpenSourceLicenses = {},
            )
        }

        // Assert
        composeTestRule.onNodeWithText(activity.getString(R.string.gemini_availability_unavailable)).assertExists()
        composeTestRule.onNodeWithText(activity.getString(R.string.music_access_request)).assertDoesNotExist()
    }
}
