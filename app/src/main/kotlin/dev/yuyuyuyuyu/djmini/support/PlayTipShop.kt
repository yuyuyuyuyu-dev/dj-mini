package dev.yuyuyuyuyu.djmini.support

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

class PlayTipShop(
    context: Context,
) : TipShop {
    private val purchaseUpdates = Channel<PurchaseUpdate>(Channel.UNLIMITED)
    private val billingClient =
        BillingClient
            .newBuilder(context.applicationContext)
            .setListener { result, purchases ->
                when (result.responseCode) {
                    BillingResponseCode.OK -> purchaseUpdates.trySend(PurchaseUpdate.Bought(purchases.orEmpty()))
                    BillingResponseCode.ITEM_ALREADY_OWNED -> purchaseUpdates.trySend(PurchaseUpdate.AlreadyOwned)
                }
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
    private val connectionMutex = Mutex()
    private var productDetailsById = emptyMap<String, ProductDetails>()

    override val results: Flow<TipResult> =
        flow {
            if (!connect()) return@flow
            settle(ownedPurchases())
            for (update in purchaseUpdates) {
                when (update) {
                    is PurchaseUpdate.Bought -> settle(update.purchases)
                    PurchaseUpdate.AlreadyOwned -> settle(ownedPurchases())
                }
            }
        }

    override suspend fun offers(): List<TipOffer> {
        productDetailsById = if (connect()) tipProductDetails().associateBy { it.productId } else emptyMap()
        return Tip.entries.mapNotNull { tip ->
            productDetailsById[tip.productId]?.oneTimePurchaseOfferDetails?.let { TipOffer(tip = tip, formattedPrice = it.formattedPrice) }
        }
    }

    override fun buy(
        activity: Activity,
        tip: Tip,
    ) {
        val productDetails = productDetailsById[tip.productId] ?: return
        val productDetailsParams =
            BillingFlowParams.ProductDetailsParams
                .newBuilder()
                .setProductDetails(productDetails)
                .apply { productDetails.oneTimePurchaseOfferDetails?.offerToken?.let(::setOfferToken) }
                .build()
        billingClient.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(productDetailsParams)).build(),
        )
    }

    override fun close() {
        purchaseUpdates.close()
        billingClient.endConnection()
    }

    private suspend fun connect(): Boolean =
        connectionMutex.withLock {
            billingClient.isReady ||
                suspendCancellableCoroutine { continuation ->
                    billingClient.startConnection(
                        object : BillingClientStateListener {
                            override fun onBillingSetupFinished(result: BillingResult) {
                                if (continuation.isActive) continuation.resume(result.responseCode == BillingResponseCode.OK)
                            }

                            override fun onBillingServiceDisconnected() = Unit
                        },
                    )
                }
        }

    private suspend fun tipProductDetails(): List<ProductDetails> {
        val products =
            Tip.entries.map {
                QueryProductDetailsParams.Product
                    .newBuilder()
                    .setProductId(it.productId)
                    .setProductType(ProductType.INAPP)
                    .build()
            }
        val response = billingClient.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(products).build())
        return if (response.billingResult.responseCode == BillingResponseCode.OK) response.productDetailsList.orEmpty() else emptyList()
    }

    private suspend fun ownedPurchases(): List<Purchase> {
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
        val response = billingClient.queryPurchasesAsync(params)
        return if (response.billingResult.responseCode == BillingResponseCode.OK) response.purchasesList else emptyList()
    }

    private suspend fun FlowCollector<TipResult>.settle(purchases: List<Purchase>) {
        val tipProductIds = Tip.entries.map { it.productId }.toSet()
        purchases
            .filter { purchase -> purchase.products.any { it in tipProductIds } }
            .forEach { purchase ->
                when (purchase.purchaseState) {
                    Purchase.PurchaseState.PENDING -> emit(TipResult.Pending)
                    Purchase.PurchaseState.PURCHASED -> if (consume(purchase)) emit(TipResult.Completed)
                }
            }
    }

    private suspend fun consume(purchase: Purchase): Boolean {
        val params = ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        return billingClient.consumePurchase(params).billingResult.responseCode == BillingResponseCode.OK
    }

    private sealed interface PurchaseUpdate {
        data class Bought(
            val purchases: List<Purchase>,
        ) : PurchaseUpdate

        data object AlreadyOwned : PurchaseUpdate
    }
}
