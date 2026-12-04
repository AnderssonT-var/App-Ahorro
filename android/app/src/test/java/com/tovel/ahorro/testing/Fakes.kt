package com.tovel.ahorro.testing

import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.core.WidgetUpdater
import com.tovel.ahorro.data.settings.AppSettings
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.work.WorkScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Reloj controlable: se puede avanzar días o cambiar de zona horaria. */
class FakeTime(
    var instant: Instant = Instant.parse("2026-12-04T15:00:00Z"),
    var zoneId: ZoneId = ZoneId.of("America/Guayaquil"),
) : TimeProvider {
    override fun now(): Instant = instant
    override fun zone(): ZoneId = zoneId
    fun plusDays(days: Long) {
        instant = instant.plusSeconds(days * 86_400)
    }
    fun setDay(day: LocalDate) {
        instant = day.atTime(10, 0).atZone(zoneId).toInstant()
    }
}

class FakeSettingsStore(initial: AppSettings = AppSettings(currency = AppCurrency.USD, currencyChosen = true)) : SettingsStore {
    val state = MutableStateFlow(initial)
    override val settings = state
    override suspend fun setOnboardingDone(done: Boolean) = state.update { it.copy(onboardingDone = done) }
    override suspend fun setCurrency(currency: AppCurrency) = state.update { it.copy(currency = currency, currencyChosen = true) }
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setBiometric(enabled: Boolean) = state.update { it.copy(biometricEnabled = enabled) }
    override suspend fun setReminders(enabled: Boolean) = state.update { it.copy(remindersEnabled = enabled) }
    override suspend fun setReminderDays(days: Int) = state.update { it.copy(reminderDays = days) }
    override suspend fun setLastReminderDay(day: LocalDate) = state.update { it.copy(lastReminderDay = day) }
    override suspend fun setProCached(isPro: Boolean) = state.update { it.copy(proCached = isPro) }
    override suspend fun incrementLaunchCount() = state.update { it.copy(launchCount = it.launchCount + 1) }
    override suspend fun setSharedName(name: String) = state.update { it.copy(sharedName = name) }
    override suspend fun setSharedSeenAt(epochMillis: Long) = state.update { it.copy(sharedSeenAt = epochMillis) }
}

class CountingWidgetUpdater : WidgetUpdater {
    var updates = 0
        private set
    override fun requestUpdate() {
        updates++
    }
}

class FakeWorkScheduler : WorkScheduler {
    var reminderEnabled: Boolean? = null
    var scheduled = 0
    override fun scheduleScheduledDeposits() {
        scheduled++
    }
    override fun runScheduledDepositsNow() = Unit
    override fun setReminderEnabled(enabled: Boolean) {
        reminderEnabled = enabled
    }
    override fun setSharedWatch(enabled: Boolean) = Unit
}
