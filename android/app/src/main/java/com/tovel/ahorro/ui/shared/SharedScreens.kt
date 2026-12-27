package com.tovel.ahorro.ui.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Contribution
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.InviteCode
import com.tovel.ahorro.domain.MemberRole
import com.tovel.ahorro.domain.MemberTotal
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.MoneyParser
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.ConfirmDialog
import com.tovel.ahorro.ui.components.EmptyState
import com.tovel.ahorro.ui.components.GoalBadge
import com.tovel.ahorro.ui.components.GoalProgressBar
import com.tovel.ahorro.ui.components.MoneyField
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.components.dialogWidth
import com.tovel.ahorro.ui.components.iconRes
import com.tovel.ahorro.ui.components.themeNameRes
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch

private val QUICK_AMOUNTS = listOf(500L, 1_000L, 2_000L)

// ================================================================ Inicio

@Composable
fun SharedGoalCard(goal: SharedGoal, myUid: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val members = goal.members.size
    val subtitle = if (goal.isModerator(myUid)) {
        stringResource(R.string.shared_card_you_moderate, members)
    } else {
        stringResource(R.string.shared_card_members, members, goal.moderator?.name ?: "—")
    }
    Surface(
        modifier = modifier.fillMaxWidth().clip(
            MaterialTheme.shapes.large,
        ).clickable(onClick = onClick).testTag("shared_card_${goal.name}"),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    GoalBadge(goal.icon, goal.theme, size = 42.dp)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(colors.surface).padding(2.dp)
                            .clip(CircleShape).background(palette.deep),
                        contentAlignment = Alignment.Center,
                    ) { AppIcon(R.drawable.ic_group, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
                Text("${goal.percent}%", style = MaterialTheme.typography.titleMedium, color = palette.accent(colors.isDark))
            }
            Spacer(Modifier.height(12.dp))
            GoalProgressBar(goal.progress, palette.accent(colors.isDark))
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(
                    R.string.goal_saved_of,
                    MoneyFormatter.format(goal.savedCents, goal.currency),
                    MoneyFormatter.format(goal.targetCents, goal.currency),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    }
}

/** Botones de crear y unirse; con la explicación cuando todavía no hay metas compartidas. */
@Composable
fun SharedActions(hasGoals: Boolean, isPro: Boolean, onCreate: () -> Unit, onJoin: () -> Unit) {
    val colors = LocalAhorroColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!hasGoals) {
            AhorroCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(colors.surface2), contentAlignment = Alignment.Center) {
                        AppIcon(R.drawable.ic_group, contentDescription = null, tint = colors.accent)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.shared_intro_title), style = MaterialTheme.typography.titleMedium, color = colors.text)
                        Text(stringResource(R.string.shared_intro_body), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCreate, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("shared_create")) {
                AppIcon(
                    R.drawable.ic_add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.shared_create), textAlign = TextAlign.Center)
                if (!isPro) {
                    Spacer(Modifier.width(4.dp))
                    AppIcon(
                        R.drawable.ic_workspace_premium,
                        contentDescription = stringResource(R.string.a11y_pro_locked),
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            OutlinedButton(onClick = onJoin, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("shared_join")) {
                AppIcon(
                    R.drawable.ic_group_add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.shared_join), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun JoinSharedDialog(viewModel: SharedJoinViewModel, onDismiss: () -> Unit, onJoined: (String, Boolean) -> Unit) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val needsName by viewModel.needsName.collectAsStateWithLifecycle()
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        viewModel.resultFlow.collect { r ->
            when (r) {
                is JoinUiResult.Joined -> onJoined(r.goalId, r.already)
                is JoinUiResult.Failed -> error = r.message
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        icon = { AppIcon(R.drawable.ic_group_add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(R.string.shared_join_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.shared_join_body))
                OutlinedTextField(
                    value = code,
                    onValueChange = { v ->
                        code = v.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == ' ' }.take(8)
                        error = null
                    },
                    label = { Text(stringResource(R.string.shared_join_code)) },
                    placeholder = { Text("K7Q-29P") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("join_code"),
                )
                if (needsName) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(SharedRules.MAX_NAME)
                            error = null
                        },
                        label = { Text(stringResource(R.string.shared_your_name)) },
                        supportingText = { Text(stringResource(R.string.shared_your_name_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("join_name"),
                    )
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("join_error")) }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.join(code, name) }, enabled = !busy, modifier = Modifier.testTag("join_confirm")) {
                Text(stringResource(R.string.shared_join_button))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ================================================================ Crear

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedCreateScreen(onClose: () -> Unit, onCreated: (String) -> Unit, viewModel: SharedCreateViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val f = ui.form
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is SharedCreateEvent.Created -> onCreated(e.goalId)
                is SharedCreateEvent.Error -> snackbar.showSnackbar(resources.getString(e.message))
            }
        }
    }
    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.shared_create_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("shared_create_close")) {
                        AppIcon(R.drawable.ic_close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxSize().contentWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)
                    .testTag("shared_create_form"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.shared_create_body), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                OutlinedTextField(
                    value = f.name,
                    onValueChange = viewModel::setName,
                    label = { Text(stringResource(R.string.shared_goal_name)) },
                    placeholder = { Text(stringResource(R.string.shared_goal_name_hint)) },
                    isError = f.nameError,
                    supportingText = if (f.nameError) {
                        { Text(stringResource(R.string.shared_error_name)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("shared_name"),
                )
                MoneyField(
                    value = f.amount,
                    onValueChange = viewModel::setAmount,
                    currency = ui.currency,
                    label = stringResource(R.string.shared_goal_target),
                    error = if (f.amountError) stringResource(R.string.shared_error_amount) else null,
                    testTag = "shared_amount",
                )
                if (ui.askName) {
                    OutlinedTextField(
                        value = f.myName,
                        onValueChange = viewModel::setMyName,
                        label = { Text(stringResource(R.string.shared_your_name)) },
                        isError = f.myNameError,
                        supportingText = {
                            Text(stringResource(if (f.myNameError) R.string.shared_error_your_name else R.string.shared_your_name_hint))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("shared_my_name"),
                    )
                }
                SectionLabel(stringResource(R.string.wizard_theme))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoalTheme.entries.forEach { theme -> ThemeDot(theme, selected = f.theme == theme) { viewModel.setTheme(theme) } }
                }
                SectionLabel(stringResource(R.string.wizard_icon))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalIcon.pickable.forEach { icon -> IconChoice(icon, f.theme, selected = f.icon == icon) { viewModel.setIcon(icon) } }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = viewModel::create,
                    enabled = !f.saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("shared_create_confirm"),
                ) { Text(stringResource(R.string.shared_create_button)) }
            }
        }
    }
}

@Composable
private fun ThemeDot(theme: GoalTheme, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    val name = stringResource(themeNameRes(theme))
    val state = if (selected) stringResource(R.string.a11y_selected) else ""
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(GoalPalette.of(theme).gradient())
            .border(if (selected) 3.dp else 0.dp, if (selected) colors.text else Color.Transparent, CircleShape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .semantics {
                contentDescription = name
                stateDescription = state
            }
            .testTag("shared_theme_${theme.key}"),
        contentAlignment = Alignment.Center,
    ) { if (selected) AppIcon(R.drawable.ic_check, contentDescription = null, tint = Color.White) }
}

@Composable
private fun IconChoice(icon: GoalIcon, theme: GoalTheme, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) GoalPalette.of(theme).accent(colors.isDark) else colors.surface2)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag("shared_icon_${icon.key}"),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            iconRes(icon),
            contentDescription = stringResource(R.string.a11y_icon, icon.key.replace('_', ' ')),
            tint = if (selected) Color.White else colors.text,
        )
    }
}

// ================================================================ Detalle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedDetailScreen(onBack: () -> Unit, showInviteFirst: Boolean, viewModel: SharedDetailViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var showContribute by rememberSaveable { mutableStateOf(false) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<MemberTotal?>(null) }
    val goal = ui.goal
    val baseColors = LocalAhorroColors.current
    com.tovel.ahorro.ui.detail.LightStatusBar()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is SharedDetailEvent.Contributed -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val currency = viewModel.ui.value.goal?.currency ?: AppCurrency.DEFAULT
                    val r = snackbar.showSnackbar(
                        resources.getString(R.string.shared_contributed, MoneyFormatter.format(e.amountCents, currency)),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (r == SnackbarResult.ActionPerformed) viewModel.undoContribution(e.contributionId)
                }
                is SharedDetailEvent.Message -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(if (e.arg != null) resources.getString(e.message, e.arg) else resources.getString(e.message))
                }
                SharedDetailEvent.Closed -> onBack()
            }
        }
    }

    com.tovel.ahorro.ui.theme.ProvideColors(
        com.tovel.ahorro.ui.theme.lightAhorro(
            com.tovel.ahorro.ui.theme.AccentColor.entries.firstOrNull { it.main == baseColors.lime }
                ?: com.tovel.ahorro.ui.theme.AccentColor.TOMATO,
        ),
    ) {
        val colors = LocalAhorroColors.current
        Scaffold(
            containerColor = com.tovel.ahorro.ui.theme.Cream,
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButtonPosition = androidx.compose.material3.FabPosition.Center,
            floatingActionButton = {
                if (goal != null) {
                    com.tovel.ahorro.ui.components.LimePill(
                        text =
                        stringResource(R.string.shared_contribute_pill) +
                            if (goal.remainingCents >
                                0
                            ) {
                                " · " +
                                    stringResource(R.string.goal_left_tag, MoneyFormatter.formatCompact(goal.remainingCents, goal.currency))
                            } else {
                                ""
                            },
                        onClick = { showContribute = true },
                        modifier = Modifier.padding(horizontal = 16.dp).contentWidth().testTag("shared_contribute_pill"),
                        leading = {
                            com.tovel.ahorro.ui.components.PillBubble {
                                AppIcon(
                                    R.drawable.ic_add,
                                    contentDescription = null,
                                    tint = baseColors.lime,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        trailing = {
                            com.tovel.ahorro.ui.components.PillBubble {
                                AppIcon(
                                    R.drawable.ic_arrow_forward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            },
            topBar = {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.tovel.ahorro.ui.components.RoundButton(
                        R.drawable.ic_close,
                        stringResource(R.string.action_back),
                        onBack,
                        Modifier.testTag("shared_back"),
                        container = Color.White,
                        tint = Color(0xFF1B4532),
                    )
                    Text(
                        goal?.name.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    )
                    if (goal != null) {
                        Box {
                            com.tovel.ahorro.ui.components.RoundButton(
                                R.drawable.ic_more_vert,
                                stringResource(
                                    R.string.a11y_more_options,
                                ),
                                {
                                    menu =
                                        true
                                },
                                Modifier.testTag("shared_menu"),
                                container = Color.White,
                                tint = Color(0xFF1B4532),
                            )
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (ui.isModerator) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.shared_edit)) },
                                        leadingIcon = { AppIcon(R.drawable.ic_edit, contentDescription = null) },
                                        onClick = {
                                            menu = false
                                            showEdit = true
                                        },
                                        modifier = Modifier.testTag("shared_menu_edit"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.shared_delete), color = colors.danger) },
                                        leadingIcon = { AppIcon(R.drawable.ic_delete, contentDescription = null, tint = colors.danger) },
                                        onClick = {
                                            menu = false
                                            confirmDelete = true
                                        },
                                        modifier = Modifier.testTag("shared_menu_delete"),
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.shared_leave), color = colors.danger) },
                                        leadingIcon = { AppIcon(R.drawable.ic_logout, contentDescription = null, tint = colors.danger) },
                                        onClick = {
                                            menu = false
                                            confirmLeave = true
                                        },
                                        modifier = Modifier.testTag("shared_menu_leave"),
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.size(46.dp))
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                when {
                    ui.loading -> Unit
                    goal == null -> EmptyState(
                        icon = R.drawable.ic_group,
                        title = stringResource(R.string.shared_gone_title),
                        body = stringResource(R.string.shared_gone_body),
                        modifier = Modifier.testTag("shared_gone"),
                    ) {
                        Button(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_back)) }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize().contentWidth().testTag("shared_detail_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item { SharedHeader(goal) }
                        item { SharedRoute(goal) }
                        item { MilestoneStepper(goal) }
                        if (showInviteFirst) {
                            item {
                                InviteCard(goal, context, onCopied = {
                                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.shared_invite_copied)) }
                                })
                            }
                        }
                        item {
                            MembersCard(goal, ui.myUid, ui.isModerator, onRemove = { removing = it })
                        }
                        item { HistoryCard(goal, ui.myUid) }
                        if (!showInviteFirst) {
                            item {
                                InviteCard(goal, context, onCopied = {
                                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.shared_invite_copied)) }
                                })
                            }
                        }
                    }
                }
            }
        }
    }
    if (showContribute && goal != null) {
        ContributeSheet(goal.currency, onDismiss = { showContribute = false }) { cents, note ->
            showContribute = false
            viewModel.contribute(cents, note)
        }
    }
    if (showEdit && goal != null) {
        EditSharedDialog(goal, onDismiss = { showEdit = false }) { name, cents ->
            showEdit = false
            viewModel.update(name, cents)
        }
    }
    if (confirmLeave && goal != null) {
        ConfirmDialog(
            title = stringResource(R.string.shared_leave_title, goal.name),
            body = stringResource(R.string.shared_leave_body),
            confirmLabel = stringResource(R.string.shared_leave),
            destructive = true,
            onConfirm = {
                confirmLeave = false
                viewModel.leave()
            },
            onDismiss = { confirmLeave = false },
        )
    }
    if (confirmDelete && goal != null) {
        ConfirmDialog(
            title = stringResource(R.string.shared_delete_title),
            body = stringResource(R.string.shared_delete_body, goal.name),
            confirmLabel = stringResource(R.string.shared_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    removing?.let { m ->
        ConfirmDialog(
            title = stringResource(R.string.shared_remove_title, m.name),
            body = stringResource(R.string.shared_remove_body),
            confirmLabel = stringResource(R.string.shared_remove_member, m.name),
            destructive = true,
            onConfirm = {
                removing = null
                viewModel.removeMember(m.uid, m.name)
            },
            onDismiss = { removing = null },
        )
    }
}

/** Encabezado estilo «seguimiento»: titular, monto grande y lo que falta. */
@Composable
private fun SharedHeader(goal: SharedGoal) {
    val colors = LocalAhorroColors.current
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("shared_header"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(if (goal.isCompleted) R.string.goal_done_tag else R.string.shared_going),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.text,
        )
        Text(
            MoneyFormatter.formatCompact(goal.savedCents, goal.currency),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp),
            color = colors.text,
            modifier = Modifier.testTag("shared_saved"),
        )
        Text(
            if (goal.isCompleted) {
                stringResource(
                    R.string.goal_saved_of,
                    MoneyFormatter.format(goal.savedCents, goal.currency),
                    MoneyFormatter.format(goal.targetCents, goal.currency),
                )
            } else {
                stringResource(
                    R.string.shared_of_left,
                    MoneyFormatter.format(goal.targetCents, goal.currency),
                    MoneyFormatter.format(goal.remainingCents, goal.currency),
                )
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
            modifier = Modifier.testTag("shared_percent"),
        )
    }
}

/** Mapa con la ruta dibujada hasta la meta y las burbujas de los integrantes. */
@Composable
private fun SharedRoute(goal: SharedGoal) {
    val lime = LocalAhorroColors.current.lime
    val reduce = com.tovel.ahorro.ui.theme.LocalReduceMotion.current
    val draw = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, androidx.compose.animation.core.tween(if (reduce) 0 else 1600)) }
    val pinColors = listOf(Color(0xFF1B4532), Color(0xFF23752F), Color(0xFFE2804B))
    val desc = stringResource(R.string.shared_route_a11y, goal.percent)
    Box(
        Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFFE9E3D6))
            .semantics(mergeDescendants = true) { contentDescription = desc },
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val road = Color(0xFFD7CFBF)
            drawLine(road, Offset(-10f, h * 0.75f), Offset(w * 0.34f, h * 0.45f), 26f)
            drawLine(road, Offset(w * 0.34f, h * 0.45f), Offset(w * 0.62f, h * 0.6f), 26f)
            drawLine(road, Offset(w * 0.62f, h * 0.6f), Offset(w + 10f, h * 0.2f), 26f)
            drawLine(road, Offset(w * 0.17f, -10f), Offset(w * 0.31f, h + 10f), 26f)
            drawLine(road, Offset(w * 0.7f, -10f), Offset(w * 0.6f, h + 10f), 26f)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.11f, h * 0.84f)
                cubicTo(w * 0.25f, h * 0.8f, w * 0.26f, h * 0.6f, w * 0.37f, h * 0.56f)
                cubicTo(w * 0.5f, h * 0.52f, w * 0.56f, h * 0.7f, w * 0.65f, h * 0.55f)
                cubicTo(w * 0.75f, h * 0.38f, w * 0.82f, h * 0.3f, w * 0.9f, h * 0.23f)
            }
            val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
            val total = measure.length
            val dotted = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, total * draw.value, dotted, true)
            drawPath(
                dotted,
                Color(0xFF1B4532),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    4f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 18f)),
                ),
            )
            val progressPath = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, total * goal.progress * draw.value, progressPath, true)
            drawPath(
                progressPath,
                Color(0xFF23752F),
                style = androidx.compose.ui.graphics.drawscope.Stroke(10f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
            drawCircle(Color(0xFF1B4532), 16f, Offset(w * 0.11f, h * 0.84f))
            drawCircle(Color.White, 6f, Offset(w * 0.11f, h * 0.84f))
            drawCircle(lime, 34f, Offset(w * 0.9f, h * 0.23f))
        }
        Text(
            "${goal.percent} %",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.padding(
                12.dp,
            ).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1B4532)).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        val spots = listOf(0.2f to 0.52f, 0.44f to 0.42f, 0.66f to 0.3f)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            goal.members.take(3).forEachIndexed { i, m ->
                Box(
                    Modifier.padding(start = maxWidth * spots[i].first, top = maxHeight * spots[i].second).size(36.dp)
                        .clip(CircleShape).background(Color.White).padding(3.dp).clip(CircleShape).background(pinColors[i]),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        m.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Pasos 25 · 50 · 75 · 100 % como el estado de un pedido. */
@Composable
private fun MilestoneStepper(goal: SharedGoal) {
    val colors = LocalAhorroColors.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(vertical = 16.dp, horizontal = 10.dp)) {
        listOf(25, 50, 75, 100).forEachIndexed { i, m ->
            val ok = goal.percent >= m
            val current = !ok && (i == 0 || goal.percent >= listOf(0, 25, 50, 75)[i])
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(
                        when {
                            ok -> colors.lime
                            current -> Color(0xFF1B4532)
                            else -> Color(0xFFEDE7DB)
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        if (ok) R.drawable.ic_check else R.drawable.ic_schedule,
                        contentDescription = null,
                        tint = when {
                            ok -> colors.onLime
                            current -> colors.lime
                            else -> Color(0xFF9A9C95)
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.size(6.dp))
                Text("$m %", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = colors.text)
                Text(
                    MoneyFormatter.formatShort(goal.targetCents * m / 100, goal.currency),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
        }
    }
}

@Composable
private fun InviteCard(goal: SharedGoal, context: Context, onCopied: () -> Unit) {
    val colors = LocalAhorroColors.current
    val pretty = InviteCode.pretty(goal.code)
    val message = stringResource(R.string.shared_invite_message, goal.name, pretty)
    val chooserTitle = stringResource(R.string.shared_invite_share)
    AhorroCard(Modifier.testTag("shared_invite")) {
        SectionLabel(stringResource(R.string.shared_invite_title))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.shared_invite_body), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        Spacer(Modifier.height(12.dp))
        Text(
            pretty,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface2).padding(vertical = 14.dp)
                .testTag("shared_code"),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("shared_share"),
            ) {
                AppIcon(
                    R.drawable.ic_share,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.shared_invite_share))
            }
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Ahorro", goal.code))
                    onCopied()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("shared_copy"),
            ) {
                AppIcon(
                    R.drawable.ic_content_copy,
                    contentDescription = stringResource(R.string.shared_invite_copy),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun Avatar(name: String, color: Color, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
    }
}

@Composable
private fun MembersCard(goal: SharedGoal, myUid: String?, isModerator: Boolean, onRemove: (MemberTotal) -> Unit) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val totals = goal.totalsByMember().filter { it.stillMember }
    AhorroCard(Modifier.testTag("shared_members"), padding = PaddingValues(vertical = 14.dp)) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.shared_members), Modifier.weight(1f))
            Text("${goal.members.size}", style = MaterialTheme.typography.labelLarge, color = colors.muted)
        }
        Spacer(Modifier.height(6.dp))
        totals.forEach { m ->
            val isMe = m.uid == myUid
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 6.dp).testTag("member_${m.name}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(m.name, if (m.role == MemberRole.MODERATOR) palette.deep else palette.tint)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isMe) "${m.name} (${stringResource(R.string.shared_you)})" else m.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (m.role == MemberRole.MODERATOR) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.shared_role_moderator),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.clip(
                                    RoundedCornerShape(6.dp),
                                ).background(palette.deep).padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("moderator_badge"),
                            )
                        }
                    }
                    Text(
                        if (m.count == 0) {
                            stringResource(R.string.shared_member_none)
                        } else {
                            stringResource(
                                R.string.shared_member_total,
                                MoneyFormatter.format(m.totalCents, goal.currency),
                                pluralStringResource(R.plurals.shared_contributions_count, m.count, m.count),
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
                if (isModerator && !isMe) {
                    IconButton(onClick = { onRemove(m) }, modifier = Modifier.testTag("remove_${m.name}")) {
                        AppIcon(
                            R.drawable.ic_person_remove,
                            contentDescription = stringResource(R.string.shared_remove_member, m.name),
                            tint = colors.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(goal: SharedGoal, myUid: String?) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val reduce = LocalReduceMotion.current
    var expanded by rememberSaveable(goal.id) { mutableStateOf(setOf<String>()) }
    val totals = goal.totalsByMember().filter { it.count > 0 }
    AhorroCard(Modifier.testTag("shared_history"), padding = PaddingValues(vertical = 14.dp)) {
        SectionLabel(stringResource(R.string.shared_history), Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(6.dp))
        if (totals.isEmpty()) {
            Text(
                stringResource(R.string.shared_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
        totals.forEachIndexed { index, m ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = colors.border)
            val open = m.uid in expanded
            Column(Modifier.animateContentSize(tween(if (reduce) 0 else Motion.MEDIUM))) {
                val expandLabel = stringResource(R.string.shared_history_expand, m.name)
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { expanded = if (open) expanded - m.uid else expanded + m.uid }
                        .semantics { contentDescription = expandLabel }
                        .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 8.dp)
                        .testTag("history_${m.name}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(m.name, if (m.stillMember) palette.tint else colors.muted, size = 34)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (m.uid == myUid) "${m.name} (${stringResource(R.string.shared_you)})" else m.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.text,
                        )
                        Text(
                            if (m.stillMember) {
                                pluralStringResource(R.plurals.shared_contributions_count, m.count, m.count)
                            } else {
                                stringResource(R.string.shared_member_left)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    Text(
                        MoneyFormatter.format(m.totalCents, goal.currency),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                    )
                    Spacer(Modifier.width(4.dp))
                    AppIcon(
                        if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more,
                        contentDescription = null,
                        tint = colors.muted,
                    )
                }
                if (open) {
                    m.contributions.forEach { c -> ContributionRow(c, goal.currency) }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        val recent = goal.contributions.take(5)
        if (recent.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionLabel(stringResource(R.string.shared_history_recent), Modifier.padding(horizontal = 18.dp))
            Spacer(Modifier.height(4.dp))
            recent.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).testTag("recent_${c.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(c.name, palette.tint, size = 28)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, color = colors.text)
                        Text(formatWhen(c), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Text(
                        "+" + MoneyFormatter.format(c.amountCents, goal.currency),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContributionRow(c: Contribution, currency: AppCurrency) {
    val colors = LocalAhorroColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 64.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(formatWhen(c), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            if (!c.note.isNullOrBlank()) Text(c.note, style = MaterialTheme.typography.bodySmall, color = colors.text)
        }
        Text("+" + MoneyFormatter.format(c.amountCents, currency), style = MaterialTheme.typography.bodyMedium, color = colors.text)
    }
}

private fun formatWhen(c: Contribution): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Locale.getDefault())
        .format(c.at.atZone(ZoneId.systemDefault()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContributeSheet(currency: AppCurrency, onDismiss: () -> Unit, onSave: (Long, String?) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.shared_contribute_title), style = MaterialTheme.typography.headlineSmall)
            MoneyField(
                value = amount,
                onValueChange = {
                    amount = it
                    error = false
                },
                currency = currency,
                label = stringResource(R.string.deposit_amount),
                error = if (error) stringResource(R.string.shared_error_amount) else null,
                testTag = "shared_contribute_amount",
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(SharedRules.MAX_NOTE) },
                label = { Text(stringResource(R.string.shared_contribute_note)) },
                placeholder = { Text(stringResource(R.string.shared_contribute_note_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shared_contribute_note"),
            )
            Button(
                onClick = {
                    val cents = MoneyParser.parse(amount, currency)
                    if (cents == null || !SharedRules.validAmount(cents)) error = true else onSave(cents, note)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("shared_contribute_save"),
            ) { Text(stringResource(R.string.shared_contribute)) }
        }
    }
}

@Composable
private fun EditSharedDialog(goal: SharedGoal, onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf(goal.name) }
    var amount by rememberSaveable { mutableStateOf(MoneyFormatter.toInput(goal.targetCents, goal.currency)) }
    var nameError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.shared_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(SharedRules.MAX_GOAL_NAME)
                        nameError = false
                    },
                    label = { Text(stringResource(R.string.shared_goal_name)) },
                    isError = nameError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shared_edit_name"),
                )
                MoneyField(
                    value = amount,
                    onValueChange = {
                        amount = it
                        amountError = false
                    },
                    currency = goal.currency,
                    label = stringResource(R.string.shared_goal_target),
                    error = if (amountError) stringResource(R.string.shared_error_amount) else null,
                    testTag = "shared_edit_amount",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cents = MoneyParser.parse(amount, goal.currency)
                    nameError = name.isBlank()
                    amountError = cents == null || !SharedRules.validAmount(cents)
                    if (!nameError && !amountError) onSave(name, cents!!)
                },
                modifier = Modifier.testTag("shared_edit_save"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
