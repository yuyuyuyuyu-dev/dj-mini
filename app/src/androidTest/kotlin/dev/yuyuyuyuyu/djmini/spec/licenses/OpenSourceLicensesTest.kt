package dev.yuyuyuyuyu.djmini.spec.licenses

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasNoClickAction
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
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class OpenSourceLicensesTest {
    @get:Rule val composeTestRule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var screen: ActivityScenario<MainActivity>

    @After
    fun tearDown() {
        screen.close()
    }

    @Test
    fun shouldLetTheUserOpenTheOpenSourceLicensesScreen() {
        // Arrange
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        val link = composeTestRule.onNodeWithText(openSourceLicenses()).performScrollTo()

        // Act
        link.performClick()

        // Assert
        val screenTitle = hasText(openSourceLicenses()) and hasNoClickAction()
        composeTestRule.waitUntilAtLeastOneExists(screenTitle, timeoutMillis = 5.seconds.inWholeMilliseconds)
    }

    private fun waitUntilTheLinkStaysInPlace() {
        composeTestRule.waitUntilAtLeastOneExists(hasText(openSourceLicenses()), timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.waitUntilDoesNotExist(
            hasText(context.getString(R.string.gemini_availability_checking)),
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        )
    }

    private fun openSourceLicenses(): String = context.getString(R.string.open_source_licenses_title)
}
