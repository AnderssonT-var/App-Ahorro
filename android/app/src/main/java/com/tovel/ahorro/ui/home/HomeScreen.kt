package com.tovel.ahorro.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.ui.components.AdaptiveBanner
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.EmptyState
import com.tovel.ahorro.ui.components.GoalBadge
import com.tovel.ahorro.ui.components.GoalProgressBar
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.rememberCoverBitmap
import com.tovel.ahorro.ui.shared.JoinSharedDialog
import com.tovel.ahorro.ui.shared.SharedActions
import com.tovel.ahorro.ui.shared.SharedGoalCard
import com.tovel.ahorro.ui.shared.SharedJoinViewModel
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenGoal: (Long) -> Unit,
    onCreateGoal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPro: (String) -> Unit,
    onOpenShared: (String) -> Unit = {},
    onCreateShared: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val create = { if (state.canCreate) onCreateGoal() else onOpenPro(ProFeature.UNLIMITED_GOALS.name) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showJoin by rememberSaveable { mutableStateOf(false) }
    val joinViewModel: SharedJoinViewModel = hiltViewModel()
    val createShared = { if (SharedRules.canCreate(state.isPro)) onCreateShared() else onOpenPro(ProFeature.SHARED_GOALS.name) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.bg,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings")) {
                        AppIcon(R.drawable.ic_settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg, scrolledContainerColor = colors.bg),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (state.active.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = create,
                    icon = { AppIcon(R.drawable.ic_add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) },
                    text = { Text(stringResource(R.string.home_new_goal)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_new_goal"),
                )
            }
        },
        bottomBar = {
            if (state.showBanner) {
                Surface(color = colors.bg) {
                    AdaptiveBanner(viewModel.bannerAdUnitId, Modifier.navigationBarsPadding())
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            // Una columna en teléfonos; dos o más en tablets.
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 340.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 1100.dp).testTag("home_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!state.loading && state.active.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            icon = R.drawable.ic_savings,
                            title = stringResource(R.string.home_empty_title),
                            body = stringResource(R.string.home_empty_body),
                        ) {
                            Button(onClick = create, modifier = Modifier.heightIn(min = 48.dp).testTag("empty_create")) {
                                Text(stringResource(R.string.onboarding_create_first))
                            }
                        }
                    }
                } else if (state.active.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { TotalCard(state) }
                    item(span = {
                        GridItemSpan(maxLineSpan)
                    }) { SectionLabel(stringResource(R.string.home_your_goals), Modifier.padding(top = 8.dp, start = 4.dp)) }
                    items(state.active, key = { it.id }) { goal ->
                        GoalCard(goal, state.currency, onClick = { onOpenGoal(goal.id) }, modifier = Modifier.animateItem())
                    }
                    if (!state.canCreate) {
                        item(span = {
                            GridItemSpan(maxLineSpan)
                        }) { FreeLimitHint(onClick = { onOpenPro(ProFeature.UNLIMITED_GOALS.name) }) }
                    }
                }
                if (!state.loading && state.sharedAvailable) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionLabel(
                            stringResource(R.string.shared_section),
                            Modifier.padding(top = 12.dp, start = 4.dp).testTag("shared_section"),
                        )
                    }
                    items(state.shared, key = { "s${it.id}" }) { goal ->
                        SharedGoalCard(goal, state.myUid, onClick = { onOpenShared(goal.id) }, modifier = Modifier.animateItem())
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SharedActions(hasGoals = state.shared.isNotEmpty(), isPro = state.isPro, onCreate = createShared, onJoin = {
                            showJoin =
                                true
                        })
                    }
                }
                if (state.archived.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = {
                            showArchived = !showArchived
                        }, modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_archived")) {
                            Text(pluralStringResource(R.plurals.home_archived, state.archived.size, state.archived.size))
                            Spacer(Modifier.width(4.dp))
                            AppIcon(
                                if (showArchived) R.drawable.ic_expand_less else R.drawable.ic_expand_more,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                    if (showArchived) {
                        items(state.archived, key = { "a${it.id}" }) { goal ->
                            GoalCard(goal, state.currency, onClick = { onOpenGoal(goal.id) }, modifier = Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }
    if (showJoin) {
        JoinSharedDialog(
            viewModel = joinViewModel,
            onDismiss = { showJoin = false },
            onJoined = { id, _ ->
                showJoin = false
                onOpenShared(id)
            },
        )
    }
}

@Composable
private fun TotalCard(state: HomeState) {
    val colors = LocalAhorroColors.current
    AhorroCard {
        SectionLabel(stringResource(R.string.home_total_saved))
        Spacer(Modifier.height(6.dp))
        Text(
            MoneyFormatter.format(state.totalSaved, state.currency),
            style = MaterialTheme.typography.displaySmall,
            color = colors.text,
            modifier = Modifier.testTag("total_saved"),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            pluralStringResource(
                R.plurals.home_total_of,
                state.active.size,
                MoneyFormatter.format(state.totalTarget, state.currency),
                state.active.size,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
        )
    }
}

@Composable
fun GoalCard(goal: GoalSummary, currency: AppCurrency, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val reduce = LocalReduceMotion.current
    val cover = rememberCoverBitmap(goal.coverPath)
    val description = stringResource(
        R.string.goal_card_a11y,
        goal.name,
        goal.percent,
        MoneyFormatter.format(goal.savedCents, currency),
        MoneyFormatter.format(goal.targetCents, currency),
    )
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .testTag("goal_card_${goal.name}"),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
    ) {
        Column(Modifier.animateContentSize(tween(if (reduce) 0 else Motion.MEDIUM))) {
            if (cover != null) {
                Box(Modifier.fillMaxWidth().aspectRatio(3.2f)) {
                    Image(
                        cover.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000)))))
                }
            }
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GoalBadge(goal.icon, goal.theme, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(
                                R.string.goal_saved_of,
                                MoneyFormatter.format(goal.savedCents, currency),
                                MoneyFormatter.format(goal.targetCents, currency),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    Text("${goal.percent}%", style = MaterialTheme.typography.titleMedium, color = palette.accent(colors.isDark))
                }
                Spacer(Modifier.height(12.dp))
                GoalProgressBar(goal.progress, palette.accent(colors.isDark))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val next = goal.nextCellCents
                    Text(
                        text = when {
                            goal.isCompleted -> stringResource(R.string.goal_completed)
                            next != null -> stringResource(R.string.goal_next_cell, MoneyFormatter.format(next, currency))
                            else -> stringResource(R.string.goal_all_cells_done)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (goal.isCompleted) palette.accent(colors.isDark) else colors.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.goal_cells_progress, goal.checkedCells, goal.totalCells),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeLimitHint(onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface2).clickable(onClick = onClick)
            .heightIn(min = 48.dp).padding(14.dp).testTag("free_limit_hint"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(R.drawable.ic_workspace_premium, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.home_free_limit),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            modifier = Modifier.weight(1f),
        )
        AppIcon(R.drawable.ic_chevron_right, contentDescription = null, tint = colors.muted)
    }
}
