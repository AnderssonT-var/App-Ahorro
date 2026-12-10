package com.tovel.ahorro.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.backup.GoogleBackupManager
import com.tovel.ahorro.data.backup.GoogleResult
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.FreeLimits
import com.tovel.ahorro.domain.GoalCategory
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.work.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeEvent {
    data class OpenConsent(val intent: android.app.PendingIntent) : HomeEvent
    data object GoogleConnected : HomeEvent
    data object GoogleFailed : HomeEvent
}

data class HomeState(
    val loading: Boolean = true,
    val active: List<GoalSummary> = emptyList(),
    val archived: List<GoalSummary> = emptyList(),
    val currency: AppCurrency = AppCurrency.DEFAULT,
    val isPro: Boolean = false,
    val showBanner: Boolean = false,
    val sharedAvailable: Boolean = false,
    val shared: List<SharedGoal> = emptyList(),
    val myUid: String? = null,
    val googleAccount: String? = null,
    val showGoogleCard: Boolean = false,
    val category: GoalCategory? = null,
) {
    /** Categorías presentes (los filtros solo aparecen si hay más de una). */
    val categories: List<GoalCategory> get() = GoalCategory.entries.filter { c -> active.any { it.category == c } }
    val visible: List<GoalSummary> get() = active.filter { category == null || it.category == category }
    val remainingTotal: Long get() = (totalTarget - totalSaved).coerceAtLeast(0)
    val percentTotal: Int get() = if (totalTarget <= 0) 0 else ((totalSaved.coerceAtMost(totalTarget) * 100) / totalTarget).toInt()

    val totalSaved: Long get() = active.sumOf { it.savedCents }
    val totalTarget: Long get() = active.sumOf { it.targetCents }
    val canCreate: Boolean get() = FreeLimits.canCreateGoal(active.size, isPro)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: GoalRepository,
    settings: SettingsStore,
    billing: BillingRepository,
    ads: AdsController,
    private val sharedRepository: SharedGoalsRepository,
    private val google: GoogleBackupManager,
    private val settingsStore: SettingsStore,
    private val work: WorkScheduler,
) : ViewModel() {
    private val category = MutableStateFlow<GoalCategory?>(null)
    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    fun setCategory(c: GoalCategory?) {
        category.value = c
    }

    fun hideGoogleCard() = viewModelScope.launch { settingsStore.setGoogleCardHidden(true) }

    fun connectGoogle() = viewModelScope.launch { handle(google.connect()) }

    fun onGoogleConsent(data: android.content.Intent?) = viewModelScope.launch { handle(google.onConsent(data)) }

    private suspend fun handle(result: GoogleResult) {
        when (result) {
            GoogleResult.Done -> {
                work.setGoogleBackup(true)
                _events.send(HomeEvent.GoogleConnected)
            }
            is GoogleResult.NeedsConsent -> _events.send(HomeEvent.OpenConsent(result.auth.intent))
            else -> _events.send(HomeEvent.GoogleFailed)
        }
    }

    val bannerAdUnitId: String = ads.bannerAdUnitId

    // Solo se conecta a Firebase si la persona ya usó las metas compartidas (eligió su nombre).
    private val sharedGoals = settings.settings.map { it.sharedName != null }.distinctUntilChanged()
        .flatMapLatest { used -> if (used && sharedRepository.isAvailable) sharedRepository.goals() else flowOf(emptyList()) }

    private val base = combine(
        repository.summaries,
        settings.settings,
        billing.isPro,
        ads.canShowAds,
        sharedGoals,
    ) { goals, prefs, pro, canShowAds, shared ->
        val isPro = pro || prefs.proCached
        HomeState(
            googleAccount = prefs.googleAccount,
            showGoogleCard = prefs.googleAccount == null && !prefs.googleCardHidden,
            sharedAvailable = sharedRepository.isAvailable,
            shared = shared,
            myUid = sharedRepository.myUid,
            loading = false,
            active = goals.filter { !it.archived },
            archived = goals.filter { it.archived },
            currency = prefs.currency,
            isPro = isPro,
            showBanner = FreeLimits.showAds(isPro) && canShowAds,
        )
    }

    val state: StateFlow<HomeState> = combine(base, category) { s, c ->
        s.copy(category = c?.takeIf { cat -> s.active.any { it.category == cat } })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}
