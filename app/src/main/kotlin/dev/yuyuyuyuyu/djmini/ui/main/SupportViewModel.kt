package dev.yuyuyuyuyu.djmini.ui.main

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import dev.yuyuyuyuyu.djmini.support.TipResult
import dev.yuyuyuyuyu.djmini.support.TipShop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SupportViewModel(
    private val tipShop: TipShop,
) : ViewModel(tipShop) {
    private val mutableUiState = MutableStateFlow(SupportUiState(offers = TipOffers.Loading, lastResult = null))
    val uiState: StateFlow<SupportUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val offers = tipShop.offers()
            mutableUiState.update {
                it.copy(offers = if (offers.isEmpty()) TipOffers.Unavailable else TipOffers.Available(offers))
            }
        }
        viewModelScope.launch {
            tipShop.results.collect { result -> mutableUiState.update { it.copy(lastResult = result) } }
        }
    }

    fun tip(
        activity: Activity,
        tip: Tip,
    ) {
        tipShop.buy(activity = activity, tip = tip)
    }
}

data class SupportUiState(
    val offers: TipOffers,
    val lastResult: TipResult?,
)

sealed interface TipOffers {
    data object Loading : TipOffers

    data object Unavailable : TipOffers

    data class Available(
        val offers: List<TipOffer>,
    ) : TipOffers
}
