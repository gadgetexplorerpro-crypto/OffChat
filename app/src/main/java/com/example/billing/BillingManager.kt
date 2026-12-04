package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionStatusState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BillingManager(private val context: Context) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _subscriptionState = MutableStateFlow<SubscriptionStatusState>(SubscriptionStatusState.Checking)
    val subscriptionState: StateFlow<SubscriptionStatusState> = _subscriptionState.asStateFlow()

    private val _productDetails = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val productDetails: StateFlow<Map<String, ProductDetails>> = _productDetails.asStateFlow()

    private val _billingMessage = MutableStateFlow<String?>(null)
    val billingMessage: StateFlow<String?> = _billingMessage.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun connectAndSync() {
        if (billingClient.isReady) {
            querySubscriptions()
            queryActivePurchases()
            return
        }
        _subscriptionState.value = SubscriptionStatusState.Checking
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    querySubscriptions()
                    queryActivePurchases()
                } else {
                    _subscriptionState.value = SubscriptionStatusState.BillingUnavailable(
                        message = mapBillingError(billingResult.responseCode, billingResult.debugMessage),
                        responseCode = billingResult.responseCode
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingMessage.value = "Google Play Billing disconnected. Tap Restore to reconnect."
            }
        })
    }

    fun querySubscriptions() {
        if (!billingClient.isReady) return
        val products = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(SubscriptionPlan.MONTHLY.productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(SubscriptionPlan.YEARLY.productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val productDetailsList = productDetailsResult.productDetailsList
                _productDetails.value = productDetailsList.associateBy { it.productId }
            } else {
                _billingMessage.value = mapBillingError(billingResult.responseCode, billingResult.debugMessage)
            }
        }
    }

    fun queryActivePurchases() {
        if (!billingClient.isReady) {
            connectAndSync()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                processVerifiedPurchases(purchases)
            } else {
                _subscriptionState.value = SubscriptionStatusState.BillingUnavailable(
                    message = mapBillingError(billingResult.responseCode, billingResult.debugMessage),
                    responseCode = billingResult.responseCode
                )
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, plan: SubscriptionPlan) {
        if (!billingClient.isReady) {
            _billingMessage.value = "Google Play Billing is not ready on this device."
            connectAndSync()
            return
        }
        val details = _productDetails.value[plan.productId]
        if (details == null) {
            _billingMessage.value = "Subscription product '${plan.productId}' not yet returned by Google Play Console."
            querySubscriptions()
            return
        }

        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
            _billingMessage.value = "No active subscription offer found for ${plan.productId}."
            return
        }

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingMessage.value = mapBillingError(result.responseCode, result.debugMessage)
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    processVerifiedPurchases(purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingMessage.value = "Purchase cancelled."
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _billingMessage.value = "Subscription already owned. Syncing status..."
                queryActivePurchases()
            }
            else -> {
                _billingMessage.value = mapBillingError(billingResult.responseCode, billingResult.debugMessage)
            }
        }
    }

    private fun processVerifiedPurchases(purchases: List<Purchase>) {
        val relevant = purchases.filter { p ->
            p.products.any { it == SubscriptionPlan.MONTHLY.productId || it == SubscriptionPlan.YEARLY.productId }
        }
        if (relevant.isEmpty()) {
            _subscriptionState.value = SubscriptionStatusState.FreePreview
            return
        }

        val purchased = relevant.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        if (purchased != null) {
            if (!purchased.isAcknowledged) {
                acknowledgePurchase(purchased)
            }
            val productId = purchased.products.firstOrNull() ?: SubscriptionPlan.MONTHLY.productId
            if (!purchased.isAutoRenewing && isExpiredGraceCheck(purchased)) {
                _subscriptionState.value = SubscriptionStatusState.GracePeriodOrHold(
                    productId = productId,
                    reason = "Subscription cancelled or in grace period. Check Play Store."
                )
            } else {
                _subscriptionState.value = SubscriptionStatusState.Active(
                    productId = productId,
                    isAutoRenewing = purchased.isAutoRenewing,
                    purchaseTimeMillis = purchased.purchaseTime,
                    orderId = purchased.orderId
                )
            }
            return
        }

        val pending = relevant.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }
        if (pending != null) {
            _subscriptionState.value = SubscriptionStatusState.Pending(
                productId = pending.products.firstOrNull() ?: SubscriptionPlan.MONTHLY.productId
            )
            _billingMessage.value = "Payment pending confirmation from Google Play."
            return
        }

        _subscriptionState.value = SubscriptionStatusState.FreePreview
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        scope.launch {
            billingClient.acknowledgePurchase(params) { result ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _billingMessage.value = "OffChat Plus subscription verified and acknowledged."
                } else {
                    _billingMessage.value = "Acknowledgement pending: ${mapBillingError(result.responseCode, result.debugMessage)}"
                }
            }
        }
    }

    private fun isExpiredGraceCheck(purchase: Purchase): Boolean {
        val now = System.currentTimeMillis()
        val periodMs = if (purchase.products.contains(SubscriptionPlan.YEARLY.productId)) {
            366L * 24 * 3600_000L
        } else {
            32L * 24 * 3600_000L
        }
        return (now - purchase.purchaseTime) > periodMs
    }

    fun openManageSubscriptions(context: Context, productId: String? = null) {
        val url = if (productId != null) {
            "https://play.google.com/store/account/subscriptions?sku=$productId&package=${context.packageName}"
        } else {
            "https://play.google.com/store/account/subscriptions"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun clearMessage() {
        _billingMessage.value = null
    }

    fun destroy() {
        runCatching { billingClient.endConnection() }
    }

    private fun mapBillingError(code: Int, debug: String): String {
        return when (code) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing unavailable on this device ($debug)"
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE ->
                "Google Play Store service unavailable. Play Store verification requires connectivity."
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                "Subscription product not published in Play Console yet."
            BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
                "Billing configuration mismatch ($debug)"
            else -> "Billing error ($code): $debug"
        }
    }
}
