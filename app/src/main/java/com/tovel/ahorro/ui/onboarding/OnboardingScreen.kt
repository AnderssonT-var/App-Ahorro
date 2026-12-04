package com.tovel.ahorro.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.R
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.components.currencyNameRes
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val settings: SettingsStore) : ViewModel() {
    val currency: StateFlow<AppCurrency?> = settings.settings.map { it.currency }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun select(currency: AppCurrency) {
        viewModelScope.launch { settings.setCurrency(currency) }
    }

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            currency.value?.let { settings.setCurrency(it) }
            settings.setOnboardingDone(true)
            onDone()
        }
    }
}

@Composable
fun OnboardingScreen(onFinished: (createGoal: Boolean) -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val colors = LocalAhorroColors.current
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val currency by viewModel.currency.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(colors.bg).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().contentWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (pager.currentPage < 2) {
                    TextButton(onClick = { viewModel.finish { onFinished(false) } }, modifier = Modifier.testTag("onboarding_skip")) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> IntroPage(R.drawable.ic_savings, R.string.onboarding_1_title, R.string.onboarding_1_body)
                    1 -> IntroPage(R.drawable.ic_grid_view, R.string.onboarding_2_title, R.string.onboarding_2_body)
                    else -> CurrencyPage(selected = currency, onSelect = viewModel::select)
                }
            }
            PageDots(current = pager.currentPage, count = 3)
            Spacer(Modifier.height(16.dp))
            if (pager.currentPage < 2) {
                Button(
                    onClick = {
                        scope.launch {
                            if (reduce) {
                                pager.scrollToPage(pager.currentPage + 1)
                            } else {
                                pager.animateScrollToPage(
                                    pager.currentPage + 1,
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("onboarding_next"),
                ) { Text(stringResource(R.string.onboarding_next)) }
                Spacer(Modifier.height(48.dp))
            } else {
                Button(
                    onClick = { viewModel.finish { onFinished(true) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("onboarding_create"),
                ) { Text(stringResource(R.string.onboarding_create_first)) }
                TextButton(
                    onClick = { viewModel.finish { onFinished(false) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_later"),
                ) { Text(stringResource(R.string.onboarding_later)) }
            }
        }
    }
}

@Composable
private fun IntroPage(icon: Int, title: Int, body: Int) {
    val colors = LocalAhorroColors.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(120.dp).clip(CircleShape).background(colors.surface2), contentAlignment = Alignment.Center) {
            AppIcon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.accent)
        }
        Spacer(Modifier.height(32.dp))
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, color = colors.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = colors.muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CurrencyPage(selected: AppCurrency?, onSelect: (AppCurrency) -> Unit) {
    val colors = LocalAhorroColors.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
        Text(stringResource(R.string.onboarding_3_title), style = MaterialTheme.typography.headlineMedium, color = colors.text)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.onboarding_3_body), style = MaterialTheme.typography.bodyLarge, color = colors.muted)
        Spacer(Modifier.height(16.dp))
        Column(Modifier.selectableGroup()) {
            AppCurrency.entries.forEach { currency ->
                val isSelected = currency == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) colors.surface2 else Color.Transparent)
                        .selectable(selected = isSelected, onClick = { onSelect(currency) }, role = Role.RadioButton)
                        .padding(horizontal = 8.dp)
                        .testTag("currency_${currency.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(currencyNameRes(currency)), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                }
            }
        }
    }
}

@Composable
private fun PageDots(current: Int, count: Int) {
    val colors = LocalAhorroColors.current
    val description = stringResource(R.string.onboarding_page, current + 1, count)
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            Box(
                Modifier.padding(4.dp).size(if (i == current) 10.dp else 8.dp).clip(CircleShape)
                    .background(if (i == current) colors.accent else colors.surface2),
            )
        }
    }
}
