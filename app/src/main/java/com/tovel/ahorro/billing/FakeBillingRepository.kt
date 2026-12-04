package com.tovel.ahorro.billing

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Facturación falsa para pruebas: simula cada resultado posible de Play sin
 * conexión. [nextOutcome] decide qué pasa con la siguiente compra.
 */
class FakeBillingRepository(
    initialPro: Boolean = false,
    var priceText: String? = "US$2.99",
) : BillingRepository {
    enum class Outcome { SUCCESS, PENDING, CANCEL, ERROR, OFFLINE }

    var nextOutcome: Outcome = Outcome.SUCCESS
    var ownedOnServer: Boolean = initialPro
    var pendingOnServer: Boolean = false
    var offline: Boolean = false
    var acknowledgeCalls: Int = 0
        private set

    private val _isPro = MutableStateFlow(initialPro)
    override val isPro: StateFlow<Boolean> = _isPro.asStateFlow()
    private val _price = MutableStateFlow(priceText)
    override val price: StateFlow<String?> = _price.asStateFlow()
    private val _state = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    override val purchaseState: StateFlow<PurchaseState> = _state.asStateFlow()

    override suspend fun refresh() {
        if (offline) return
        _price.value = priceText
        _isPro.value = ownedOnServer
    }

    override fun launchPurchase(activity: Activity) = purchase()

    /** Igual que [launchPurchase] pero sin Activity, para pruebas unitarias. */
    fun purchase() {
        _state.value = when (nextOutcome) {
            Outcome.SUCCESS -> {
                ownedOnServer = true
                acknowledgeCalls++
                _isPro.value = true
                PurchaseState.Purchased
            }
            Outcome.PENDING -> {
                pendingOnServer = true
                PurchaseState.Pending
            }
            Outcome.CANCEL -> PurchaseState.Cancelled
            Outcome.ERROR -> PurchaseState.Error(6)
            Outcome.OFFLINE -> PurchaseState.Offline
        }
    }

    /** Simula que una compra pendiente se completa (por ejemplo, pago en efectivo). */
    fun completePending() {
        if (pendingOnServer) {
            pendingOnServer = false
            ownedOnServer = true
        }
    }

    /** Simula un reembolso hecho desde Play. */
    fun refund() {
        ownedOnServer = false
    }

    override suspend fun restore(): RestoreResult {
        if (offline) return RestoreResult.OFFLINE
        _isPro.value = ownedOnServer
        return when {
            ownedOnServer -> RestoreResult.RESTORED
            pendingOnServer -> RestoreResult.PENDING
            else -> RestoreResult.NOTHING_TO_RESTORE
        }
    }

    override fun clearPurchaseState() {
        _state.value = PurchaseState.Idle
    }
}
