package dev.yuyuyuyuyu.djmini.spec.support

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.yuyuyuyuyu.djmini.DjMiniApplication
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SupportTest {
    @get:Rule val composeTestRule = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<DjMiniApplication>()
    private val newRealTipShop = application.newTipShop
    private val openedScreens = mutableListOf<ActivityScenario<MainActivity>>()

    @After
    fun tearDown() {
        openedScreens.forEach { it.close() }
        application.newTipShop = newRealTipShop
    }

    @Test
    fun shouldBuyTheChosenTipThroughGooglePlayAndThankTheUserOnceThePaymentGoesThrough() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.Card)
        openMainScreen(googlePlay)
        val tipButton = composeTestRule.onNodeWithText(tipLabel("¥500")).performScrollTo()

        // Act
        tipButton.performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(hasText(application.getString(R.string.support_thanks)))
        assertEquals(expected = listOf(Tip.Medium), actual = googlePlay.boughtTips)
    }

    @Test
    fun shouldTellTheUserThatTheTipGoesThroughOnceThePaymentIsCompleteWhenThePaymentIsPending() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.ConvenienceStore)
        openMainScreen(googlePlay)
        val tipButton = composeTestRule.onNodeWithText(tipLabel("¥100")).performScrollTo()

        // Act
        tipButton.performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(hasText(application.getString(R.string.support_pending)))
        composeTestRule.onNodeWithText(application.getString(R.string.support_thanks)).assertDoesNotExist()
        assertEquals(expected = listOf(Tip.Small), actual = googlePlay.boughtTips)
    }

    @Test
    fun shouldThankTheUserOnOpeningDjMiniAfterAPendingPaymentIsCompleteWhileDjMiniIsClosed() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.ConvenienceStore)
        val screenWhereTheTipWasChosen = openMainScreen(googlePlay)
        composeTestRule.onNodeWithText(tipLabel("¥1,000")).performScrollTo().performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText(application.getString(R.string.support_pending)))
        closeMainScreen(screenWhereTheTipWasChosen)
        googlePlay.payAtConvenienceStore()

        // Act
        openedScreens += ActivityScenario.launch(MainActivity::class.java)

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(
            hasText(application.getString(R.string.support_thanks)),
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        )
        assertEquals(expected = listOf(Tip.Large), actual = googlePlay.boughtTips)
    }

    private fun openMainScreen(googlePlay: FakeGooglePlay): ActivityScenario<MainActivity> {
        application.newTipShop = googlePlay::connect
        val screen = ActivityScenario.launch(MainActivity::class.java)
        openedScreens += screen
        composeTestRule.waitUntilAtLeastOneExists(
            hasText(tipLabel(OFFERS.first().formattedPrice)),
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        )
        return screen
    }

    private fun closeMainScreen(screen: ActivityScenario<MainActivity>) {
        openedScreens -= screen
        screen.close()
    }

    private fun tipLabel(formattedPrice: String): String = application.getString(R.string.support_tip, formattedPrice)

    private companion object {
        val OFFERS =
            listOf(
                TipOffer(tip = Tip.Small, formattedPrice = "¥100"),
                TipOffer(tip = Tip.Medium, formattedPrice = "¥500"),
                TipOffer(tip = Tip.Large, formattedPrice = "¥1,000"),
            )
    }
}
