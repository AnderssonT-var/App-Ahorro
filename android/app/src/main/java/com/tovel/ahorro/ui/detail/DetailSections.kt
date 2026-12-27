package com.tovel.ahorro.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Cell
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.Milestone
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.PaceStatus
import com.tovel.ahorro.domain.Planning
import com.tovel.ahorro.domain.Schedule
import com.tovel.ahorro.domain.ScheduleCalculator
import com.tovel.ahorro.domain.StreakInfo
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.MoneyField
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.formatDate
import com.tovel.ahorro.ui.components.parseMoney
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields

@Composable
fun ProgressSection(goal: Goal, currency: AppCurrency) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    AhorroCard(Modifier.testTag("progress_section")) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${goal.percent}%",
                style = MaterialTheme.typography.displaySmall,
                color = colors.accent,
                modifier = Modifier.testTag("goal_percent"),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.detail_completed),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        com.tovel.ahorro.ui.components.GoalProgressBar(
            goal.progress,
            colors.lime,
            height = 12.dp,
            label = stringResource(R.string.a11y_progress, goal.percent),
        )
        Spacer(Modifier.height(16.dp))
        val large = LocalDensity.current.fontScale >= LARGE_FONT
        val stats = listOf(
            Triple(R.string.detail_saved, goal.savedCents, "stat_saved"),
            Triple(R.string.detail_remaining, goal.remainingCents, "stat_remaining"),
            Triple(R.string.detail_target, goal.targetCents, "stat_target"),
        )
        if (large) {
            // Letra grande: una estadística por línea para que nada se parta ni se pise.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.forEach { (label, cents, tag) ->
                    Stat(stringResource(label), MoneyFormatter.format(cents, currency), Modifier.fillMaxWidth(), tag)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                stats.forEach { (label, cents, tag) ->
                    Stat(stringResource(label), MoneyFormatter.format(cents, currency), Modifier.weight(1f), tag)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Milestone.entries.forEach { milestone ->
                val reached = milestone.reached(goal.savedCents, goal.targetCents)
                val label = stringResource(R.string.milestone_label, milestone.percent)
                val state = stringResource(if (reached) R.string.milestone_reached else R.string.milestone_pending)
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(if (reached) colors.lime else colors.surface2)
                        .heightIn(min = 32.dp).padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics(mergeDescendants = true) { stateDescription = state },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (reached) {
                        AppIcon(R.drawable.ic_check, contentDescription = null, tint = colors.onLime, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (reached) colors.onLime else colors.muted)
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, tag: String) {
    val colors = LocalAhorroColors.current
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.muted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = colors.text, modifier = Modifier.testTag(tag), maxLines = 2)
    }
}

@Composable
fun QuickDepositSection(currency: AppCurrency, onQuick: (Long) -> Unit, onManual: () -> Unit) {
    val colors = LocalAhorroColors.current
    AhorroCard {
        SectionLabel(stringResource(R.string.detail_quick_deposit))
        Spacer(Modifier.height(10.dp))
        val large = LocalDensity.current.fontScale >= LARGE_FONT
        val quickButton: @Composable (Int, Long, Modifier) -> Unit = { index, cents, modifier ->
            OutlinedButton(
                onClick = { onQuick(cents) },
                modifier = modifier.heightIn(min = 48.dp).testTag("quick_$index"),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.7f)),
            ) {
                Text(
                    "+" + MoneyFormatter.formatCompact(cents, currency),
                    textAlign = TextAlign.Center,
                    softWrap = false,
                    color = colors.accent,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        if (large) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currency.quickDepositsCents.forEachIndexed { index, cents -> quickButton(index, cents, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                currency.quickDepositsCents.forEachIndexed { index, cents -> quickButton(index, cents, Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onManual, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manual_deposit")) {
            AppIcon(R.drawable.ic_edit_note, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.detail_manual_deposit))
        }
        Text(
            stringResource(R.string.detail_quick_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CellsSection(goal: Goal, currency: AppCurrency, onToggle: (Cell) -> Unit) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val haptics = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visible = if (expanded || goal.cells.size <= COLLAPSED_CELLS) goal.cells else goal.cells.take(COLLAPSED_CELLS)
    AhorroCard(Modifier.testTag("cells_section")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.detail_cells), Modifier.weight(1f))
            Text(
                stringResource(R.string.goal_cells_progress, goal.checkedCells, goal.cells.size),
                style = MaterialTheme.typography.labelLarge,
                color = colors.muted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.detail_cells_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.forEachIndexed { index, cell ->
                val amount = MoneyFormatter.format(cell.amountCents, currency)
                val description = stringResource(R.string.a11y_cell, index + 1, amount)
                val state = stringResource(if (cell.isChecked) R.string.a11y_checked else R.string.a11y_unchecked)
                Box(
                    Modifier
                        .widthIn(min = 72.dp)
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(if (cell.isChecked) colors.lime else colors.surface2)
                        .toggleable(value = cell.isChecked, role = Role.Checkbox) {
                            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                            onToggle(cell)
                        }
                        .semantics {
                            contentDescription = description
                            stateDescription = state
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("cell_$index"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (cell.isChecked) {
                            AppIcon(
                                R.drawable.ic_check,
                                contentDescription = null,
                                tint = colors.onLime,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            MoneyFormatter.formatShort(cell.amountCents, currency),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (cell.isChecked) colors.onLime else colors.text,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        if (goal.cells.size > COLLAPSED_CELLS) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp).testTag("cells_expand")) {
                Text(
                    if (expanded) {
                        stringResource(R.string.detail_cells_less)
                    } else {
                        pluralStringResource(
                            R.plurals.detail_cells_more,
                            goal.cells.size - COLLAPSED_CELLS,
                            goal.cells.size - COLLAPSED_CELLS,
                        )
                    },
                )
            }
        }
    }
}

private const val COLLAPSED_CELLS = 40

/** A partir de esta escala de letra los grupos horizontales pasan a una columna. */
private const val LARGE_FONT = 1.5f

/** Gráfico de avance: ahorro acumulado por fecha frente a la meta. */
@Composable
fun ChartSection(goal: Goal, currency: AppCurrency, today: LocalDate) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    val points = remember(goal.deposits) {
        val byDay = goal.deposits.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amountCents } }.toSortedMap()
        var running = 0L
        byDay.map { (day, sum) ->
            running += sum
            day to running
        }
    }
    val description =
        stringResource(
            R.string.a11y_chart,
            MoneyFormatter.format(goal.savedCents, currency),
            MoneyFormatter.format(goal.targetCents, currency),
        )
    AhorroCard {
        SectionLabel(stringResource(R.string.detail_chart))
        Spacer(Modifier.height(12.dp))
        if (points.isEmpty()) {
            Text(stringResource(R.string.detail_chart_empty), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            return@AhorroCard
        }
        val start = points.first().first
        val end = maxOf(today, points.last().first)
        val span = (end.toEpochDay() - start.toEpochDay()).coerceAtLeast(1)
        val maxY = maxOf(goal.targetCents, points.last().second).coerceAtLeast(1)
        val line = colors.lime
        val grid = colors.border
        val targetColor = colors.muted
        Canvas(Modifier.fillMaxWidth().aspectRatio(2.2f).semantics { contentDescription = description }) {
            val w = size.width
            val h = size.height
            fun x(day: LocalDate) = ((day.toEpochDay() - start.toEpochDay()).toFloat() / span) * w
            fun y(v: Long) = h - (v.toFloat() / maxY) * h
            for (i in 1..3) drawLine(grid, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
            drawLine(
                targetColor,
                Offset(0f, y(goal.targetCents)),
                Offset(w, y(goal.targetCents)),
                2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            )
            val path = Path().apply {
                moveTo(0f, h)
                points.forEach { (day, value) ->
                    lineTo(x(day), y(value))
                }
                lineTo(x(end), y(points.last().second))
            }
            val fill = Path().apply {
                addPath(path)
                lineTo(x(end), h)
                lineTo(0f, h)
                close()
            }
            drawPath(fill, line.copy(alpha = 0.14f))
            drawPath(path, line, style = Stroke(width = 5f, cap = StrokeCap.Round))
            drawCircle(line, 7f, Offset(x(points.last().first), y(points.last().second)))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(formatDate(start), style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.weight(1f))
            Text(formatDate(end), style = MaterialTheme.typography.labelSmall, color = colors.muted)
        }
    }
}

/** Calendario mensual con los días en que se ahorró y la racha. */
@Composable
fun CalendarSection(goal: Goal, streak: StreakInfo, today: LocalDate) {
    val colors = LocalAhorroColors.current
    val palette = GoalPalette.of(goal.theme)
    var monthIndex by rememberSaveable { mutableLongStateOf(YearMonth.from(today).let { it.year * 12L + it.monthValue - 1 }) }
    val month = YearMonth.of((monthIndex / 12).toInt(), (monthIndex % 12).toInt() + 1)
    val days = remember(goal.deposits) { goal.savingDays.toSet() }
    val locale = LocalConfiguration.current.locales[0]
    val firstDayOfWeek: DayOfWeek = WeekFields.of(locale).firstDayOfWeek
    val monthTitle = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
    AhorroCard(Modifier.testTag("calendar_section")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.detail_calendar))
                Text(monthTitle, style = MaterialTheme.typography.titleMedium, color = colors.text)
            }
            IconButton(onClick = {
                monthIndex--
            }) { AppIcon(R.drawable.ic_chevron_left, contentDescription = stringResource(R.string.a11y_prev_month)) }
            IconButton(onClick = { monthIndex++ }, enabled = month < YearMonth.from(today)) {
                AppIcon(
                    R.drawable.ic_chevron_right,
                    contentDescription = stringResource(R.string.a11y_next_month),
                    tint = if (month <
                        YearMonth.from(today)
                    ) {
                        colors.text
                    } else {
                        colors.border
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                val dow = firstDayOfWeek.plus(i.toLong())
                Text(
                    dow.getDisplayName(TextStyle.NARROW, locale),
                    modifier = Modifier.weight(1f).clearAndSetSemantics { },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
            }
        }
        val first = month.atDay(1)
        val offset = ((first.dayOfWeek.value - firstDayOfWeek.value) + 7) % 7
        val total = offset + month.lengthOfMonth()
        val rows = (total + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNumber = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f).heightIn(min = 44.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNumber)
                            val saved = date in days
                            val isToday = date == today
                            val dateText = formatDate(date)
                            val stateText = stringResource(if (saved) R.string.a11y_day_saved else R.string.a11y_day_not_saved)
                            Box(
                                Modifier.sizeIn(minWidth = 38.dp, minHeight = 38.dp).clip(CircleShape)
                                    .background(if (saved) colors.lime else Color.Transparent)
                                    .border(
                                        if (isToday) 2.dp else 0.dp,
                                        if (isToday) colors.lime else Color.Transparent,
                                        CircleShape,
                                    )
                                    .semantics(mergeDescendants = true) { contentDescription = "$dateText, $stateText" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$dayNumber",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (saved) colors.onLime else colors.text,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StreakMetric(
                R.drawable.ic_local_fire_department,
                stringResource(R.string.detail_streak_current),
                pluralStringResource(R.plurals.days, streak.current, streak.current),
                "streak_current",
            )
            StreakMetric(
                R.drawable.ic_star_fill,
                stringResource(R.string.detail_streak_best),
                pluralStringResource(R.plurals.days, streak.best, streak.best),
                "streak_best",
            )
            StreakMetric(
                R.drawable.ic_calendar_month,
                stringResource(R.string.detail_active_days),
                pluralStringResource(R.plurals.days, streak.activeDays, streak.activeDays),
                "active_days",
            )
        }
    }
}

@Composable
private fun StreakMetric(icon: Int, label: String, value: String, tag: String) {
    val colors = LocalAhorroColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}.testTag(tag)) {
        AppIcon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = colors.text)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, textAlign = TextAlign.Center)
    }
}

@Composable
fun PlanningSection(goal: Goal, currency: AppCurrency, pace: PaceStatus, today: LocalDate, onAddDeadline: () -> Unit) {
    val colors = LocalAhorroColors.current
    var weeklyText by rememberSaveable { mutableStateOf("") }
    AhorroCard(Modifier.testTag("planning_section")) {
        SectionLabel(stringResource(R.string.detail_pace))
        Spacer(Modifier.height(8.dp))
        when (pace) {
            PaceStatus.NoDeadline -> {
                Text(stringResource(R.string.detail_no_deadline), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                TextButton(onClick = onAddDeadline, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.detail_add_deadline))
                }
            }
            PaceStatus.Completed -> Text(
                stringResource(R.string.goal_completed),
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent,
            )
            is PaceStatus.OnTrack -> {
                Text(
                    // Redondeado hacia arriba a unidades enteras: así se llega a tiempo y sin decimales.
                    stringResource(
                        R.string.detail_pace_value,
                        MoneyFormatter.formatCompact(((pace.weeklyCents + 99) / 100) * 100, currency),
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                    modifier = Modifier.testTag("pace_value"),
                )
                Text(
                    pluralStringResource(
                        R.plurals.detail_pace_weeks,
                        pace.weeksLeft.toInt(),
                        pace.weeksLeft.toInt(),
                        formatDate(goal.deadline!!),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
            is PaceStatus.Overdue -> Text(
                pluralStringResource(
                    R.plurals.detail_overdue,
                    pace.daysLate.toInt(),
                    pace.daysLate.toInt(),
                    MoneyFormatter.format(pace.remainingCents, currency),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel(stringResource(R.string.detail_simulator))
        Spacer(Modifier.height(8.dp))
        MoneyField(
            value = weeklyText,
            onValueChange = { weeklyText = it },
            currency = currency,
            label = stringResource(R.string.detail_simulator_label),
            testTag = "simulator_input",
        )
        val weekly = parseMoney(weeklyText, currency)
        val result = weekly?.let { Planning.simulateFinish(goal.remainingCents, it, today) }
        if (weeklyText.isNotBlank()) {
            Text(
                text = when {
                    result == null -> stringResource(R.string.detail_simulator_invalid)
                    result.weeks == 0L -> stringResource(R.string.goal_completed)
                    else -> pluralStringResource(
                        R.plurals.detail_simulator_result,
                        result.weeks.toInt(),
                        formatDate(result.finishDate),
                        result.weeks.toInt(),
                    )
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.text,
                modifier = Modifier.padding(top = 4.dp).testTag("simulator_result"),
            )
        }
    }
}

@Composable
fun SchedulesSection(
    goal: Goal,
    currency: AppCurrency,
    isPro: Boolean,
    onAdd: () -> Unit,
    onEdit: (Schedule) -> Unit,
    onToggle: (Schedule, Boolean) -> Unit,
) {
    val colors = LocalAhorroColors.current
    AhorroCard(Modifier.testTag("schedules_section")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.detail_schedules), Modifier.weight(1f))
            if (!isPro) {
                AppIcon(
                    R.drawable.ic_workspace_premium,
                    contentDescription = stringResource(R.string.a11y_pro_locked),
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (goal.schedules.isEmpty()) {
            Text(stringResource(R.string.detail_schedules_empty), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        goal.schedules.forEach { schedule ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                    onEdit(schedule)
                }.heightIn(min = 56.dp).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(R.drawable.ic_event_repeat, contentDescription = null, tint = colors.accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            R.string.schedule_summary,
                            MoneyFormatter.format(schedule.amountCents, currency),
                            stringResource(frequencyRes(schedule.frequency)),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.text,
                    )
                    Text(
                        if (schedule.enabled) {
                            stringResource(
                                R.string.schedule_next,
                                formatDate(ScheduleCalculator.nextDate(schedule)),
                            )
                        } else {
                            stringResource(R.string.schedule_paused)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
                Switch(checked = schedule.enabled, onCheckedChange = { onToggle(schedule, it) })
            }
        }
        TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp).testTag("add_schedule")) {
            AppIcon(R.drawable.ic_add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.detail_schedule_add))
        }
    }
}

fun frequencyRes(f: Frequency) = when (f) {
    Frequency.WEEKLY -> R.string.frequency_weekly
    Frequency.BIWEEKLY -> R.string.frequency_biweekly
    Frequency.MONTHLY -> R.string.frequency_monthly
}

fun depositTypeRes(t: DepositType) = when (t) {
    DepositType.CELL -> R.string.deposit_type_cell
    DepositType.MANUAL -> R.string.deposit_type_manual
    DepositType.QUICK -> R.string.deposit_type_quick
    DepositType.SCHEDULED -> R.string.deposit_type_scheduled
    DepositType.WITHDRAWAL -> R.string.deposit_type_withdrawal
    DepositType.INITIAL -> R.string.deposit_type_initial
}

private fun depositIcon(t: DepositType) = when (t) {
    DepositType.CELL -> R.drawable.ic_check_circle
    DepositType.MANUAL -> R.drawable.ic_edit_note
    DepositType.QUICK -> R.drawable.ic_bolt
    DepositType.SCHEDULED -> R.drawable.ic_event_repeat
    DepositType.WITHDRAWAL -> R.drawable.ic_remove
    DepositType.INITIAL -> R.drawable.ic_star
}

@Composable
fun DepositsSection(goal: Goal, currency: AppCurrency, onSelect: (Deposit) -> Unit) {
    val colors = LocalAhorroColors.current
    val cellNumber = remember(goal.cells) { goal.cells.mapIndexed { i, c -> c.id to i + 1 }.toMap() }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val list = if (showAll) goal.deposits else goal.deposits.take(10)
    AhorroCard(Modifier.testTag("deposits_section")) {
        SectionLabel(stringResource(R.string.detail_deposits))
        Spacer(Modifier.height(6.dp))
        if (goal.deposits.isEmpty()) {
            Text(stringResource(R.string.detail_deposits_empty), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        val today = remember { java.time.LocalDate.now() }
        list.groupBy { it.date }.forEach { (day, items) ->
            val total = items.sumOf { it.amountCents }
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp).testTag("deposit_day_$day"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (day) {
                        today -> stringResource(R.string.day_today)
                        today.minusDays(1) -> stringResource(R.string.day_yesterday)
                        else -> formatDate(day)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    (if (total < 0) "−" else "+") + MoneyFormatter.format(kotlin.math.abs(total), currency),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted,
                )
            }
            items.forEach { deposit -> DepositRow(deposit, cellNumber, currency, onSelect) }
        }
        if (goal.deposits.size > 10) {
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (showAll) R.string.detail_show_less else R.string.detail_show_all))
            }
        }
    }
}

@Composable
private fun DepositRow(deposit: Deposit, cellNumber: Map<Long, Int>, currency: AppCurrency, onSelect: (Deposit) -> Unit) {
    val colors = LocalAhorroColors.current
    val out = deposit.amountCents < 0
    val typeLabel = stringResource(depositTypeRes(deposit.type))
    val title = deposit.note
        ?: deposit.cellId?.let { cellNumber[it] }?.let { stringResource(R.string.deposit_cell_n, it) }
        ?: typeLabel
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelect(deposit) }
            .heightIn(min = 52.dp).padding(vertical = 4.dp).testTag("deposit_${deposit.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(colors.chip), contentAlignment = Alignment.Center) {
            AppIcon(
                depositIcon(deposit.type),
                contentDescription = null,
                tint = if (out) colors.danger else colors.lime,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (title != typeLabel) {
                Text(typeLabel, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1)
            }
        }
        Text(
            (if (out) "−" else "+") + MoneyFormatter.format(kotlin.math.abs(deposit.amountCents), currency),
            style = MaterialTheme.typography.titleSmall,
            color = if (out) colors.danger else colors.accent,
        )
    }
}
