package com.tovel.ahorro.billing

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

/** Estado de la compra que ve la interfaz. */
sealed interface PurchaseState {
    data object Idle : PurchaseState
    data object Connecting : PurchaseState
    data object Purchasing : PurchaseState
    data object Pending : PurchaseState
    data object Purchased : PurchaseState
    data object Cancelled : PurchaseState
    data object Offline : PurchaseState
    data object AlreadyOwned : PurchaseState
    data object Unavailable : PurchaseState
    data class Error(val code: Int) : PurchaseState
}

enum class RestoreResult { RESTORED, NOTHING_TO_RESTORE, PENDING, OFFLINE, ERROR }

/**
 * Facturación detrás de una interfaz: [PlayBillingRepository] en producción y
 * [FakeBillingRepository] en las pruebas.
 */
interface BillingRepository {
    /** true si el usuario tiene Ahorro Pro (caché local, revalidada con Play al abrir). */
    val isPro: StateFlow<Boolean>

    /** Precio leído de Play, ya formateado ("US$2.99"). null mientras no se conoce. */
    val price: StateFlow<String?>

    val purchaseState: StateFlow<PurchaseState>

    /** Conecta y revalida las compras (queryPurchases). Se llama al abrir la app. */
    suspend fun refresh()

    fun launchPurchase(activity: Activity)

    suspend fun restore(): RestoreResult

    fun clearPurchaseState()
}
