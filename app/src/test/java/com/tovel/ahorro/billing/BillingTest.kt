package com.tovel.ahorro.billing

import com.tovel.ahorro.billing.PurchaseSnapshot.State
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseLogicTest {
    private val id = "ahorro_pro"
    private fun p(state: State, ack: Boolean = false, product: String = id) = PurchaseSnapshot(listOf(product), state, ack, "token-$state")

    @Test
    fun purchased_unacknowledged_grantsAndAcknowledges() {
        val d = PurchaseLogic.decide(id, listOf(p(State.PURCHASED)), fromFlow = true)
        assertEquals(true, d.grantPro)
        assertEquals("token-PURCHASED", d.acknowledgeToken)
        assertEquals(PurchaseState.Purchased, d.uiState)
    }

    @Test
    fun purchased_acknowledged_onRefresh_grantsWithoutAck() {
        val d = PurchaseLogic.decide(id, listOf(p(State.PURCHASED, ack = true)), fromFlow = false)
        assertEquals(true, d.grantPro)
        assertNull(d.acknowledgeToken)
        assertNull(d.uiState)
    }

    @Test
    fun pending_neverGrants() {
        val flow = PurchaseLogic.decide(id, listOf(p(State.PENDING)), fromFlow = true)
        assertNull(flow.grantPro)
        assertEquals(PurchaseState.Pending, flow.uiState)
        assertNull(flow.acknowledgeToken)
        val refresh = PurchaseLogic.decide(id, listOf(p(State.PENDING)), fromFlow = false)
        assertEquals(false, refresh.grantPro)
    }

    @Test
    fun refresh_withoutPurchase_revokesCachedPro() {
        assertEquals(false, PurchaseLogic.decide(id, emptyList(), fromFlow = false).grantPro)
        assertEquals(false, PurchaseLogic.decide(id, listOf(p(State.PURCHASED, product = "otro")), fromFlow = false).grantPro)
    }

    @Test
    fun flow_emptyList_changesNothing() {
        val d = PurchaseLogic.decide(id, emptyList(), fromFlow = true)
        assertNull(d.grantPro)
        assertNull(d.uiState)
    }

    @Test
    fun purchasedWinsOverPending() {
        val d = PurchaseLogic.decide(id, listOf(p(State.PENDING), p(State.PURCHASED)), fromFlow = false)
        assertEquals(true, d.grantPro)
    }
}

class FakeBillingTest {
    @Test
    fun success() = runTest {
        val billing = FakeBillingRepository()
        assertFalse(billing.isPro.value)
        billing.purchase()
        assertTrue(billing.isPro.value)
        assertEquals(PurchaseState.Purchased, billing.purchaseState.value)
        assertEquals(1, billing.acknowledgeCalls)
    }

    @Test
    fun pending_thenCompleted_thenRestore() = runTest {
        val billing = FakeBillingRepository().apply { nextOutcome = FakeBillingRepository.Outcome.PENDING }
        billing.purchase()
        assertFalse(billing.isPro.value)
        assertEquals(PurchaseState.Pending, billing.purchaseState.value)
        assertEquals(RestoreResult.PENDING, billing.restore())
        billing.completePending()
        assertEquals(RestoreResult.RESTORED, billing.restore())
        assertTrue(billing.isPro.value)
    }

    @Test
    fun cancelled_error_offline() = runTest {
        val billing = FakeBillingRepository()
        billing.nextOutcome = FakeBillingRepository.Outcome.CANCEL
        billing.purchase()
        assertEquals(PurchaseState.Cancelled, billing.purchaseState.value)
        billing.nextOutcome = FakeBillingRepository.Outcome.ERROR
        billing.purchase()
        assertTrue(billing.purchaseState.value is PurchaseState.Error)
        billing.nextOutcome = FakeBillingRepository.Outcome.OFFLINE
        billing.purchase()
        assertEquals(PurchaseState.Offline, billing.purchaseState.value)
        assertFalse(billing.isPro.value)
        billing.offline = true
        assertEquals(RestoreResult.OFFLINE, billing.restore())
    }

    @Test
    fun cachedPro_isRevalidatedOnRefresh() = runTest {
        val billing = FakeBillingRepository(initialPro = true)
        billing.refund()
        billing.refresh()
        assertFalse(billing.isPro.value)
    }

    @Test
    fun offline_keepsCachedValue() = runTest {
        val billing = FakeBillingRepository(initialPro = true).apply { offline = true }
        billing.refund()
        billing.refresh()
        assertTrue(billing.isPro.value)
    }
}
