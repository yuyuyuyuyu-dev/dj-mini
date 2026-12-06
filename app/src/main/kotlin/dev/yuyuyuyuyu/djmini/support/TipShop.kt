package dev.yuyuyuyuyu.djmini.support

import android.app.Activity
import kotlinx.coroutines.flow.Flow

interface TipShop : AutoCloseable {
    val results: Flow<TipResult>

    suspend fun offers(): List<TipOffer>

    fun buy(
        activity: Activity,
        tip: Tip,
    )
}

enum class Tip(
    val productId: String,
) {
    Small("tip_small"),
    Medium("tip_medium"),
    Large("tip_large"),
}

data class TipOffer(
    val tip: Tip,
    val formattedPrice: String,
)

enum class TipResult {
    Pending,
    Completed,
}
