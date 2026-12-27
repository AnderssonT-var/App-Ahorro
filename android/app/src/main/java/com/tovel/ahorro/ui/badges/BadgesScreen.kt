package com.tovel.ahorro.ui.badges

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.R
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Badge
import com.tovel.ahorro.domain.BadgeState
import com.tovel.ahorro.domain.Badges
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.RoundButton
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class BadgesUi(val states: List<BadgeState> = emptyList(), val currency: AppCurrency = AppCurrency.DEFAULT) {
    val earned: Int get() = states.count { it.earned }
}

@HiltViewModel
class BadgesViewModel @Inject constructor(
    repository: GoalRepository,
    settings: SettingsStore,
    shared: SharedGoalsRepository,
    time: TimeProvider,
) : ViewModel() {
    private val joined = settings.settings.map { it.sharedName != null }
    private val sharedGoals = if (shared.isAvailable) shared.goals() else flowOf(emptyList())

    val ui: StateFlow<BadgesUi> = combine(repository.allGoalsFlow, settings.settings, joined, sharedGoals) { goals, prefs, used, sg ->
        val thousand = 1_000L * prefs.currency.unitFactor * 100
        BadgesUi(Badges.compute(goals, used && sg.isNotEmpty(), time.today(), thousand), prefs.currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BadgesUi())
}

@Composable
fun BadgesScreen(onBack: () -> Unit, viewModel: BadgesViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().testTag("badges_list"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.badges_title), style = MaterialTheme.typography.headlineMedium, color = colors.text)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Summary(ui) }
        items(ui.states, key = { it.badge.name }) { BadgeCell(it, ui.currency) }
    }
}

@Composable
private fun Summary(ui: BadgesUi) {
    val colors = LocalAhorroColors.current
    val total = ui.states.size.coerceAtLeast(1)
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.background(
                Brush.radialGradient(listOf(colors.lime.copy(alpha = 0.22f), Color.Transparent), radius = 600f),
            ).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 8.dp.toPx()
                    drawCircle(colors.surface2, radius = size.minDimension / 2 - w / 2, style = Stroke(w))
                    drawArc(colors.lime, -90f, 360f * ui.earned / total, false, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text("${ui.earned}/${ui.states.size}", style = MaterialTheme.typography.titleMedium, color = colors.text)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (ui.earned == ui.states.size &&
                        ui.states.isNotEmpty()
                    ) {
                        stringResource(R.string.badges_all)
                    } else {
                        stringResource(R.string.badges_some, ui.earned, ui.states.size)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                Spacer(Modifier.size(3.dp))
                Text(stringResource(R.string.badges_body), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}

@Composable
private fun BadgeCell(state: BadgeState, currency: AppCurrency) {
    val colors = LocalAhorroColors.current
    val (name, done, icon) = badgeInfo(state.badge, currency)
    val progressText = when (state.badge) {
        Badge.THOUSAND -> MoneyFormatter.formatCompact(state.progress, currency)
        Badge.HALFWAY, Badge.GOAL_DONE -> "${state.progress}/${state.target} %"
        else -> "${state.progress}/${state.target}"
    }
    val desc = if (state.earned) done else progressText
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$name. $desc" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(74.dp).clip(CircleShape)
                .then(
                    if (state.earned) {
                        Modifier.background(
                            Brush.radialGradient(
                                listOf(
                                    androidx.compose.ui.graphics.lerp(colors.lime, Color.White, 0.4f),
                                    colors.lime,
                                    colors.lime.copy(alpha = 0.8f),
                                ),
                            ),
                        )
                    } else {
                        Modifier.background(colors.surface2).border(BorderStroke(1.5.dp, colors.border), CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                icon,
                contentDescription = null,
                tint = if (state.earned) colors.onLime else colors.muted,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.size(7.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun badgeInfo(b: Badge, currency: AppCurrency): Triple<String, String, Int> = when (b) {
    Badge.FIRST_STEP -> Triple(stringResource(R.string.badge_first), stringResource(R.string.badge_first_done), R.drawable.ic_check)
    Badge.STREAK_7 -> Triple(
        stringResource(R.string.badge_streak),
        stringResource(R.string.badge_streak_done),
        R.drawable.ic_local_fire_department,
    )
    Badge.CELLS_10 -> Triple(stringResource(R.string.badge_cells10), stringResource(R.string.badge_cells10_done), R.drawable.ic_grid_view)
    Badge.HALFWAY -> Triple(stringResource(R.string.badge_half), stringResource(R.string.badge_half_done), R.drawable.ic_flag)
    Badge.CELLS_50 -> Triple(stringResource(R.string.badge_cells50), stringResource(R.string.badge_cells50_done), R.drawable.ic_bolt)
    Badge.GOAL_DONE -> Triple(stringResource(R.string.badge_done), stringResource(R.string.badge_done_done), R.drawable.ic_celebration)
    Badge.THOUSAND -> Triple(
        stringResource(R.string.badge_thousand),
        stringResource(R.string.badge_thousand_done, MoneyFormatter.formatCompact(1_000L * currency.unitFactor * 100, currency)),
        R.drawable.ic_savings,
    )
    Badge.AUTOPILOT -> Triple(stringResource(R.string.badge_auto), stringResource(R.string.badge_auto_done), R.drawable.ic_event_repeat)
    Badge.TEAM -> Triple(stringResource(R.string.badge_team), stringResource(R.string.badge_team_done), R.drawable.ic_group)
}
