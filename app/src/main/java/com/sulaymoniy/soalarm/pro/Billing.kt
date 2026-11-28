package com.sulaymoniy.soalarm.pro

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The SoAlarm Pro products, as set up in Play Console (see store/BILLING_SETUP.md). */
object ProProducts {
    const val MONTHLY = "soalarm_pro_monthly"
    const val YEARLY = "soalarm_pro_yearly"
    const val LIFETIME = "soalarm_pro_lifetime"
    val SUBSCRIPTIONS = listOf(MONTHLY, YEARLY)
    val ONE_TIME = listOf(LIFETIME)
}

/** A plan as the paywall shows it. [price] is Play's formatted price, e.g. "UZS 49,000". */
data class ProPlan(val productId: String, val price: String, val hasFreeTrial: Boolean)

/**
 * Buying SoAlarm Pro. The paywall talks only to this interface, so the store behind it can
 * change (Google Play now; Samsung's in-app purchase would be another implementation).
 * NOT CALLED YET: the beta gives everyone Pro (BuildConfig.BETA_ALL_PRO).
 */
interface Billing {
    val plans: StateFlow<List<ProPlan>>

    /** Connects and loads the plans and their prices. */
    suspend fun start(): Boolean

    /** Opens the store's purchase sheet. The result arrives through [ProStatus]. */
    fun buy(activity: Activity, productId: String)

    /** Checks the user's purchases again (also "Restore purchases") and updates [ProStatus]. */
    suspend fun restore()

    fun end()
}

/** Google Play Billing: subscriptions (monthly, yearly) and a one-time lifetime purchase. */
class PlayBilling(context: Context) : Billing {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _plans = MutableStateFlow<List<ProPlan>>(emptyList())
    override val plans: StateFlow<List<ProPlan>> = _plans.asStateFlow()
    private var details: Map<String, ProductDetails> = emptyMap()

    private val listener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch { handle(purchases) }
        }
    }

    private val client = BillingClient.newBuilder(app)
        .setListener(listener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    override suspend fun start(): Boolean {
        if (!connect()) return false
        details = loadDetails(ProProducts.SUBSCRIPTIONS, BillingClient.ProductType.SUBS) +
            loadDetails(ProProducts.ONE_TIME, BillingClient.ProductType.INAPP)
        _plans.value = details.values.map { d ->
            val offers = d.subscriptionOfferDetails
            val price = offers?.firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                ?: d.oneTimePurchaseOfferDetails?.formattedPrice.orEmpty()
            val trial = offers?.any { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } } == true
            ProPlan(d.productId, price, trial)
        }
        return true
    }

    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        val done = CompletableDeferred<Boolean>()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                done.complete(result.responseCode == BillingClient.BillingResponseCode.OK)
            }

            override fun onBillingServiceDisconnected() {
                if (!done.isCompleted) done.complete(false)
            }
        })
        return done.await()
    }

    private suspend fun loadDetails(ids: List<String>, type: String): Map<String, ProductDetails> {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(type).build() })
            .build()
        val result = client.queryProductDetails(params)
        return result.productDetailsList.orEmpty().associateBy { it.productId }
    }

    override fun buy(activity: Activity, productId: String) {
        val d = details[productId] ?: return
        val product = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).apply {
            // Subscriptions need an offer token (the base plan, with its free trial if any).
            d.subscriptionOfferDetails?.firstOrNull()?.offerToken?.let { setOfferToken(it) }
        }.build()
        client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(product)).build())
    }

    override suspend fun restore() {
        if (!connect()) return
        val all = mutableListOf<Purchase>()
        for (type in listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP)) {
            all += client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()).purchasesList
        }
        handle(all, replace = true)
    }

    /** Acknowledges new purchases (else Play refunds them after 3 days) and updates Pro. */
    private suspend fun handle(purchases: List<Purchase>, replace: Boolean = false) {
        val ours = ProProducts.SUBSCRIPTIONS + ProProducts.ONE_TIME
        var owned = false
        for (p in purchases) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED || p.products.none { it in ours }) continue
            owned = true
            if (!p.isAcknowledged) {
                val r = client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
                if (r.responseCode != BillingClient.BillingResponseCode.OK) Log.w("PlayBilling", "Acknowledge failed: ${r.responseCode}")
            }
        }
        // A restore that finds nothing turns Pro off (expired or refunded); a single update only turns it on.
        if (owned || replace) ProStatus.setPurchased(app, owned)
    }

    override fun end() {
        client.endConnection()
    }
}
