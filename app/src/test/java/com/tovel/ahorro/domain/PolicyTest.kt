package com.tovel.ahorro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PolicyTest {
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun freeLimits() {
        assertTrue(FreeLimits.canCreateGoal(0, isPro = false))
        assertTrue(FreeLimits.canCreateGoal(1, isPro = false))
        assertFalse(FreeLimits.canCreateGoal(2, isPro = false))
        assertTrue(FreeLimits.canCreateGoal(50, isPro = true))
        assertTrue(FreeLimits.canUseTheme(GoalTheme.SAGE, false))
        assertTrue(FreeLimits.canUseTheme(GoalTheme.OCEAN, false))
        assertFalse(FreeLimits.canUseTheme(GoalTheme.BERRY, false))
        assertTrue(FreeLimits.canUseTheme(GoalTheme.BERRY, true))
        assertEquals(2, GoalTheme.entries.count { it.isFree })
        ProFeature.entries.forEach {
            assertFalse(FreeLimits.canUse(it, false))
            assertTrue(FreeLimits.canUse(it, true))
        }
        assertTrue(FreeLimits.showAds(false))
        assertFalse(FreeLimits.showAds(true))
    }

    @Test
    fun reminder_afterThreshold_onlyOncePerDay() {
        val last = today.minusDays(3)
        assertTrue(ReminderPolicy.shouldRemind(true, true, last, null, today, 2, null))
        assertFalse(ReminderPolicy.shouldRemind(true, true, last, null, today, 2, today))
        assertTrue(ReminderPolicy.shouldRemind(true, true, last, null, today, 2, today.minusDays(1)))
        assertFalse(ReminderPolicy.shouldRemind(true, true, today.minusDays(1), null, today, 2, null))
        assertFalse(ReminderPolicy.shouldRemind(false, true, last, null, today, 2, null))
        assertFalse(ReminderPolicy.shouldRemind(true, false, last, null, today, 2, null))
        assertTrue(ReminderPolicy.shouldRemind(true, true, null, today.minusDays(5), today, 3, null))
        assertFalse(ReminderPolicy.shouldRemind(true, true, null, null, today, 3, null))
    }

    @Test
    fun milestones() {
        val target = 1_000L
        assertNull(Milestone.newlyReached(499, target, 0))
        assertEquals(Milestone.HALF, Milestone.newlyReached(500, target, 0))
        assertEquals(Milestone.THREE_QUARTERS, Milestone.newlyReached(800, target, Milestone.HALF.bit))
        assertEquals(Milestone.DONE, Milestone.newlyReached(1_000, target, 0))
        assertNull(Milestone.newlyReached(1_000, target, 7))
        assertEquals(3, Milestone.reachedMask(750, target))
        assertEquals(500L, Milestone.HALF.amountCents(target))
        assertEquals(76L, Milestone.THREE_QUARTERS.amountCents(101))
    }
}
