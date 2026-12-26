package dev.yuyuyuyuyu.djmini.nonspec.licenses

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
    fun shouldListTheLibrariesDjMiniUsesFromTheMainScreen() {
        // Arrange
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        val link = composeTestRule.onNodeWithText(linkLabel()).performScrollTo()

        // Act
        link.performClick()

        // Assert
        val libraryList = hasScrollToNodeAction() and hasLibraries()
        composeTestRule.waitUntilAtLeastOneExists(libraryList, timeoutMillis = 5.seconds.inWholeMilliseconds)
        composeTestRule.onNode(libraryList).performScrollToNode(hasText("Compose Material3 Components"))
    }

    @Test
    fun shouldShowTheLicenseTextOfALibrary() {
        // Arrange
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        composeTestRule.onNodeWithText(linkLabel()).performScrollTo().performClick()
        val libraryList = hasScrollToNodeAction() and hasLibraries()
        composeTestRule.waitUntilAtLeastOneExists(libraryList, timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.onNode(libraryList).performScrollToNode(hasText("AboutLibraries Core Library"))
        val library = composeTestRule.onNodeWithText("AboutLibraries Core Library")

        // Act
        library.performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(
            hasText("TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION", substring = true),
            timeoutMillis = 5.seconds.inWholeMilliseconds,
        )
    }

    @Test
    fun shouldShowTheCopyrightNoticeOfProtocolBuffers() {
        // Arrange
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        composeTestRule.onNodeWithText(linkLabel()).performScrollTo().performClick()
        val libraryList = hasScrollToNodeAction() and hasLibraries()
        composeTestRule.waitUntilAtLeastOneExists(libraryList, timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.onNode(libraryList).performScrollToNode(hasText("Preferences External Protobuf"))
        val library = composeTestRule.onNodeWithText("Preferences External Protobuf")

        // Act
        library.performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(
            hasText("Copyright 2008 Google Inc.", substring = true),
            timeoutMillis = 5.seconds.inWholeMilliseconds,
        )
    }

    @Test
    fun shouldDescribeTheLibrariesDjMiniUses() {
        // Arrange
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        val link = composeTestRule.onNodeWithText(linkLabel()).performScrollTo()

        // Act
        link.performClick()

        // Assert
        val libraryList = hasScrollToNodeAction() and hasLibraries()
        composeTestRule.waitUntilAtLeastOneExists(libraryList, timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.onNode(libraryList).performScrollToNode(hasText("Compose Material You Design Components library"))
    }

    @Test
    fun shouldReturnToTheMainScreenWithTheBackButton() {
        // Arrange
        openOpenSourceLicensesScreen()
        val backButton = composeTestRule.onNodeWithContentDescription(context.getString(R.string.back))

        // Act
        backButton.performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(
            hasText(context.getString(R.string.app_name)),
            timeoutMillis = 5.seconds.inWholeMilliseconds,
        )
    }

    private fun openOpenSourceLicensesScreen() {
        screen = ActivityScenario.launch(MainActivity::class.java)
        waitUntilTheLinkStaysInPlace()
        composeTestRule.onNodeWithText(linkLabel()).performScrollTo().performClick()
        composeTestRule.waitUntilDoesNotExist(
            hasText(context.getString(R.string.app_name)),
            timeoutMillis = 5.seconds.inWholeMilliseconds,
        )
    }

    private fun waitUntilTheLinkStaysInPlace() {
        composeTestRule.waitUntilAtLeastOneExists(hasText(linkLabel()), timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.waitUntilDoesNotExist(
            hasText(context.getString(R.string.gemini_availability_checking)),
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        )
    }

    private fun hasLibraries() =
        SemanticsMatcher("has libraries") { node ->
            node.config.getOrNull(SemanticsProperties.CollectionInfo)?.rowCount != 0
        }

    private fun linkLabel(): String = context.getString(R.string.open_source_licenses_title)
}
