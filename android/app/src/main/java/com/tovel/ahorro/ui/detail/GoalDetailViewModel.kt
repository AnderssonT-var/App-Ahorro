package com.tovel.ahorro.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tovel.ahorro.R
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.ToggleResult
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Cell
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.FreeLimits
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.Milestone
import com.tovel.ahorro.domain.PaceStatus
import com.tovel.ahorro.domain.Planning
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.RecalculationResult
import com.tovel.ahorro.domain.Streak
import com.tovel.ahorro.domain.StreakInfo
import com.tovel.ahorro.ui.navigation.DetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailState(
    val loaded: Boolean = false,
    val goal: Goal? = null,
    val currency: AppCurrency = AppCurrency.DEFAULT,
    val isPro: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val streak: StreakInfo = StreakInfo(0, 0, 0),
    val pace: PaceStatus = PaceStatus.NoDeadline,
    val activeGoals: Int = 0,
)

sealed interface DetailEvent {
    data class Undoable(val message: Int, val undo: suspend () -> Unit) : DetailEvent
    data class Message(val message: Int) : DetailEvent
    data class NeedsPro(val feature: ProFeature) : DetailEvent
    data class Duplicated(val goalId: Long) : DetailEvent
    data object Deleted : DetailEvent
}

@HiltViewModel
class GoalDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: GoalRepository,
    private val settings: SettingsStore,
    private val billing: BillingRepository,
    private val time: TimeProvider,
    private val work: com.tovel.ahorro.work.WorkScheduler,
) : ViewModel() {
    val goalId: Long = savedState.toRoute<DetailRoute>().goalId

    val state: StateFlow<DetailState> = combine(
        repository.goal(goalId),
        settings.settings,
        billing.isPro,
        repository.activeGoalCount,
    ) { goal, prefs, pro, active ->
        val today = time.today()
        DetailState(
            loaded = true,
            goal = goal,
            currency = prefs.currency,
            isPro = pro || prefs.proCached,
            today = today,
            streak = Streak.compute(goal?.savingDays.orEmpty(), today),
            pace = Planning.weeklyPace(goal?.remainingCents ?: 0, today, goal?.deadline),
            activeGoals = active,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    private val _celebration = MutableStateFlow<Milestone?>(null)
    val celebration: StateFlow<Milestone?> = _celebration.asStateFlow()

    init {
        // Hitos: la animación se muestra solo la primera vez que se alcanza cada uno.
        viewModelScope.launch {
            repository.goal(goalId).collect { goal ->
                goal ?: return@collect
                val newly = Milestone.newlyReached(goal.savedCents, goal.targetCents, goal.milestonesSeen)
                if (newly != null) {
                    _celebration.value = newly
                    repository.markMilestonesSeen(goal.id, Milestone.reachedMask(goal.savedCents, goal.targetCents))
                }
            }
        }
    }

    fun dismissCelebration() {
        _celebration.value = null
    }

    private val isPro: Boolean get() = state.value.isPro

    fun toggleCell(cell: Cell) {
        viewModelScope.launch {
            when (val result = repository.toggleCell(goalId, cell.id)) {
                is ToggleResult.Checked -> _events.trySend(
                    DetailEvent.Undoable(R.string.snack_cell_checked) {
                        repository.deleteDeposit(result.depositId)
                    },
                )
                is ToggleResult.Unchecked -> _events.trySend(
                    DetailEvent.Undoable(R.string.snack_cell_unchecked) {
                        repository.restoreDeposit(result.removed)
                    },
                )
                ToggleResult.NotFound -> Unit
            }
        }
    }

    /** Marca la siguiente casilla pendiente (botón flotante «Marcar siguiente»). */
    fun markNext() {
        state.value.goal?.nextCell?.let { toggleCell(it) }
    }

    fun withdraw(amountCents: Long, note: String, date: LocalDate) {
        viewModelScope.launch {
            when (val r = repository.withdraw(goalId, amountCents, date, note)) {
                is com.tovel.ahorro.data.WithdrawResult.Ok ->
                    _events.trySend(DetailEvent.Undoable(R.string.snack_withdrawn) { repository.deleteDeposit(r.depositId) })
                is com.tovel.ahorro.data.WithdrawResult.TooMuch -> _events.trySend(DetailEvent.Message(R.string.withdraw_too_much))
            }
        }
    }

    // ---------- Recordatorios ----------

    fun canAddReminder(): Boolean {
        val count = state.value.goal?.reminders?.size ?: 0
        if (count >= com.tovel.ahorro.domain.FREE_REMINDERS_PER_GOAL && !isPro) {
            _events.trySend(DetailEvent.NeedsPro(ProFeature.MORE_REMINDERS))
            return false
        }
        return true
    }

    fun addReminder(daysMask: Int, minuteOfDay: Int) {
        viewModelScope.launch {
            repository.addReminder(goalId, daysMask, minuteOfDay)
            work.rescheduleGoalReminders()
            _events.trySend(DetailEvent.Message(R.string.snack_reminder_added))
        }
    }

    fun setReminderEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setReminderEnabled(id, enabled)
            work.rescheduleGoalReminders()
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
            work.rescheduleGoalReminders()
            _events.trySend(DetailEvent.Message(R.string.snack_reminder_deleted))
        }
    }

    fun quickDeposit(amountCents: Long) {
        viewModelScope.launch {
            val id = repository.addDeposit(goalId, amountCents, DepositType.QUICK, time.today(), null)
            _events.trySend(DetailEvent.Undoable(R.string.snack_deposit_added) { repository.deleteDeposit(id) })
        }
    }

    fun addManual(amountCents: Long, note: String, date: LocalDate) {
        viewModelScope.launch {
            val id = repository.addDeposit(goalId, amountCents, DepositType.MANUAL, date, note)
            _events.trySend(DetailEvent.Undoable(R.string.snack_deposit_added) { repository.deleteDeposit(id) })
        }
    }

    fun editDeposit(deposit: Deposit, amountCents: Long, note: String, date: LocalDate) {
        viewModelScope.launch {
            repository.updateDeposit(deposit.id, amountCents, date, note)
            _events.trySend(DetailEvent.Message(R.string.snack_deposit_updated))
        }
    }

    fun deleteDeposit(deposit: Deposit) {
        viewModelScope.launch {
            val removed = repository.deleteDeposit(deposit.id) ?: return@launch
            _events.trySend(DetailEvent.Undoable(R.string.snack_deposit_deleted) { repository.restoreDeposit(removed) })
        }
    }

    fun undo(action: suspend () -> Unit) {
        viewModelScope.launch { action() }
    }

    /** Devuelve el resultado para que el diálogo muestre el error si la meta es menor que lo ahorrado. */
    fun recalculate(newTargetCents: Long, onResult: (RecalculationResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.recalculate(goalId, newTargetCents, state.value.currency)
            if (result is RecalculationResult.Ok) _events.trySend(DetailEvent.Message(R.string.snack_recalculated))
            onResult(result)
        }
    }

    fun setArchived(archived: Boolean) {
        viewModelScope.launch {
            if (!archived && !FreeLimits.canCreateGoal(repository.countActive(), isPro)) {
                _events.trySend(DetailEvent.NeedsPro(ProFeature.UNLIMITED_GOALS))
                return@launch
            }
            repository.setArchived(goalId, archived)
            _events.trySend(DetailEvent.Message(if (archived) R.string.snack_archived else R.string.snack_unarchived))
        }
    }

    fun duplicate(copyName: String) {
        viewModelScope.launch {
            if (!FreeLimits.canCreateGoal(repository.countActive(), isPro)) {
                _events.trySend(DetailEvent.NeedsPro(ProFeature.UNLIMITED_GOALS))
                return@launch
            }
            val id = repository.duplicate(goalId, copyName) ?: return@launch
            _events.trySend(DetailEvent.Duplicated(id))
        }
    }

    fun delete() {
        viewModelScope.launch {
            repository.delete(goalId)
            _events.trySend(DetailEvent.Deleted)
        }
    }

    fun requirePro(feature: ProFeature): Boolean {
        if (!isPro) _events.trySend(DetailEvent.NeedsPro(feature))
        return isPro
    }

    fun addSchedule(amountCents: Long, frequency: Frequency, start: LocalDate, note: String) {
        if (!requirePro(ProFeature.SCHEDULED)) return
        viewModelScope.launch {
            repository.addSchedule(goalId, amountCents, frequency, start, note)
            repository.processSchedules()
            _events.trySend(DetailEvent.Message(R.string.snack_schedule_saved))
        }
    }

    fun updateSchedule(id: Long, amountCents: Long, frequency: Frequency, start: LocalDate, note: String) {
        if (!requirePro(ProFeature.SCHEDULED)) return
        viewModelScope.launch {
            repository.updateSchedule(id, amountCents, frequency, start, note)
            repository.processSchedules()
            _events.trySend(DetailEvent.Message(R.string.snack_schedule_saved))
        }
    }

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        if (enabled && !requirePro(ProFeature.SCHEDULED)) return
        viewModelScope.launch { repository.setScheduleEnabled(id, enabled) }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch { repository.deleteSchedule(id) }
    }
}
