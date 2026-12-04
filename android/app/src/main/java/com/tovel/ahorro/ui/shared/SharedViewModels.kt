package com.tovel.ahorro.ui.shared

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tovel.ahorro.R
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MoneyParser
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.shared.JoinResult
import com.tovel.ahorro.shared.NewSharedGoal
import com.tovel.ahorro.shared.SharedAlertChecker
import com.tovel.ahorro.shared.SharedError
import com.tovel.ahorro.shared.SharedException
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.ui.navigation.SharedDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@StringRes
fun sharedErrorRes(error: SharedError): Int = when (error) {
    SharedError.OFFLINE -> R.string.shared_error_offline
    SharedError.DENIED -> R.string.shared_error_denied
    SharedError.UNKNOWN -> R.string.shared_error_unknown
}

// ---------------------------------------------------------------- Crear

data class SharedCreateForm(
    val name: String = "",
    val amount: String = "",
    val theme: GoalTheme = GoalTheme.OCEAN,
    val icon: GoalIcon = GoalIcon.FLIGHT,
    val myName: String = "",
    val nameError: Boolean = false,
    val amountError: Boolean = false,
    val myNameError: Boolean = false,
    val saving: Boolean = false,
)

data class SharedCreateUi(
    val form: SharedCreateForm = SharedCreateForm(),
    val currency: AppCurrency = AppCurrency.DEFAULT,
    val askName: Boolean = true,
)

sealed interface SharedCreateEvent {
    data class Created(val goalId: String) : SharedCreateEvent
    data class Error(@StringRes val message: Int) : SharedCreateEvent
}

@HiltViewModel
class SharedCreateViewModel @Inject constructor(
    private val repository: SharedGoalsRepository,
    private val settings: SettingsStore,
    private val checker: SharedAlertChecker,
) : ViewModel() {
    private val form = MutableStateFlow(SharedCreateForm())
    private val events = Channel<SharedCreateEvent>(Channel.BUFFERED)
    val eventFlow: Flow<SharedCreateEvent> = events.receiveAsFlow()

    val ui: StateFlow<SharedCreateUi> = combine(form, settings.settings) { f, prefs ->
        SharedCreateUi(form = f, currency = prefs.currency, askName = prefs.sharedName == null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SharedCreateUi())

    fun setName(v: String) = form.update { it.copy(name = v.take(SharedRules.MAX_GOAL_NAME), nameError = false) }
    fun setAmount(v: String) = form.update { it.copy(amount = v, amountError = false) }
    fun setTheme(t: GoalTheme) = form.update { it.copy(theme = t) }
    fun setIcon(i: GoalIcon) = form.update { it.copy(icon = i) }
    fun setMyName(v: String) = form.update { it.copy(myName = v.take(SharedRules.MAX_NAME), myNameError = false) }

    fun create() {
        val f = form.value
        if (f.saving) return
        viewModelScope.launch {
            val prefs = settings.current()
            val name = f.name.trim().replace(Regex("\\s+"), " ")
            val cents = MoneyParser.parse(f.amount, prefs.currency)
            val myName = prefs.sharedName ?: SharedRules.cleanName(f.myName)
            val nameError = name.isEmpty()
            val amountError = cents == null || !SharedRules.validAmount(cents)
            val myNameError = myName == null
            if (nameError || amountError || myNameError) {
                form.update { it.copy(nameError = nameError, amountError = amountError, myNameError = myNameError) }
                return@launch
            }
            form.update { it.copy(saving = true) }
            try {
                val id = repository.create(NewSharedGoal(name, f.theme, f.icon, cents!!, prefs.currency), myName!!)
                if (prefs.sharedName == null) settings.setSharedName(myName)
                checker.markSeenNow()
                events.send(SharedCreateEvent.Created(id))
            } catch (e: SharedException) {
                events.send(SharedCreateEvent.Error(sharedErrorRes(e.error)))
            } finally {
                form.update { it.copy(saving = false) }
            }
        }
    }
}

// ---------------------------------------------------------------- Unirse (desde Inicio)

sealed interface JoinUiResult {
    data class Joined(val goalId: String, val already: Boolean) : JoinUiResult
    data class Failed(@StringRes val message: Int) : JoinUiResult
}

@HiltViewModel
class SharedJoinViewModel @Inject constructor(
    private val repository: SharedGoalsRepository,
    private val settings: SettingsStore,
    private val checker: SharedAlertChecker,
) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    val needsName: StateFlow<Boolean> = settings.settings.map { it.sharedName == null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    private val results = Channel<JoinUiResult>(Channel.BUFFERED)
    val resultFlow: Flow<JoinUiResult> = results.receiveAsFlow()

    fun join(code: String, typedName: String) {
        if (_busy.value) return
        viewModelScope.launch {
            val prefs = settings.current()
            val myName = prefs.sharedName ?: SharedRules.cleanName(typedName)
            if (myName == null) {
                results.send(JoinUiResult.Failed(R.string.shared_error_your_name))
                return@launch
            }
            _busy.value = true
            val result = repository.join(code, myName)
            _busy.value = false
            when (result) {
                is JoinResult.Joined -> {
                    if (prefs.sharedName == null) settings.setSharedName(myName)
                    checker.markSeenNow()
                    results.send(JoinUiResult.Joined(result.goalId, already = false))
                }
                is JoinResult.AlreadyMember -> results.send(JoinUiResult.Joined(result.goalId, already = true))
                JoinResult.InvalidCode -> results.send(JoinUiResult.Failed(R.string.shared_join_invalid))
                JoinResult.NotFound -> results.send(JoinUiResult.Failed(R.string.shared_join_not_found))
                JoinResult.Offline -> results.send(JoinUiResult.Failed(R.string.shared_join_offline))
            }
        }
    }
}

// ---------------------------------------------------------------- Detalle

data class SharedDetailUi(
    val loading: Boolean = true,
    val goal: SharedGoal? = null,
    val myUid: String? = null,
    val myName: String = "",
) {
    val isModerator: Boolean get() = goal?.isModerator(myUid) == true
}

sealed interface SharedDetailEvent {
    data class Contributed(val amountCents: Long, val contributionId: String) : SharedDetailEvent
    data class Message(@StringRes val message: Int, val arg: String? = null) : SharedDetailEvent
    data object Closed : SharedDetailEvent
}

@HiltViewModel
class SharedDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: SharedGoalsRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val goalId: String = savedState.toRoute<SharedDetailRoute>().goalId
    private val events = Channel<SharedDetailEvent>(Channel.BUFFERED)
    val eventFlow: Flow<SharedDetailEvent> = events.receiveAsFlow()

    val ui: StateFlow<SharedDetailUi> = combine(repository.goal(goalId), settings.settings) { g, prefs ->
        SharedDetailUi(loading = false, goal = g, myUid = repository.myUid, myName = prefs.sharedName.orEmpty())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SharedDetailUi())

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: SharedException) {
                events.send(SharedDetailEvent.Message(sharedErrorRes(e.error)))
            }
        }
    }

    fun contribute(cents: Long, note: String?) {
        if (!SharedRules.validAmount(cents)) return
        run {
            val name = settings.current().sharedName ?: ui.value.myName.ifBlank { "?" }
            val cleanNote = note?.trim()?.take(SharedRules.MAX_NOTE)?.takeIf { it.isNotEmpty() }
            val id = repository.contribute(goalId, cents, cleanNote, name)
            events.send(SharedDetailEvent.Contributed(cents, id))
        }
    }

    fun undoContribution(id: String) = run { repository.deleteContribution(goalId, id) }

    fun update(name: String, cents: Long) = run {
        repository.update(goalId, name.trim().take(SharedRules.MAX_GOAL_NAME), cents)
        events.send(SharedDetailEvent.Message(R.string.shared_edit_saved))
    }

    fun removeMember(uid: String, name: String) = run {
        repository.removeMember(goalId, uid)
        events.send(SharedDetailEvent.Message(R.string.shared_removed, name))
    }

    fun leave() = run {
        repository.leave(goalId)
        events.send(SharedDetailEvent.Message(R.string.shared_left))
        events.send(SharedDetailEvent.Closed)
    }

    fun delete() = run {
        repository.delete(goalId)
        events.send(SharedDetailEvent.Message(R.string.shared_deleted))
        events.send(SharedDetailEvent.Closed)
    }
}
