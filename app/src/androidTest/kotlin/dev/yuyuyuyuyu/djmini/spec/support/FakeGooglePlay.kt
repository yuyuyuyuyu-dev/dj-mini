package dev.yuyuyuyuyu.djmini.spec.support

import android.app.Activity
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import dev.yuyuyuyuyu.djmini.support.TipResult
import dev.yuyuyuyuyu.djmini.support.TipShop
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

class FakeGooglePlay(
    private val offers: List<TipOffer>,
    private val paymentMethod: PaymentMethod,
) {
    private val purchases = mutableListOf<Purchase>()
    private val openConnections = mutableListOf<Connection>()

    val boughtTips: List<Tip>
        get() = synchronized(this) { purchases.map { it.tip } }

    fun connect(): TipShop = synchronized(this) { Connection().also { openConnections += it } }

    fun payAtConvenienceStore() =
        synchronized(this) {
            purchases
                .filter { it.state == PurchaseState.Pending }
                .forEach { purchase ->
                    purchase.state = PurchaseState.Paid
                    openConnections.firstOrNull()?.let { settle(purchase = purchase, connection = it) }
                }
        }

    private fun sell(
        tip: Tip,
        connection: Connection,
    ) = synchronized(this) {
        val purchase =
            Purchase(
                tip = tip,
                state =
                    when (paymentMethod) {
                        PaymentMethod.Card -> PurchaseState.Paid
                        PaymentMethod.ConvenienceStore -> PurchaseState.Pending
                    },
            )
        purchases += purchase
        settle(purchase = purchase, connection = connection)
    }

    private fun settleOwnedPurchases(connection: Connection) =
        synchronized(this) {
            purchases.forEach { settle(purchase = it, connection = connection) }
        }

    private fun settle(
        purchase: Purchase,
        connection: Connection,
    ) {
        when (purchase.state) {
            PurchaseState.Pending -> {
                connection.updates.trySend(TipResult.Pending)
            }

            PurchaseState.Paid -> {
                purchase.state = PurchaseState.Consumed
                connection.updates.trySend(TipResult.Completed)
            }

            PurchaseState.Consumed -> {}
        }
    }

    private fun disconnect(connection: Connection) = synchronized(this) { openConnections -= connection }

    enum class PaymentMethod {
        Card,
        ConvenienceStore,
    }

    private enum class PurchaseState {
        Pending,
        Paid,
        Consumed,
    }

    private class Purchase(
        val tip: Tip,
        var state: PurchaseState,
    )

    private inner class Connection : TipShop {
        val updates = Channel<TipResult>(Channel.UNLIMITED)

        override val results: Flow<TipResult> =
            flow {
                settleOwnedPurchases(connection = this@Connection)
                emitAll(updates.receiveAsFlow())
            }

        override suspend fun offers(): List<TipOffer> = offers

        override fun buy(
            activity: Activity,
            tip: Tip,
        ) = sell(tip = tip, connection = this)

        override fun close() = disconnect(connection = this)
    }
}
