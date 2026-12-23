package dev.yuyuyuyuyu.djmini.nonspec.ui.main

import android.content.Context
import android.view.WindowInsets
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExcludedTitlePatternFieldFocusTest {
    @get:Rule val composeTestRule = createEmptyComposeRule()

    private lateinit var mainScreen: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        mainScreen = ActivityScenario.launch(MainActivity::class.java)
        composeTestRule.waitUntilAtLeastOneExists(hasSetTextAction(), timeoutMillis = 1.minutes.inWholeMilliseconds)
    }

    @After
    fun tearDown() {
        mainScreen.close()
    }

    @Test
    fun shouldLeaveTheFieldWhenTheUserTapsOutsideIt() {
        // Arrange
        startTypingInTheField()
        val textOutsideTheField = composeTestRule.onNodeWithText(string(R.string.excluded_title_patterns_title)).performScrollTo()

        // Act
        textOutsideTheField.performTouchInput { down(center).also { up() } }

        // Assert
        waitUntilTheFieldIsLeft()
        waitUntilTheKeyboardIs(visible = false)
    }

    @Test
    fun shouldLeaveTheFieldWhenTheUserClosesTheKeyboard() {
        // Arrange
        startTypingInTheField()

        // Act
        Espresso.pressBack()

        // Assert
        waitUntilTheFieldIsLeft()
    }

    @Test
    fun shouldStayAtTheTopWhenTheUserComesBackAfterTyping() {
        // Arrange
        startTypingInTheField()
        val topOfTheScreen = composeTestRule.onNodeWithText(string(R.string.app_name)).performScrollTo()
        mainScreen.moveToState(Lifecycle.State.CREATED)

        // Act
        mainScreen.moveToState(Lifecycle.State.RESUMED)

        // Assert
        Thread.sleep(2.seconds.inWholeMilliseconds)
        topOfTheScreen.assertIsDisplayed()
        field().assertIsNotFocused()
    }

    private fun startTypingInTheField() {
        field().performScrollTo().performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasSetTextAction() and isFocused(), timeoutMillis = 5.seconds.inWholeMilliseconds)
        waitUntilTheKeyboardIs(visible = true)
    }

    private fun waitUntilTheFieldIsLeft() =
        composeTestRule.waitUntilDoesNotExist(hasSetTextAction() and isFocused(), timeoutMillis = 5.seconds.inWholeMilliseconds)

    private fun waitUntilTheKeyboardIs(visible: Boolean) =
        composeTestRule.waitUntil(timeoutMillis = 10.seconds.inWholeMilliseconds) {
            var keyboardVisible = false
            mainScreen.onActivity {
                keyboardVisible =
                    it.window.decorView.rootWindowInsets
                        .isVisible(WindowInsets.Type.ime())
            }
            keyboardVisible == visible
        }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onNode(hasSetTextAction())

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)
}
