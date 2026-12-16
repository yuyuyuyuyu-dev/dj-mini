package dev.yuyuyuyuyu.djmini.nonspec.support

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import dev.yuyuyuyuyu.djmini.support.TipResult
import dev.yuyuyuyuyu.djmini.support.TipShop
import dev.yuyuyuyuyu.djmini.ui.main.MainScreen
import dev.yuyuyuyuyu.djmini.ui.main.SupportViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SupportTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun shouldShowAButtonWithThePriceFromGooglePlayForEachTip() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, resultOfBuying = TipResult.Completed)

        // Act
        showMainScreen(googlePlay)

        // Assert
        OFFERS.forEach { composeTestRule.onNodeWithText(tipLabel(it.formattedPrice)).performScrollTo().assertExists() }
    }

    @Test
    fun shouldBuyTheChosenTipAndThankTheUserWhenThePaymentGoesThrough() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, resultOfBuying = TipResult.Completed)
        showMainScreen(googlePlay)

        // Act
        composeTestRule.onNodeWithText(tipLabel("¥500")).performScrollTo().performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(hasText(context.getString(R.string.support_thanks)))
        assertEquals(expected = listOf(Tip.Medium), actual = googlePlay.boughtTips)
    }

    @Test
    fun shouldTellTheUserThatTheTipGoesThroughLaterWhenThePaymentIsPending() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = OFFERS, resultOfBuying = TipResult.Pending)
        showMainScreen(googlePlay)

        // Act
        composeTestRule.onNodeWithText(tipLabel("¥100")).performScrollTo().performClick()

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(hasText(context.getString(R.string.support_pending)))
        composeTestRule.onNodeWithText(context.getString(R.string.support_thanks)).assertDoesNotExist()
    }

    @Test
    fun shouldTellTheUserThatTipsAreUnavailableWhenGooglePlayOffersNone() {
        // Arrange
        val googlePlay = FakeGooglePlay(offers = emptyList(), resultOfBuying = TipResult.Completed)

        // Act
        showMainScreen(googlePlay)

        // Assert
        composeTestRule.waitUntilAtLeastOneExists(hasText(context.getString(R.string.support_unavailable)))
        OFFERS.forEach { composeTestRule.onNodeWithText(tipLabel(it.formattedPrice)).assertDoesNotExist() }
    }

    private fun showMainScreen(googlePlay: FakeGooglePlay) {
        val supportViewModel = SupportViewModel(tipShop = googlePlay)
        composeTestRule.setContent { MainScreen(supportViewModel = supportViewModel) }
        composeTestRule.waitUntilAtLeastOneExists(hasText(context.getString(R.string.support_title)))
    }

    private fun tipLabel(formattedPrice: String): String = context.getString(R.string.support_tip, formattedPrice)

    private class FakeGooglePlay(
        private val offers: List<TipOffer>,
        private val resultOfBuying: TipResult,
    ) : TipShop {
        private val pendingResults = Channel<TipResult>(Channel.UNLIMITED)
        val boughtTips = mutableListOf<Tip>()

        override val results: Flow<TipResult> = pendingResults.receiveAsFlow()

        override suspend fun offers(): List<TipOffer> = offers

        override fun buy(
            activity: Activity,
            tip: Tip,
        ) {
            boughtTips += tip
            pendingResults.trySend(resultOfBuying)
        }

        override fun close() = Unit
    }

    private companion object {
        val OFFERS =
            listOf(
                TipOffer(tip = Tip.Small, formattedPrice = "¥100"),
                TipOffer(tip = Tip.Medium, formattedPrice = "¥500"),
                TipOffer(tip = Tip.Large, formattedPrice = "¥1,000"),
            )
    }
}
