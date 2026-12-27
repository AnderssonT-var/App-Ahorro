package com.tovel.ahorro.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.Milestone
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.RecalculationResult
import com.tovel.ahorro.domain.Schedule
import com.tovel.ahorro.pdf.PdfReportGenerator
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.ConfirmDialog
import com.tovel.ahorro.ui.components.DateField
import com.tovel.ahorro.ui.components.GoalBadge
import com.tovel.ahorro.ui.components.LimePill
import com.tovel.ahorro.ui.components.MoneyField
import com.tovel.ahorro.ui.components.PillBubble
import com.tovel.ahorro.ui.components.RoundButton
import com.tovel.ahorro.ui.components.ShareUtils
import com.tovel.ahorro.ui.components.UnderlineTabs
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.components.dialogWidth
import com.tovel.ahorro.ui.components.parseMoney
import com.tovel.ahorro.ui.components.rememberCoverBitmap
import com.tovel.ahorro.ui.theme.AccentColor
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion
import com.tovel.ahorro.ui.theme.ProvideColors
import com.tovel.ahorro.ui.theme.inkAhorro
import com.tovel.ahorro.ui.theme.lightAhorro
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface DetailDialog {
    data object None : DetailDialog
    data object NewDeposit : DetailDialog
    data class EditDeposit(val depositId: Long) : DetailDialog
    data object Recalculate : DetailDialog
    data object NewSchedule : DetailDialog
    data class EditSchedule(val scheduleId: Long) : DetailDialog
    data object ConfirmDelete : DetailDialog
    data object Withdraw : DetailDialog
    data object NewReminder : DetailDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenGoal: (Long) -> Unit,
    onOpenPro: (String) -> Unit,
    viewModel: GoalDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // El diálogo abierto se guarda como texto para sobrevivir a la rotación.
    var dialogKey by rememberSaveable { mutableStateOf("none") }
    var dialogId by rememberSaveable { mutableLongStateOf(-1L) }
    val dialog: DetailDialog = when (dialogKey) {
        "new_deposit" -> DetailDialog.NewDeposit
        "edit_deposit" -> DetailDialog.EditDeposit(dialogId)
        "recalc" -> DetailDialog.Recalculate
        "new_schedule" -> DetailDialog.NewSchedule
        "edit_schedule" -> DetailDialog.EditSchedule(dialogId)
        "delete" -> DetailDialog.ConfirmDelete
        "withdraw" -> DetailDialog.Withdraw
        "reminder" -> DetailDialog.NewReminder
        else -> DetailDialog.None
    }
    fun open(key: String, id: Long = -1L) {
        dialogKey = key
        dialogId = id
    }
    val close = { open("none") }
    var menuOpen by remember { mutableStateOf(false) }
    val undoLabel = stringResource(R.string.action_undo)
    val pdfError = stringResource(R.string.pdf_error)
    val copySuffix = stringResource(R.string.detail_copy_suffix)

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is DetailEvent.Undoable -> launch {
                    // Un aviso nuevo reemplaza al anterior en lugar de hacer cola.
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        resources.getString(e.message),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undo(e.undo)
                }
                is DetailEvent.Message -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(resources.getString(e.message))
                }
                is DetailEvent.NeedsPro -> onOpenPro(e.feature.name)
                is DetailEvent.Duplicated -> onOpenGoal(e.goalId)
                DetailEvent.Deleted -> onBack()
            }
        }
    }

    val goal = state.goal
    if (state.loaded && goal == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val base = LocalAhorroColors.current
    val headerBg = lightAhorro(AccentColor.entries.firstOrNull { it.main == base.lime } ?: AccentColor.CLASSIC).bg
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LightStatusBar()
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to headerBg, 0.5f to headerBg, 0.5f to base.ink, 1f to base.ink))) {
        if (goal != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("detail_list"),
                contentPadding = PaddingValues(bottom = 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "header") {
                    ProvideColors(lightAhorro(AccentColor.entries.firstOrNull { it.main == base.lime } ?: AccentColor.CLASSIC)) {
                        CreamHeader(
                            goal = goal,
                            currency = state.currency,
                            streakDays = state.streak.current,
                            onBack = onBack,
                            menu = {
                                Box {
                                    RoundButton(
                                        R.drawable.ic_more_vert,
                                        stringResource(R.string.a11y_more_options),
                                        { menuOpen = true },
                                        Modifier.testTag("detail_menu"),
                                        container = LocalAhorroColors.current.ink,
                                        tint = Color.White,
                                    )
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        MenuItem(R.drawable.ic_edit, R.string.menu_edit, "menu_edit") {
                                            menuOpen = false
                                            onEdit(goal.id)
                                        }
                                        MenuItem(R.drawable.ic_add, R.string.deposit_new_title, "menu_deposit") {
                                            menuOpen = false
                                            open("new_deposit")
                                        }
                                        MenuItem(R.drawable.ic_remove, R.string.withdraw_title, "menu_withdraw") {
                                            menuOpen = false
                                            open("withdraw")
                                        }
                                        MenuItem(R.drawable.ic_calculate, R.string.menu_recalculate, "menu_recalculate") {
                                            menuOpen = false
                                            open("recalc")
                                        }
                                        MenuItem(R.drawable.ic_picture_as_pdf, R.string.menu_pdf, "menu_pdf", pro = !state.isPro) {
                                            menuOpen = false
                                            if (viewModel.requirePro(ProFeature.PDF)) {
                                                scope.launch {
                                                    runCatching {
                                                        PdfReportGenerator(context).generate(listOf(goal), state.currency, state.today)
                                                    }
                                                        .onSuccess { ShareUtils.sharePdf(context, it) }
                                                        .onFailure { snackbar.showSnackbar(pdfError) }
                                                }
                                            }
                                        }
                                        MenuItem(R.drawable.ic_content_copy, R.string.menu_duplicate, "menu_duplicate") {
                                            menuOpen = false
                                            viewModel.duplicate("${goal.name} $copySuffix")
                                        }
                                        if (goal.archived) {
                                            MenuItem(R.drawable.ic_unarchive, R.string.menu_unarchive, "menu_unarchive") {
                                                menuOpen = false
                                                viewModel.setArchived(false)
                                            }
                                        } else {
                                            MenuItem(R.drawable.ic_archive, R.string.menu_archive, "menu_archive") {
                                                menuOpen = false
                                                viewModel.setArchived(true)
                                            }
                                        }
                                        MenuItem(R.drawable.ic_delete, R.string.menu_delete, "menu_delete", danger = true) {
                                            menuOpen = false
                                            open("delete")
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
                item(key = "sheet") {
                    ProvideColors(inkAhorro(base)) {
                        val ink = LocalAhorroColors.current
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(ink.bg)
                                .heightIn(min = 560.dp).padding(top = 10.dp, bottom = 120.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(
                                    width = 40.dp,
                                    height = 4.dp,
                                ).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.18f)),
                            )
                            Spacer(Modifier.height(8.dp))
                            UnderlineTabs(
                                listOf(
                                    stringResource(R.string.detail_tab_cells),
                                    stringResource(R.string.detail_tab_progress),
                                    stringResource(R.string.detail_tab_plan),
                                    stringResource(R.string.detail_tab_history),
                                ),
                                tab,
                                { tab = it },
                                Modifier.contentWidth().padding(horizontal = 8.dp).testTag("detail_tabs"),
                            )
                            Column(
                                Modifier.contentWidth().fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when (tab) {
                                    0 -> {
                                        QuickDepositSection(state.currency, onQuick = viewModel::quickDeposit, onManual = {
                                            open("new_deposit")
                                        })
                                        CellsSection(goal, state.currency, onToggle = viewModel::toggleCell)
                                    }
                                    1 -> {
                                        ProgressSection(goal, state.currency)
                                        ChartSection(goal, state.currency, state.today)
                                        CalendarSection(goal, state.streak, state.today)
                                    }
                                    2 -> {
                                        PlanningSection(goal, state.currency, state.pace, state.today, onAddDeadline = { onEdit(goal.id) })
                                        RemindersSection(
                                            goal,
                                            state.isPro,
                                            onAdd = { if (viewModel.canAddReminder()) open("reminder") },
                                            onToggle = { r, on -> viewModel.setReminderEnabled(r.id, on) },
                                            onDelete = { viewModel.deleteReminder(it.id) },
                                        )
                                        SchedulesSection(
                                            goal,
                                            state.currency,
                                            state.isPro,
                                            onAdd = { if (viewModel.requirePro(ProFeature.SCHEDULED)) open("new_schedule") },
                                            onEdit = { if (viewModel.requirePro(ProFeature.SCHEDULED)) open("edit_schedule", it.id) },
                                            onToggle = { sc, enabled -> viewModel.setScheduleEnabled(sc.id, enabled) },
                                        )
                                    }
                                    else -> DepositsSection(goal, state.currency) { open("edit_deposit", it.id) }
                                }
                            }
                        }
                    }
                }
            }
            // Botón flotante: marca la siguiente casilla.
            val next = goal.nextCell
            Column(
                Modifier.align(
                    Alignment.BottomCenter,
                ).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp).contentWidth(),
            ) {
                SnackbarHost(snackbar)
                if (next != null) {
                    val remaining = goal.cells.size - goal.checkedCells
                    LimePill(
                        text = stringResource(R.string.detail_mark_next, MoneyFormatter.formatCompact(next.amountCents, state.currency)),
                        onClick = viewModel::markNext,
                        modifier = Modifier.testTag("mark_next"),
                        leading = { PillBubble { Text("$remaining", color = base.lime, fontWeight = FontWeight.ExtraBold) } },
                        trailing = {
                            PillBubble {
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
            }
        }
        if (goal != null) MilestoneOverlay(celebration, goal, onDismiss = viewModel::dismissCelebration)
    }

    if (goal != null) {
        when (val d = dialog) {
            DetailDialog.NewDeposit -> DepositSheet(null, state.currency, state.today, onDismiss = close, onSave = { amount, note, date ->
                viewModel.addManual(amount, note, date)
                close()
            }, onDelete = {})
            is DetailDialog.EditDeposit -> {
                val deposit = goal.deposits.firstOrNull { it.id == d.depositId }
                if (deposit == null) {
                    close()
                } else {
                    DepositSheet(deposit, state.currency, state.today, onDismiss = close, onSave = { amount, note, date ->
                        viewModel.editDeposit(deposit, amount, note, date)
                        close()
                    }, onDelete = {
                        viewModel.deleteDeposit(deposit)
                        close()
                    })
                }
            }
            DetailDialog.Recalculate -> RecalculateDialog(goal, state.currency, onDismiss = close, onConfirm = { target, onResult ->
                viewModel.recalculate(target) { result ->
                    onResult(result)
                    if (result is RecalculationResult.Ok) close()
                }
            })
            DetailDialog.NewSchedule -> ScheduleDialog(null, state.currency, state.today, onDismiss = close, onSave = {
                    amount,
                    freq,
                    start,
                    note,
                ->
                viewModel.addSchedule(amount, freq, start, note)
                close()
            }, onDelete = {})
            is DetailDialog.EditSchedule -> {
                val schedule = goal.schedules.firstOrNull { it.id == d.scheduleId }
                if (schedule == null) {
                    close()
                } else {
                    ScheduleDialog(schedule, state.currency, state.today, onDismiss = close, onSave = { amount, freq, start, note ->
                        viewModel.updateSchedule(schedule.id, amount, freq, start, note)
                        close()
                    }, onDelete = {
                        viewModel.deleteSchedule(schedule.id)
                        close()
                    })
                }
            }
            DetailDialog.ConfirmDelete -> ConfirmDialog(
                title = stringResource(R.string.delete_goal_title),
                body = stringResource(R.string.delete_goal_body, goal.name),
                confirmLabel = stringResource(R.string.action_delete),
                destructive = true,
                onConfirm = {
                    close()
                    viewModel.delete()
                },
                onDismiss = close,
            )
            DetailDialog.Withdraw -> DepositSheet(null, state.currency, state.today, onDismiss = close, onSave = { amount, note, date ->
                viewModel.withdraw(amount, note, date)
                close()
            }, onDelete = {}, withdraw = true)
            DetailDialog.NewReminder -> ReminderSheet(onDismiss = close, onSave = { mask, minute ->
                viewModel.addReminder(mask, minute)
                close()
            })
            DetailDialog.None -> Unit
        }
    }
}

@Composable
private fun MenuItem(icon: Int, label: Int, tag: String, danger: Boolean = false, pro: Boolean = false, onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    DropdownMenuItem(
        text = { Text(stringResource(label), color = if (danger) MaterialTheme.colorScheme.error else colors.text) },
        leadingIcon = { AppIcon(icon, contentDescription = null, tint = if (danger) MaterialTheme.colorScheme.error else colors.text) },
        trailingIcon = if (pro) {
            {
                AppIcon(
                    R.drawable.ic_workspace_premium,
                    contentDescription = stringResource(R.string.a11y_pro_locked),
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun CoverHeader(goal: Goal) {
    val palette = GoalPalette.of(goal.theme)
    val cover = rememberCoverBitmap(goal.coverPath)
    // Proporción 2,1:1 como mínimo; si la letra es grande, la portada crece en vez de recortar el texto.
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(palette.gradient())) {
        val minHeight = maxWidth / 2.1f
        Box(Modifier.fillMaxWidth().heightIn(min = minHeight)) {
            if (cover != null) {
                Image(
                    cover.asImageBitmap(),
                    contentDescription = stringResource(R.string.a11y_cover, goal.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x1A000000), Color(0x8C000000)))))
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                GoalBadge(goal.icon, goal.theme, size = 40.dp)
                Spacer(Modifier.height(8.dp))
                Text(goal.name, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                goal.motivation?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = Color(0xF2FFFFFF)) }
            }
        }
    }
}

@Composable
private fun MilestoneOverlay(milestone: Milestone?, goal: Goal, onDismiss: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val palette = GoalPalette.of(goal.theme)
    LaunchedEffect(milestone) {
        if (milestone != null) {
            delay(2_800)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = milestone != null,
        enter = if (reduce) fadeIn(tween(0)) else fadeIn(tween(Motion.LONG)) + scaleIn(tween(Motion.LONG), initialScale = 0.85f),
        exit =
        fadeOut(tween(if (reduce) 0 else Motion.MEDIUM)) +
            (if (reduce) scaleOut(tween(0), targetScale = 1f) else scaleOut(tween(Motion.MEDIUM), targetScale = 0.95f)),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x66000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .testTag("milestone_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            val m = milestone ?: Milestone.HALF
            Surface(shape = RoundedCornerShape(28.dp), color = palette.deep, modifier = Modifier.padding(32.dp)) {
                Column(
                    Modifier.padding(28.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(R.drawable.ic_celebration, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(if (m == Milestone.DONE) R.string.milestone_done_title else R.string.milestone_title, m.percent),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(if (m == Milestone.DONE) R.string.milestone_done_body else R.string.milestone_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xF2FFFFFF),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepositSheet(
    deposit: Deposit?,
    currency: AppCurrency,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Long, String, LocalDate) -> Unit,
    onDelete: () -> Unit,
    withdraw: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()

    // Cierra la hoja con su animación y solo después avisa (patrón recomendado por Material 3).
    fun hideThen(action: () -> Unit) {
        sheetScope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }
    val colors = LocalAhorroColors.current
    var amount by rememberSaveable {
        mutableStateOf(deposit?.let { MoneyFormatter.toInput(kotlin.math.abs(it.amountCents), currency) } ?: "")
    }
    var note by rememberSaveable { mutableStateOf(deposit?.note.orEmpty()) }
    var dateDay by rememberSaveable { mutableLongStateOf((deposit?.date ?: today).toEpochDay()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val parsed = parseMoney(amount, currency)
    val amountEditable =
        deposit == null || deposit.type in setOf(DepositType.MANUAL, DepositType.QUICK, DepositType.WITHDRAWAL, DepositType.INITIAL)
    val valid = !amountEditable || (parsed != null && parsed > 0)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(
                    when {
                        withdraw -> R.string.withdraw_title
                        deposit == null -> R.string.deposit_new_title
                        else -> R.string.deposit_edit_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text,
            )
            if (withdraw) Text(stringResource(R.string.withdraw_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            if (amountEditable) {
                MoneyField(
                    value = amount,
                    onValueChange = { amount = it },
                    currency = currency,
                    label = stringResource(R.string.deposit_amount),
                    error = if (amount.isNotBlank() && !valid) stringResource(R.string.error_amount) else null,
                    testTag = "deposit_amount",
                )
            } else {
                Text(
                    stringResource(R.string.deposit_amount_locked, MoneyFormatter.format(kotlin.math.abs(deposit!!.amountCents), currency)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
            if (deposit?.type != DepositType.SCHEDULED) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(140) },
                    label = { Text(stringResource(R.string.deposit_note)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("deposit_note"),
                )
                DateField(stringResource(R.string.deposit_date), LocalDate.ofEpochDay(dateDay), {
                    it?.let { d -> dateDay = d.toEpochDay() }
                }, testTag = "deposit_date")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (deposit != null) {
                    OutlinedButton(onClick = {
                        confirmDelete = true
                    }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("deposit_delete")) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                if (deposit?.type != DepositType.SCHEDULED) {
                    Button(
                        onClick = {
                            val amountToSave = if (amountEditable) parsed!! else kotlin.math.abs(deposit!!.amountCents)
                            val dateToSave = LocalDate.ofEpochDay(dateDay)
                            hideThen { onSave(amountToSave, note, dateToSave) }
                        },
                        enabled = valid,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("deposit_save"),
                    ) { Text(stringResource(R.string.action_save)) }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.deposit_delete_title),
            body = stringResource(
                if (deposit?.type ==
                    DepositType.CELL
                ) {
                    R.string.deposit_delete_cell_body
                } else {
                    R.string.deposit_delete_body
                },
            ),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                hideThen(onDelete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
internal fun RecalculateDialog(
    goal: Goal,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onConfirm: (Long, (RecalculationResult) -> Unit) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(MoneyFormatter.toInput(goal.targetCents, currency)) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val parsed = parseMoney(text, currency)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.recalc_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.recalc_body))
                Text(
                    stringResource(R.string.recalc_saved, MoneyFormatter.format(goal.savedCents, currency)),
                    style = MaterialTheme.typography.bodySmall,
                )
                MoneyField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    currency = currency,
                    label = stringResource(R.string.recalc_new_target),
                    error = error?.let { stringResource(it) },
                    testTag = "recalc_input",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = parsed
                    if (value == null || value <= 0) {
                        error = R.string.error_amount
                    } else {
                        onConfirm(value) { result ->
                            error = when (result) {
                                RecalculationResult.BelowSaved -> R.string.recalc_error_below
                                RecalculationResult.Invalid -> R.string.error_amount
                                is RecalculationResult.Ok -> null
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("recalc_confirm"),
            ) { Text(stringResource(R.string.recalc_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleDialog(
    schedule: Schedule?,
    currency: AppCurrency,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Long, Frequency, LocalDate, String) -> Unit,
    onDelete: () -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf(schedule?.let { MoneyFormatter.toInput(it.amountCents, currency) } ?: "") }
    var frequency by rememberSaveable { mutableStateOf(schedule?.frequency ?: Frequency.WEEKLY) }
    var startDay by rememberSaveable { mutableLongStateOf((schedule?.startDate ?: today).toEpochDay()) }
    var note by rememberSaveable { mutableStateOf(schedule?.note.orEmpty()) }
    val parsed = parseMoney(amount, currency)
    val valid = parsed != null && parsed > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(if (schedule == null) R.string.schedule_new_title else R.string.schedule_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MoneyField(amount, { amount = it }, currency, stringResource(R.string.deposit_amount), testTag = "schedule_amount")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    Frequency.entries.forEachIndexed { index, f ->
                        SegmentedButton(
                            selected = frequency == f,
                            onClick = { frequency = f },
                            shape = SegmentedButtonDefaults.itemShape(index, Frequency.entries.size),
                        ) { Text(stringResource(frequencyRes(f)), maxLines = 1) }
                    }
                }
                DateField(stringResource(R.string.schedule_start), LocalDate.ofEpochDay(startDay), {
                    it?.let { d ->
                        startDay =
                            d.toEpochDay()
                    }
                }, testTag = "schedule_start")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(140) },
                    label = { Text(stringResource(R.string.deposit_note)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.schedule_hint), style = MaterialTheme.typography.bodySmall)
                if (schedule != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.schedule_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(parsed!!, frequency, LocalDate.ofEpochDay(startDay), note)
            }, enabled = valid, modifier = Modifier.testTag("schedule_save")) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
