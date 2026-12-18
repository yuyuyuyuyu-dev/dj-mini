package dev.yuyuyuyuyu.djmini.nonspec.support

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
import dev.yuyuyuyuyu.djmini.spec.support.FakeGooglePlay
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
    fun shouldShowAButtonWithThePriceFromGooglePlayForEachTip() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.Card)

        // Act
        openMainScreen(googlePlay)

        // Assert
        waitUntilShown(tipLabel(OFFERS.first().formattedPrice))
        OFFERS.forEach { composeTestRule.onNodeWithText(tipLabel(it.formattedPrice)).performScrollTo().assertExists() }
    }

    @Test
    fun shouldShowOnlyTheTipsThatGooglePlayOffers() {
        // Arrange
        val offered = listOf(OFFERS[0], OFFERS[2])
        val googlePlay = FakeGooglePlay(offers = offered, paymentMethod = FakeGooglePlay.PaymentMethod.Card)

        // Act
        openMainScreen(googlePlay)

        // Assert
        waitUntilShown(tipLabel(offered.first().formattedPrice))
        offered.forEach { composeTestRule.onNodeWithText(tipLabel(it.formattedPrice)).performScrollTo().assertExists() }
        composeTestRule.onNodeWithText(tipLabel(OFFERS[1].formattedPrice)).assertDoesNotExist()
    }

    @Test
    fun shouldTellTheUserThatTipsAreUnavailableWhenGooglePlayOffersNone() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = emptyList(), paymentMethod = FakeGooglePlay.PaymentMethod.Card)

        // Act
        openMainScreen(googlePlay)

        // Assert
        waitUntilShown(application.getString(R.string.support_unavailable))
        OFFERS.forEach { composeTestRule.onNodeWithText(tipLabel(it.formattedPrice)).assertDoesNotExist() }
    }

    @Test
    fun shouldShowNeitherThanksNorAPendingPaymentBeforeTheUserTips() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.Card)

        // Act
        openMainScreen(googlePlay)

        // Assert
        waitUntilShown(tipLabel(OFFERS.first().formattedPrice))
        composeTestRule.onNodeWithText(application.getString(R.string.support_thanks)).assertDoesNotExist()
        composeTestRule.onNodeWithText(application.getString(R.string.support_pending)).assertDoesNotExist()
    }

    @Test
    fun shouldTellTheUserThatTheTipGoesThroughOnceThePaymentIsCompleteWhenThePaymentIsPending() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.ConvenienceStore)
        openMainScreen(googlePlay)
        waitUntilTipCanBeChosen(formattedPrice = "$1.00")
        val tipButton = composeTestRule.onNodeWithText(tipLabel("$1.00")).performScrollTo()

        // Act
        tipButton.performClick()

        // Assert
        waitUntilShown(application.getString(R.string.support_pending))
        composeTestRule.onNodeWithText(application.getString(R.string.support_thanks)).assertDoesNotExist()
        assertEquals(expected = listOf(Tip.Small), actual = googlePlay.boughtTips)
    }

    @Test
    fun shouldThankTheUserWhenAPendingPaymentIsCompleteWhileDjMiniIsOpen() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.ConvenienceStore)
        openMainScreen(googlePlay)
        chooseTip(formattedPrice = "$1.00")
        waitUntilShown(application.getString(R.string.support_pending))

        // Act
        googlePlay.payAtConvenienceStore()

        // Assert
        waitUntilShown(application.getString(R.string.support_thanks))
        composeTestRule.onNodeWithText(application.getString(R.string.support_pending)).assertDoesNotExist()
    }

    @Test
    fun shouldStillTellTheUserThatTheTipGoesThroughLaterOnOpeningDjMiniAgainBeforeThePaymentIsComplete() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.ConvenienceStore)
        val screenWhereTheTipWasChosen = openMainScreen(googlePlay)
        chooseTip(formattedPrice = "$3.00")
        waitUntilShown(application.getString(R.string.support_pending))
        closeMainScreen(screenWhereTheTipWasChosen)

        // Act
        openMainScreen(googlePlay)

        // Assert
        waitUntilShown(application.getString(R.string.support_pending))
        composeTestRule.onNodeWithText(application.getString(R.string.support_thanks)).assertDoesNotExist()
    }

    @Test
    fun shouldLetTheUserTipAgainAfterATipGoesThrough() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, paymentMethod = FakeGooglePlay.PaymentMethod.Card)
        openMainScreen(googlePlay)
        chooseTip(formattedPrice = "$1.00")
        waitUntilShown(application.getString(R.string.support_thanks))
        val secondTipButton = composeTestRule.onNodeWithText(tipLabel("$5.00")).performScrollTo()

        // Act
        secondTipButton.performClick()

        // Assert
        assertEquals(expected = listOf(Tip.Small, Tip.Large), actual = googlePlay.boughtTips)
    }

    private fun openMainScreen(googlePlay: FakeGooglePlay): ActivityScenario<MainActivity> {
        application.newTipShop = googlePlay::connect
        val screen = ActivityScenario.launch(MainActivity::class.java)
        openedScreens += screen
        return screen
    }

    private fun closeMainScreen(screen: ActivityScenario<MainActivity>) {
        openedScreens -= screen
        screen.close()
    }

    private fun chooseTip(formattedPrice: String) {
        waitUntilTipCanBeChosen(formattedPrice = formattedPrice)
        composeTestRule.onNodeWithText(tipLabel(formattedPrice)).performScrollTo().performClick()
    }

    private fun waitUntilTipCanBeChosen(formattedPrice: String) {
        waitUntilShown(tipLabel(formattedPrice))
        composeTestRule.waitUntilDoesNotExist(
            hasText(application.getString(R.string.gemini_availability_checking)),
            timeoutMillis = 1.minutes.inWholeMilliseconds,
        )
    }

    private fun waitUntilShown(text: String) =
        composeTestRule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 1.minutes.inWholeMilliseconds)

    private fun tipLabel(formattedPrice: String): String = application.getString(R.string.support_tip, formattedPrice)

    private companion object {
        val OFFERS =
            listOf(
                TipOffer(tip = Tip.Small, formattedPrice = "$1.00"),
                TipOffer(tip = Tip.Medium, formattedPrice = "$3.00"),
                TipOffer(tip = Tip.Large, formattedPrice = "$5.00"),
            )
    }
}
