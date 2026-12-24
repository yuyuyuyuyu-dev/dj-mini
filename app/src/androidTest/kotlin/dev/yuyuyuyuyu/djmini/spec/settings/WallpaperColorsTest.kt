package dev.yuyuyuyuyu.djmini.spec.settings

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.settings.WallpaperColorsSetting
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WallpaperColorsTest {
    @get:Rule val composeTestRule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val deviceWallpaperColors = DeviceWallpaperColors()
    private val openedScreens = mutableListOf<ActivityScenario<MainActivity>>()

    @After
    fun tearDown() {
        openedScreens.forEach { it.close() }
        runBlocking { WallpaperColorsSetting(context = context).set(enabled = false) }
        deviceWallpaperColors.restore()
    }

    @Test
    fun shouldLetTheUserMatchTheColorsToTheWallpaper() {
        // Arrange
        deviceWallpaperColors.changeTo(DeviceWallpaperColors.Wallpaper.Red)
        val screen = openMainScreen()
        val wallpaperColorsSwitch = composeTestRule.onNodeWithText(switchLabel()).performScrollTo()

        // Act
        wallpaperColorsSwitch.performClick()

        // Assert
        composeTestRule.waitUntil(
            conditionDescription = "the screen has the colors of the wallpaper",
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        ) { screen.colorsOnScreen().containsAll(deviceWallpaperColors.current()) }
    }

    private fun openMainScreen(): ActivityScenario<MainActivity> {
        val screen = ActivityScenario.launch(MainActivity::class.java)
        openedScreens += screen
        composeTestRule.waitUntilAtLeastOneExists(hasText(switchLabel()), timeoutMillis = 1.minutes.inWholeMilliseconds)
        return screen
    }

    private fun switchLabel(): String = context.getString(R.string.wallpaper_colors_title)
}
