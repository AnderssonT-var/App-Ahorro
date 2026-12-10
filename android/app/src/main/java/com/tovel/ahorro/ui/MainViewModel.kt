package com.tovel.ahorro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.work.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppState(
    val onboardingDone: Boolean,
    val themeMode: ThemeMode,
    val isPro: Boolean,
    val biometricEnabled: Boolean,
    /** Color de acento y letra (los de Pro solo valen con Pro). */
    val accent: Int = 0,
    val font: Int = 0,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val billing: BillingRepository,
    private val repository: GoalRepository,
    private val work: WorkScheduler,
    private val time: TimeProvider,
) : ViewModel() {

    val state: StateFlow<AppState?> = combine(settings.settings, billing.isPro) { s, pro ->
        val isPro = pro || s.proCached
        AppState(
            s.onboardingDone,
            s.themeMode,
            isPro,
            s.biometricEnabled,
            accent = if (isPro) s.accent else 0,
            font = if (isPro) s.font else 0,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _pendingShared = MutableStateFlow<String?>(null)

    /** Meta compartida a abrir desde una notificación de aporte. */
    val pendingSharedGoal: StateFlow<String?> = _pendingShared.asStateFlow()

    fun openSharedFromNotification(goalId: String?) {
        if (!goalId.isNullOrBlank()) _pendingShared.value = goalId
    }

    fun consumePendingShared() {
        _pendingShared.value = null
    }

    private val _pendingGoal = MutableStateFlow<Long?>(null)

    /** Meta a abrir desde un recordatorio. */
    val pendingGoal: StateFlow<Long?> = _pendingGoal.asStateFlow()

    fun openGoalFromNotification(goalId: Long) {
        if (goalId > 0) _pendingGoal.value = goalId
    }

    fun consumePendingGoal() {
        _pendingGoal.value = null
    }

    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private var backgroundedAt: Long? = null

    init {
        viewModelScope.launch {
            val initial = settings.current()
            _locked.value = initial.biometricEnabled && initial.proCached
            settings.incrementLaunchCount()
            runCatching { billing.refresh() }
            val pro = billing.isPro.value || settings.current().proCached
            if (pro) repository.processSchedules()
            work.scheduleScheduledDeposits()
            work.setReminderEnabled(settings.current().remindersEnabled)
            work.rescheduleGoalReminders()
            work.setGoogleBackup(settings.current().googleAccount != null)
        }
        // Si Pro se pierde (reembolso), el bloqueo deja de exigirse.
        viewModelScope.launch {
            state.collect { s -> if (s != null && (!s.biometricEnabled || !s.isPro)) _locked.value = false }
        }
    }

    fun onBackground() {
        backgroundedAt = time.now().toEpochMilli()
    }

    fun onForeground() {
        val at = backgroundedAt ?: return
        backgroundedAt = null
        viewModelScope.launch {
            val s = state.first { it != null }!!
            if (s.biometricEnabled && s.isPro && time.now().toEpochMilli() - at > LOCK_AFTER_MS) _locked.value = true
        }
    }

    fun unlock() {
        _locked.value = false
    }

    companion object {
        const val LOCK_AFTER_MS = 30_000L
    }
}
