package com.tovel.ahorro.billing

import android.app.Activity
import android.content.Context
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
import com.android.billingclient.api.queryPurchasesAsync
import com.tovel.ahorro.BuildConfig
import com.tovel.ahorro.core.ApplicationScope
import com.tovel.ahorro.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Google Play Billing para la compra única no consumible "ahorro_pro".
 * Maneja: reconocimiento (acknowledge), compra pendiente, cancelada, error y
 * sin conexión. El estado Pro se guarda en caché local y se revalida con
 * queryPurchases cada vez que se abre la app.
 */
@Singleton
class PlayBillingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val settings: SettingsStore,
    @ApplicationScope private val scope: CoroutineScope,
) : BillingRepository {

    private val productId = BuildConfig.PRO_PRODUCT_ID
    private val _isPro = MutableStateFlow(false)
    override val isPro: StateFlow<Boolean> = _isPro.asStateFlow()
    private val _price = MutableStateFlow<String?>(null)
    override val price: StateFlow<String?> = _price.asStateFlow()
    private val _state = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    override val purchaseState: StateFlow<PurchaseState> = _state.asStateFlow()

    private var productDetails: ProductDetails? = null
    private val connectMutex = Mutex()

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> scope.launch { handlePurchases(purchases.orEmpty(), fromFlow = true) }
            BillingClient.BillingResponseCode.USER_CANCELED -> _state.value = PurchaseState.Cancelled
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.value = PurchaseState.AlreadyOwned
                scope.launch { refresh() }
            }
            else -> _state.value = result.toErrorState()
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch { _isPro.value = settings.current().proCached }
    }

    private suspend fun ensureConnected(): BillingResult = connectMutex.withLock {
        if (client.isReady) return BillingResult.newBuilder().setResponseCode(BillingClient.BillingResponseCode.OK).build()
        suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result)
                }

                override fun onBillingServiceDisconnected() {
                    // enableAutoServiceReconnection reconecta en la siguiente llamada.
                }
            })
        }
    }

    override suspend fun refresh() {
        val connection = ensureConnected()
        if (connection.responseCode != BillingClient.BillingResponseCode.OK) {
            // Sin conexión: se mantiene el valor en caché.
            return
        }
        loadProduct()
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        )
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            handlePurchases(result.purchasesList, fromFlow = false)
        }
    }

    private suspend fun loadProduct() {
        if (productDetails != null) return
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            ).build()
        val details = suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { result, queryResult ->
                val found = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryResult.productDetailsList.firstOrNull { it.productId == productId }
                } else {
                    null
                }
                if (cont.isActive) cont.resume(found)
            }
        }
        productDetails = details
        _price.value = details?.oneTimePurchaseOfferDetails?.formattedPrice
    }

    override fun launchPurchase(activity: Activity) {
        scope.launch {
            _state.value = PurchaseState.Connecting
            val connection = ensureConnected()
            if (connection.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.value = connection.toErrorState()
                return@launch
            }
            loadProduct()
            val details = productDetails
            if (details == null) {
                _state.value = PurchaseState.Unavailable
                return@launch
            }
            val offerToken = details.oneTimePurchaseOfferDetails?.offerToken
            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).apply {
                if (offerToken != null) setOfferToken(offerToken)
            }.build()
            val flowParams = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(productParams)).build()
            _state.value = PurchaseState.Purchasing
            activity.runOnUiThread {
                val result = client.launchBillingFlow(activity, flowParams)
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    _state.value = if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                        scope.launch { refresh() }
                        PurchaseState.AlreadyOwned
                    } else {
                        result.toErrorState()
                    }
                }
            }
        }
    }

    override suspend fun restore(): RestoreResult {
        val connection = ensureConnected()
        if (connection.responseCode != BillingClient.BillingResponseCode.OK) {
            return if (connection.isOffline()) RestoreResult.OFFLINE else RestoreResult.ERROR
        }
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        )
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return if (result.billingResult.isOffline()) RestoreResult.OFFLINE else RestoreResult.ERROR
        }
        val mine = result.purchasesList.filter { productId in it.products }
        handlePurchases(result.purchasesList, fromFlow = false)
        return when {
            mine.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } -> RestoreResult.RESTORED
            mine.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> RestoreResult.PENDING
            else -> RestoreResult.NOTHING_TO_RESTORE
        }
    }

    override fun clearPurchaseState() {
        _state.value = PurchaseState.Idle
    }

    private suspend fun handlePurchases(purchases: List<Purchase>, fromFlow: Boolean) {
        val snapshots = purchases.map {
            PurchaseSnapshot(
                products = it.products,
                state = when (it.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> PurchaseSnapshot.State.PURCHASED
                    Purchase.PurchaseState.PENDING -> PurchaseSnapshot.State.PENDING
                    else -> PurchaseSnapshot.State.UNSPECIFIED
                },
                acknowledged = it.isAcknowledged,
                token = it.purchaseToken,
            )
        }
        val decision = PurchaseLogic.decide(productId, snapshots, fromFlow)
        decision.acknowledgeToken?.let { token ->
            val ack = client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build())
            // Si falla se reintenta en el próximo refresh (Play reembolsa si no se reconoce en 3 días).
            if (ack.responseCode != BillingClient.BillingResponseCode.OK && fromFlow) _state.value = ack.toErrorState()
        }
        decision.grantPro?.let { setPro(it) }
        decision.uiState?.let { if (_state.value !is PurchaseState.Error) _state.value = it }
    }

    private suspend fun setPro(value: Boolean) {
        _isPro.value = value
        settings.setProCached(value)
    }

    private fun BillingResult.isOffline(): Boolean = responseCode in setOf(
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
        BillingClient.BillingResponseCode.NETWORK_ERROR,
        BillingClient.BillingResponseCode.SERVICE_TIMEOUT,
    )

    private fun BillingResult.toErrorState(): PurchaseState = when {
        isOffline() -> PurchaseState.Offline
        responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> PurchaseState.Unavailable
        responseCode == BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> PurchaseState.Unavailable
        else -> PurchaseState.Error(responseCode)
    }
}
