package com.tovel.ahorro.ui.pro

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tovel.ahorro.R
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.billing.PurchaseState
import com.tovel.ahorro.billing.RestoreResult
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.navigation.ProRoute
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProUi(val isPro: Boolean = false, val price: String? = null, val purchase: PurchaseState = PurchaseState.Idle)

@HiltViewModel
class ProViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val billing: BillingRepository,
    settings: SettingsStore,
) : ViewModel() {
    val highlighted: ProFeature? = savedState.toRoute<ProRoute>().feature?.let { runCatching { ProFeature.valueOf(it) }.getOrNull() }

    val ui: StateFlow<ProUi> = combine(billing.isPro, billing.price, billing.purchaseState, settings.settings) {
            pro,
            price,
            purchase,
            prefs,
        ->
        ProUi(pro || prefs.proCached, price, purchase)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProUi())

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    init {
        billing.clearPurchaseState()
        viewModelScope.launch { runCatching { billing.refresh() } }
    }

    fun buy(activity: Activity) = billing.launchPurchase(activity)

    fun restore() {
        viewModelScope.launch {
            _message.value = when (billing.restore()) {
                RestoreResult.RESTORED -> R.string.pro_restored
                RestoreResult.NOTHING_TO_RESTORE -> R.string.pro_nothing_to_restore
                RestoreResult.PENDING -> R.string.pro_pending
                RestoreResult.OFFLINE -> R.string.pro_offline
                RestoreResult.ERROR -> R.string.pro_error
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

private data class FeatureRow(val feature: ProFeature, val icon: Int, val title: Int)

private val FEATURES = listOf(
    FeatureRow(ProFeature.UNLIMITED_GOALS, R.drawable.ic_flag, R.string.pro_feature_goals),
    FeatureRow(ProFeature.ALL_THEMES, R.drawable.ic_palette, R.string.pro_feature_themes),
    FeatureRow(ProFeature.COVER_PHOTO, R.drawable.ic_image, R.string.pro_feature_cover),
    FeatureRow(ProFeature.WIDGET, R.drawable.ic_grid_view, R.string.pro_feature_widget),
    FeatureRow(ProFeature.PDF, R.drawable.ic_picture_as_pdf, R.string.pro_feature_pdf),
    FeatureRow(ProFeature.BIOMETRIC, R.drawable.ic_fingerprint, R.string.pro_feature_biometric),
    FeatureRow(ProFeature.SCHEDULED, R.drawable.ic_event_repeat, R.string.pro_feature_scheduled),
    FeatureRow(ProFeature.MORE_REMINDERS, R.drawable.ic_notifications, R.string.pro_feature_reminders),
    FeatureRow(ProFeature.APPEARANCE, R.drawable.ic_text_fields, R.string.pro_feature_appearance),
    FeatureRow(ProFeature.SHARED_GOALS, R.drawable.ic_group, R.string.pro_feature_shared),
    FeatureRow(ProFeature.BACKUP, R.drawable.ic_upload, R.string.pro_feature_backup),
    FeatureRow(ProFeature.NO_ADS, R.drawable.ic_check_circle, R.string.pro_feature_no_ads),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProScreen(onBack: () -> Unit, viewModel: ProViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(resources.getString(it))
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pro_close")) {
                        AppIcon(R.drawable.ic_close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxSize().contentWidth().verticalScroll(
                    rememberScrollState(),
                ).padding(horizontal = 24.dp, vertical = 8.dp).testTag("pro_screen"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(84.dp).clip(CircleShape).background(colors.surface2), contentAlignment = Alignment.Center) {
                    AppIcon(
                        R.drawable.ic_workspace_premium,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.pro_name), style = MaterialTheme.typography.headlineMedium, color = colors.text)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.pro_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                FEATURES.forEach { row ->
                    val highlighted = row.feature == viewModel.highlighted
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (highlighted) colors.surface2 else Color.Transparent)
                            .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(row.icon, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(row.title), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                    }
                }
                Spacer(Modifier.height(24.dp))
                if (ui.isPro) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("pro_active").semantics {
                            liveRegion =
                                LiveRegionMode.Polite
                        },
                    ) {
                        AppIcon(R.drawable.ic_check_circle, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pro_already), style = MaterialTheme.typography.titleMedium, color = colors.text)
                    }
                } else {
                    val busy = ui.purchase == PurchaseState.Connecting || ui.purchase == PurchaseState.Purchasing
                    Button(
                        onClick = { (context as? Activity)?.let(viewModel::buy) },
                        enabled = ui.price != null && !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("pro_buy"),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(ui.price?.let { stringResource(R.string.pro_buy, it) } ?: stringResource(R.string.pro_loading_price))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.pro_one_time), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    PurchaseStatus(ui.purchase)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = viewModel::restore, modifier = Modifier.heightIn(min = 48.dp).testTag("pro_restore")) {
                    Text(stringResource(R.string.pro_restore))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PurchaseStatus(state: PurchaseState) {
    val text = when (state) {
        PurchaseState.Pending -> R.string.pro_pending
        PurchaseState.Cancelled -> R.string.pro_cancelled
        PurchaseState.Offline -> R.string.pro_offline
        PurchaseState.Unavailable -> R.string.pro_unavailable
        PurchaseState.AlreadyOwned -> R.string.pro_restored
        PurchaseState.Purchased -> R.string.pro_thanks
        is PurchaseState.Error -> R.string.pro_error
        else -> null
    } ?: return
    val isError = state is PurchaseState.Error || state == PurchaseState.Offline || state == PurchaseState.Unavailable
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else LocalAhorroColors.current.text,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("pro_status"),
    )
}
