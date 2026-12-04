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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeState(
    val loading: Boolean = true,
    val active: List<GoalSummary> = emptyList(),
    val archived: List<GoalSummary> = emptyList(),
    val currency: AppCurrency = AppCurrency.DEFAULT,
    val isPro: Boolean = false,
    val showBanner: Boolean = false,
) {
    val totalSaved: Long get() = active.sumOf { it.savedCents }
    val totalTarget: Long get() = active.sumOf { it.targetCents }
    val canCreate: Boolean get() = FreeLimits.canCreateGoal(active.size, isPro)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: GoalRepository,
    settings: SettingsStore,
    billing: BillingRepository,
    ads: AdsController,
) : ViewModel() {
    val bannerAdUnitId: String = ads.bannerAdUnitId

    val state: StateFlow<HomeState> = combine(
        repository.summaries,
        settings.settings,
        billing.isPro,
        ads.canShowAds,
    ) { goals, prefs, pro, canShowAds ->
        val isPro = pro || prefs.proCached
        HomeState(
            loading = false,
            active = goals.filter { !it.archived },
            archived = goals.filter { it.archived },
            currency = prefs.currency,
            isPro = isPro,
            showBanner = FreeLimits.showAds(isPro) && canShowAds,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}
