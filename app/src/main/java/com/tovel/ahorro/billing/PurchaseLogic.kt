package com.tovel.ahorro.billing

/** Lo mínimo de una compra de Play que necesita la lógica (fácil de construir en pruebas). */
data class PurchaseSnapshot(
    val products: List<String>,
    val state: State,
    val acknowledged: Boolean,
    val token: String,
) {
    enum class State { PURCHASED, PENDING, UNSPECIFIED }
}

/** Qué hacer con la lista de compras que devuelve Play. */
data class PurchaseDecision(
    /** null = no cambiar el estado Pro guardado. */
    val grantPro: Boolean?,
    /** Token que hay que reconocer (acknowledge) o null si no hace falta. */
    val acknowledgeToken: String?,
    /** Estado para la interfaz, solo cuando viene del flujo de compra. */
    val uiState: PurchaseState?,
)

object PurchaseLogic {
    /**
     * @param fromFlow true si viene de onPurchasesUpdated (compra en curso);
     * false si viene de queryPurchases (al abrir la app o al restaurar).
     */
    fun decide(productId: String, purchases: List<PurchaseSnapshot>, fromFlow: Boolean): PurchaseDecision {
        val mine = purchases.filter { productId in it.products }
        val purchased = mine.firstOrNull { it.state == PurchaseSnapshot.State.PURCHASED }
        return when {
            purchased != null -> PurchaseDecision(
                grantPro = true,
                acknowledgeToken = purchased.token.takeIf { !purchased.acknowledged },
                uiState = if (fromFlow) PurchaseState.Purchased else null,
            )
            mine.any { it.state == PurchaseSnapshot.State.PENDING } -> PurchaseDecision(
                // Una compra pendiente nunca concede Pro; al revalidar, quita un Pro sin compra real.
                grantPro = if (fromFlow) null else false,
                acknowledgeToken = null,
                uiState = if (fromFlow) PurchaseState.Pending else null,
            )
            // Desde el flujo, una lista vacía no revoca nada; al revalidar, sin compra = sin Pro (reembolso).
            else -> PurchaseDecision(grantPro = if (fromFlow) null else false, acknowledgeToken = null, uiState = null)
        }
    }
}
