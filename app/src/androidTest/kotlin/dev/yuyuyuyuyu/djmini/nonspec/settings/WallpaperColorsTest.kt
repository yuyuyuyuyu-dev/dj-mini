package dev.yuyuyuyuyu.djmini.nonspec.settings

import android.app.UiModeManager
import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.settings.WallpaperColorsSetting
import dev.yuyuyuyuyu.djmini.spec.settings.DeviceWallpaperColors
import dev.yuyuyuyuyu.djmini.spec.settings.colorsOnScreen
import dev.yuyuyuyuyu.djmini.ui.theme.DjMiniDarkColors
import dev.yuyuyuyuyu.djmini.ui.theme.DjMiniLightColors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WallpaperColorsTest {
    @get:Rule val composeTestRule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uiModeManager = context.getSystemService(UiModeManager::class.java)
    private val nightModeBeforeTheTest = uiModeManager.nightMode
    private val deviceWallpaperColors = DeviceWallpaperColors()
    private val openedScreens = mutableListOf<ActivityScenario<MainActivity>>()

    @After
    fun tearDown() {
        openedScreens.forEach { it.close() }
        runBlocking { WallpaperColorsSetting(context = context).set(enabled = false) }
        setNightMode(nightModeBeforeTheTest)
        deviceWallpaperColors.restore()
    }

    @Test
    fun shouldKeepWallpaperColorsOnAfterDjMiniIsOpenedAgain() {
        // Arrange
        val screenWhereTheSwitchWasTurnedOn = openMainScreen()
        composeTestRule.onNodeWithText(switchLabel()).performScrollTo().performClick()
        waitUntilTheSwitchIsOn()
        openedScreens -= screenWhereTheSwitchWasTurnedOn
        screenWhereTheSwitchWasTurnedOn.close()

        // Act
        openMainScreen()

        // Assert
        waitUntilTheSwitchIsOn()
    }

    @Test
    fun shouldFollowTheWallpaperWhenItChangesWhileDjMiniIsOpen() {
        // Arrange
        deviceWallpaperColors.changeTo(DeviceWallpaperColors.Wallpaper.Red)
        val screen = openMainScreen()
        composeTestRule.onNodeWithText(switchLabel()).performScrollTo().performClick()
        screen.waitUntilItHas { deviceWallpaperColors.current() }

        // Act
        deviceWallpaperColors.changeTo(DeviceWallpaperColors.Wallpaper.Green)

        // Assert
        screen.waitUntilItHas { deviceWallpaperColors.current() }
    }

    @Test
    fun shouldMatchTheColorsToTheWallpaperInTheDarkThemeToo() {
        // Arrange
        setNightMode(UiModeManager.MODE_NIGHT_YES)
        deviceWallpaperColors.changeTo(DeviceWallpaperColors.Wallpaper.Red)
        val screen = openMainScreen()
        val wallpaperColorsSwitch = composeTestRule.onNodeWithText(switchLabel()).performScrollTo()

        // Act
        wallpaperColorsSwitch.performClick()

        // Assert
        screen.waitUntilItHas { deviceWallpaperColors.current() }
    }

    @Test
    fun shouldReturnToItsOwnColorsWhenWallpaperColorsAreTurnedOff() {
        // Arrange
        deviceWallpaperColors.changeTo(DeviceWallpaperColors.Wallpaper.Red)
        val screen = openMainScreen()
        val wallpaperColorsSwitch = composeTestRule.onNodeWithText(switchLabel()).performScrollTo()
        wallpaperColorsSwitch.performClick()
        screen.waitUntilItHas { deviceWallpaperColors.current() }

        // Act
        wallpaperColorsSwitch.performClick()

        // Assert
        screen.waitUntilItHas { djMiniColors() }
    }

    private fun openMainScreen(): ActivityScenario<MainActivity> {
        val screen = ActivityScenario.launch(MainActivity::class.java)
        openedScreens += screen
        composeTestRule.waitUntilAtLeastOneExists(hasText(switchLabel()), timeoutMillis = 1.minutes.inWholeMilliseconds)
        return screen
    }

    private fun waitUntilTheSwitchIsOn() =
        composeTestRule.waitUntilAtLeastOneExists(hasText(switchLabel()) and isOn(), timeoutMillis = 5.seconds.inWholeMilliseconds)

    private fun ActivityScenario<MainActivity>.waitUntilItHas(colors: () -> Set<Int>) =
        composeTestRule.waitUntil(
            conditionDescription = "the screen has the expected colors",
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        ) { colorsOnScreen().containsAll(colors()) }

    private fun djMiniColors(): Set<Int> {
        val colorScheme =
            if (context.resources.configuration.isNightModeActive) DjMiniDarkColors else DjMiniLightColors
        return setOf(colorScheme.background.toArgb(), colorScheme.surfaceContainer.toArgb())
    }

    private fun setNightMode(nightMode: Int) {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        uiAutomation.adoptShellPermissionIdentity(PERMISSION_TO_CHANGE_NIGHT_MODE)
        try {
            uiModeManager.nightMode = nightMode
        } finally {
            uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun switchLabel(): String = context.getString(R.string.wallpaper_colors_title)

    private companion object {
        const val PERMISSION_TO_CHANGE_NIGHT_MODE = "android.permission.MODIFY_DAY_NIGHT_MODE"
    }
}
