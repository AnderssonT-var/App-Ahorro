package com.tovel.ahorro.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.FreeLimits
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.shared.SharedGoalsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
) {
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
) : ViewModel() {
    val bannerAdUnitId: String = ads.bannerAdUnitId

    // Solo se conecta a Firebase si la persona ya usó las metas compartidas (eligió su nombre).
    private val sharedGoals = settings.settings.map { it.sharedName != null }.distinctUntilChanged()
        .flatMapLatest { used -> if (used && sharedRepository.isAvailable) sharedRepository.goals() else flowOf(emptyList()) }

    val state: StateFlow<HomeState> = combine(
        repository.summaries,
        settings.settings,
        billing.isPro,
        ads.canShowAds,
        sharedGoals,
    ) { goals, prefs, pro, canShowAds, shared ->
        val isPro = pro || prefs.proCached
        HomeState(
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}
