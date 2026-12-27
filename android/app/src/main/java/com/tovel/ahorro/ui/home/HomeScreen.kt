package com.tovel.ahorro.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalCategory
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.ui.components.AdaptiveBanner
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.CountUpMoney
import com.tovel.ahorro.ui.components.GoalArt
import com.tovel.ahorro.ui.components.GoalProgressBar
import com.tovel.ahorro.ui.components.LiveDot
import com.tovel.ahorro.ui.components.ProgressRing
import com.tovel.ahorro.ui.components.RoundButton
import com.tovel.ahorro.ui.components.bobbing
import com.tovel.ahorro.ui.components.heartbeat
import com.tovel.ahorro.ui.shared.JoinSharedDialog
import com.tovel.ahorro.ui.shared.SharedActions
import com.tovel.ahorro.ui.shared.SharedGoalCard
import com.tovel.ahorro.ui.shared.SharedJoinViewModel
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.ProvideColors
import com.tovel.ahorro.ui.theme.inkAhorro
import kotlinx.coroutines.launch

/** Pestañas de la barra inferior de Inicio. */
enum class HomeTab { HOME, NEW, BADGES, PRO, SETTINGS }

@Composable
fun HomeScreen(
    onOpenGoal: (Long) -> Unit,
    onCreateGoal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPro: (String) -> Unit,
    onOpenShared: (String) -> Unit = {},
    onCreateShared: () -> Unit = {},
    onOpenBadges: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val resources = LocalResources.current
    val create = { if (state.canCreate) onCreateGoal() else onOpenPro(ProFeature.UNLIMITED_GOALS.name) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showJoin by rememberSaveable { mutableStateOf(false) }
    val joinViewModel: SharedJoinViewModel = hiltViewModel()
    val createShared = { if (SharedRules.canCreate(state.isPro)) onCreateShared() else onOpenPro(ProFeature.SHARED_GOALS.name) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onGoogleConsent(result.data)
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is HomeEvent.OpenConsent -> consent.launch(IntentSenderRequest.Builder(e.intent.intentSender).build())
                HomeEvent.GoogleConnected -> snackbar.showSnackbar(resources.getString(R.string.google_connected))
                HomeEvent.GoogleFailed -> snackbar.showSnackbar(resources.getString(R.string.google_failed))
            }
        }
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column(Modifier.background(colors.bg)) {
                if (state.showBanner) AdaptiveBanner(viewModel.bannerAdUnitId)
                HomeBottomBar(
                    onSelect = { tab ->
                        when (tab) {
                            HomeTab.HOME -> Unit
                            HomeTab.NEW -> create()
                            HomeTab.BADGES -> onOpenBadges()
                            HomeTab.PRO -> onOpenPro("")
                            HomeTab.SETTINGS -> onOpenSettings()
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 340.dp),
                modifier = Modifier.fillMaxSize().widthIn(max = 1100.dp).testTag("home_list"),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { HomeHeader(onOpenSettings) }
                if (!state.loading && state.active.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { HeroEmpty() }
                } else if (state.active.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { LiveCounterCard(state) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CreatePill(
                        onClick = create,
                        modifier = Modifier.testTag(if (state.active.isEmpty()) "empty_create" else "fab_new_goal"),
                    )
                }
                val googleCard: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit = {
                    if (state.showGoogleCard) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            GoogleCard(
                                onConnect = viewModel::connectGoogle,
                                onLater = {
                                    viewModel.hideGoogleCard()
                                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.google_later_hint)) }
                                },
                            )
                        }
                    }
                }
                // Sin metas, el respaldo se ofrece arriba; con metas, va después de ellas para no taparlas.
                if (state.active.isEmpty()) googleCard()
                if (state.active.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(
                            stringResource(R.string.home_my_goals),
                            pluralStringResource(R.plurals.home_goal_count, state.active.size, state.active.size),
                            Modifier.padding(top = 10.dp),
                        )
                    }
                    if (state.categories.size > 1) {
                        item(span = {
                            GridItemSpan(maxLineSpan)
                        }) { CategoryFilters(state.categories, state.category, viewModel::setCategory) }
                    }
                    items(state.visible, key = { it.id }) { goal ->
                        GoalCard(goal, state.currency, onClick = { onOpenGoal(goal.id) }, modifier = Modifier.animateItem())
                    }
                    if (!state.canCreate) {
                        item(span = {
                            GridItemSpan(maxLineSpan)
                        }) { FreeLimitHint(onClick = { onOpenPro(ProFeature.UNLIMITED_GOALS.name) }) }
                    }
                    googleCard()
                }
                if (!state.loading && state.sharedAvailable) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(stringResource(R.string.shared_section), null, Modifier.padding(top = 10.dp).testTag("shared_section"))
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
                            Text(
                                pluralStringResource(R.plurals.home_archived, state.archived.size, state.archived.size),
                                color = colors.muted,
                            )
                            Spacer(Modifier.width(4.dp))
                            AppIcon(
                                if (showArchived) R.drawable.ic_expand_less else R.drawable.ic_expand_more,
                                contentDescription = null,
                                tint = colors.muted,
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
private fun HomeHeader(onOpenSettings: () -> Unit) {
    val colors = LocalAhorroColors.current
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = colors.text)
            Text(stringResource(R.string.home_brand_sub), style = MaterialTheme.typography.headlineSmall, color = colors.accent)
        }
        RoundButton(R.drawable.ic_settings, stringResource(R.string.settings_title), onOpenSettings, Modifier.testTag("open_settings"))
    }
}

/** Sin metas: titular grande y el frasco de monedas. */
@Composable
private fun HeroEmpty() {
    val colors = LocalAhorroColors.current
    Box(Modifier.fillMaxWidth().heightIn(min = 170.dp).padding(top = 14.dp)) {
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.home_hero_a))
                append(" ")
                withStyle(SpanStyle(color = colors.accent)) { append(stringResource(R.string.home_hero_b)) }
            },
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 31.sp, lineHeight = 34.sp),
            color = colors.text,
            modifier = Modifier.fillMaxWidth(0.62f).align(Alignment.CenterStart),
        )
        CoinJar(Modifier.align(Alignment.TopEnd).size(width = 120.dp, height = 132.dp).bobbing())
    }
}

/** Frasco con monedas dibujado en código (sin imágenes externas). */
@Composable
private fun CoinJar(modifier: Modifier = Modifier) {
    val lime = LocalAhorroColors.current.lime
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            Brush.radialGradient(listOf(lime.copy(alpha = 0.35f), Color.Transparent)),
            radius = w * 0.6f,
            center = Offset(
                w / 2,
                h * 0.62f,
            ),
        )
        val coin = Brush.horizontalGradient(listOf(Color(0xFFF6D27A), Color(0xFFFFE9A8), Color(0xFFD9A33F)))
        val jarL = w * 0.18f
        val jarT = h * 0.24f
        drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(jarL, jarT), Size(w * 0.64f, h * 0.7f), CornerRadius(w * 0.18f))
        drawRoundRect(lime, Offset(w * 0.27f, h * 0.16f), Size(w * 0.46f, h * 0.1f), CornerRadius(8f))
        listOf(0.82f to 0.42f, 0.71f to 0.38f, 0.60f to 0.32f).forEach { (y, half) ->
            drawRoundRect(coin, Offset(w * (0.5f - half), h * y), Size(w * half * 2, h * 0.1f), CornerRadius(10f))
        }
    }
}

/** Con metas: tarjeta que cuenta el total desde 0 y late suave. */
@Composable
private fun LiveCounterCard(state: HomeState) {
    ProvideColors(inkAhorro(LocalAhorroColors.current)) { LiveCounterContent(state) }
}

@Composable
private fun LiveCounterContent(state: HomeState) {
    val colors = LocalAhorroColors.current
    val desc =
        stringResource(
            R.string.home_total_a11y,
            MoneyFormatter.format(state.totalSaved, state.currency),
            MoneyFormatter.format(state.totalTarget, state.currency),
        )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heartbeat().semantics(mergeDescendants = true) {
            contentDescription = desc
        }.testTag("total_saved"),
        shape = RoundedCornerShape(30.dp),
        color = colors.bg,
    ) {
        Box(
            Modifier.background(
                Brush.radialGradient(listOf(colors.text.copy(alpha = 0.10f), Color.Transparent), center = Offset(900f, 0f), radius = 700f),
            ),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveDot()
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_live), style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    if (state.googleAccount != null) {
                        Text(
                            " · " + stringResource(R.string.home_live_backup),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    }
                }
                CountUpMoney(state.totalSaved, state.currency)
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
                Spacer(Modifier.height(4.dp))
                GoalProgressBar(state.totalSaved.toFloat() / state.totalTarget.coerceAtLeast(1), colors.lime, height = 8.dp)
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.home_percent_total, state.percentTotal),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (state.remainingTotal > 0) {
                            stringResource(R.string.home_left_total, MoneyFormatter.formatCompact(state.remainingTotal, state.currency))
                        } else {
                            stringResource(R.string.goal_done_tag)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
            }
            CoinBadge(Modifier.align(Alignment.TopEnd).padding(14.dp).size(56.dp).bobbing())
        }
    }
}

@Composable
private fun CoinBadge(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(Color(0xFFB9862C), r)
        drawCircle(Color(0xFFF6D27A), r * 0.9f)
        drawCircle(Color(0xFFD9A33F), r * 0.62f, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.07f))
    }
}

/** Píldora blanca «Crear una meta nueva» con la flecha en círculo negro. */
@Composable
private fun CreatePill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(29.dp)).background(Color.White)
            .clickable(onClick = onClick).padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(R.drawable.ic_add, contentDescription = null, tint = Color(0xFF5A5F59), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.home_create_long),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color(0xFF2E332E),
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF23443A)), contentAlignment = Alignment.Center) {
            AppIcon(
                R.drawable.ic_arrow_forward,
                contentDescription = null,
                tint = LocalAhorroColors.current.lime,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun GoogleCard(onConnect: () -> Unit, onLater: () -> Unit) {
    val colors = LocalAhorroColors.current
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surface, modifier = Modifier.fillMaxWidth().testTag("google_card")) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(colors.chip), contentAlignment = Alignment.Center) {
                AppIcon(R.drawable.ic_cloud_upload, contentDescription = null, tint = colors.lime, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.google_card_title), style = MaterialTheme.typography.titleSmall, color = colors.text)
                Text(stringResource(R.string.google_card_short), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(com.tovel.ahorro.ui.theme.Abeto)
                    .clickable(onClickLabel = stringResource(R.string.google_card_button), onClick = onConnect)
                    .padding(horizontal = 14.dp).testTag("google_connect"),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.google_card_connect), style = MaterialTheme.typography.labelLarge, color = Color(0xFFF3EFE6))
            }
            RoundButton(
                R.drawable.ic_close,
                stringResource(R.string.google_card_later),
                onLater,
                size = 40.dp,
                container = Color.Transparent,
                tint = colors.muted,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, trailing: String?, modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp), color = colors.text, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}

@Composable
private fun CategoryFilters(categories: List<GoalCategory>, selected: GoalCategory?, onSelect: (GoalCategory?) -> Unit) {
    val colors = LocalAhorroColors.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf<GoalCategory?>(null) + categories).forEach { c ->
            val on = c == selected
            Box(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                    .then(
                        if (on) {
                            Modifier.background(
                                colors.lime,
                            )
                        } else {
                            Modifier.border(
                                1.dp,
                                colors.border.copy(alpha = 0.6f),
                                RoundedCornerShape(20.dp),
                            ).background(colors.surface)
                        },
                    )
                    .clickable { onSelect(c) }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (c == null) stringResource(R.string.home_filter_all) else stringResource(categoryRes(c)),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) colors.onLime else colors.text,
                )
            }
        }
    }
}

fun categoryRes(c: GoalCategory): Int = when (c) {
    GoalCategory.TRAVEL -> R.string.cat_travel
    GoalCategory.HOME -> R.string.cat_home
    GoalCategory.EMERGENCY -> R.string.cat_emergency
    GoalCategory.TECH -> R.string.cat_tech
    GoalCategory.STUDY -> R.string.cat_study
    GoalCategory.CAR -> R.string.cat_car
    GoalCategory.OTHER -> R.string.cat_other
}

/** Tarjeta de meta: imagen con el color del tema, avance con estrella, «Faltan $X» en verde y anillo. */
@Composable
fun GoalCard(goal: GoalSummary, currency: AppCurrency, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    val description = stringResource(
        R.string.goal_card_a11y,
        goal.name,
        goal.percent,
        MoneyFormatter.format(goal.savedCents, currency),
        MoneyFormatter.format(goal.targetCents, currency),
    )
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .testTag("goal_card_${goal.name}"),
        shape = RoundedCornerShape(24.dp),
        color = if (goal.archived) Color.Transparent else colors.surface,
        border = if (goal.archived) BorderStroke(1.5.dp, colors.border) else null,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GoalArt(goal.icon, goal.theme, goal.coverPath, size = if (goal.archived) 48.dp else 76.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    goal.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.goal_cells_of, goal.checkedCells, goal.totalCells),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                )
                Text(
                    stringResource(
                        R.string.goal_saved_of,
                        MoneyFormatter.formatCompact(goal.savedCents, currency),
                        MoneyFormatter.formatCompact(goal.targetCents, currency),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.text,
                    maxLines = 1,
                )
                Text(
                    if (goal.isCompleted) {
                        stringResource(R.string.goal_done_tag)
                    } else {
                        stringResource(
                            R.string.goal_left_tag,
                            MoneyFormatter.formatCompact(
                                (
                                    goal.targetCents -
                                        goal.savedCents
                                    ).coerceAtLeast(0),
                                currency,
                            ),
                        )
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.accent,
                )
            }
            if (!goal.archived) ProgressRing(goal.progress, 48.dp, label = "${goal.percent}%")
        }
    }
}

@Composable
private fun FreeLimitHint(onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface2).clickable(onClick = onClick)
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

@Composable
private fun HomeBottomBar(onSelect: (HomeTab) -> Unit) {
    ProvideColors(inkAhorro(LocalAhorroColors.current)) { HomeBottomBarContent(onSelect) }
}

@Composable
private fun HomeBottomBarContent(onSelect: (HomeTab) -> Unit) {
    val colors = LocalAhorroColors.current
    val items = listOf(
        Triple(HomeTab.HOME, R.drawable.ic_home, R.string.tab_home),
        Triple(HomeTab.NEW, R.drawable.ic_add, R.string.tab_new),
        Triple(HomeTab.BADGES, R.drawable.ic_military_tech, R.string.tab_badges),
        Triple(HomeTab.PRO, R.drawable.ic_star, R.string.tab_pro),
        Triple(HomeTab.SETTINGS, R.drawable.ic_settings, R.string.tab_settings),
    )
    NavigationBar(containerColor = colors.bg, tonalElevation = 0.dp, modifier = Modifier.navigationBarsPadding().heightIn(min = 64.dp)) {
        items.forEach { (tab, icon, label) ->
            NavigationBarItem(
                selected = tab == HomeTab.HOME,
                onClick = { onSelect(tab) },
                icon = {
                    AppIcon(
                        icon,
                        contentDescription = null,
                        tint = if (tab ==
                            HomeTab.HOME
                        ) {
                            colors.accent
                        } else {
                            colors.muted
                        },
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (tab ==
                            HomeTab.HOME
                        ) {
                            colors.accent
                        } else {
                            colors.muted
                        },
                    )
                },
                colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
            )
        }
    }
}
