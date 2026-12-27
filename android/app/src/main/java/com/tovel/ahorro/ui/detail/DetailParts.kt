package com.tovel.ahorro.ui.detail

import android.app.Activity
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.GoalReminder
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.GoalArt
import com.tovel.ahorro.ui.components.RoundButton
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** Íconos oscuros en la barra de estado mientras la pantalla tiene cabecera crema. */
@Composable
fun LightStatusBar() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = true
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
}

/** Cabecera crema: botones redondos negros, título grande, plato con el ícono o la foto y el porcentaje. */
@Composable
fun CreamHeader(goal: Goal, currency: AppCurrency, streakDays: Int, onBack: () -> Unit, menu: @Composable () -> Unit) {
    val colors = LocalAhorroColors.current
    Column(Modifier.fillMaxWidth().statusBarsPadding().contentWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 26.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(
                R.drawable.ic_arrow_back,
                stringResource(R.string.action_back),
                onBack,
                Modifier.testTag("detail_back"),
                container = Color(0xFF1B4532),
                tint = Color.White,
            )
            Spacer(Modifier.weight(1f))
            if (goal.archived) {
                Text(
                    stringResource(R.string.detail_archived_tag),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEEE2CB),
                    modifier = Modifier.clip(
                        RoundedCornerShape(12.dp),
                    ).background(Color(0xFF1B4532)).padding(horizontal = 10.dp, vertical = 5.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            menu()
        }
        Spacer(Modifier.height18())
        Text(goal.name, style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 34.sp), color = colors.text)
        Spacer(Modifier.size(6.dp))
        Text(
            stringResource(
                R.string.goal_saved_of,
                MoneyFormatter.format(goal.savedCents, currency),
                MoneyFormatter.format(goal.targetCents, currency),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
        )
        goal.motivation?.let {
            Text("“$it”", style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.size(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalArt(goal.icon, goal.theme, goal.coverPath, size = 104.dp, circle = true)
            Spacer(Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${goal.percent} %",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp),
                    color = colors.text,
                    modifier = Modifier.testTag("detail_percent"),
                )
                Text(
                    if (goal.isCompleted) {
                        stringResource(
                            R.string.goal_done_tag,
                        )
                    } else {
                        stringResource(R.string.goal_left_tag, MoneyFormatter.formatCompact(goal.remainingCents, currency))
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.accent,
                )
                Text(
                    stringResource(R.string.detail_streak_cells, streakDays, goal.checkedCells, goal.cells.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
        }
    }
}

private fun Modifier.height18() = this.size(18.dp)

/** Recordatorios de la meta (pestaña Plan). */
@Composable
fun RemindersSection(
    goal: Goal,
    isPro: Boolean,
    onAdd: () -> Unit,
    onToggle: (GoalReminder, Boolean) -> Unit,
    onDelete: (GoalReminder) -> Unit,
) {
    val colors = LocalAhorroColors.current
    AhorroCard(Modifier.testTag("reminders_section")) {
        SectionLabel(stringResource(R.string.reminders_title))
        Spacer(Modifier.size(6.dp))
        if (goal.reminders.isEmpty()) {
            Text(stringResource(R.string.reminders_empty), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        goal.reminders.forEach { r ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(colors.chip), contentAlignment = Alignment.Center) {
                    AppIcon(R.drawable.ic_notifications, contentDescription = null, tint = colors.lime, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(formatMinute(r.minuteOfDay), style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text(daysText(r.days), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
                RoundButton(R.drawable.ic_delete, stringResource(R.string.action_delete), {
                    onDelete(r)
                }, size = 40.dp, container = Color.Transparent, tint = colors.muted)
                Switch(checked = r.enabled, onCheckedChange = { onToggle(r, it) }, modifier = Modifier.testTag("reminder_switch_${r.id}"))
            }
        }
        TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp).testTag("reminder_add")) {
            Text("+ " + stringResource(R.string.reminders_add), color = colors.accent)
            if (!isPro && goal.reminders.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                AppIcon(
                    R.drawable.ic_workspace_premium,
                    contentDescription = stringResource(R.string.a11y_pro_locked),
                    tint = colors.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun daysText(days: List<DayOfWeek>): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return when {
        days.size == 7 -> stringResource(R.string.reminders_every_day)
        days.size == 5 && days.none { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY } -> stringResource(R.string.reminders_weekdays)
        else -> days.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}

fun formatMinute(minute: Int): String =
    LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))

private val TIME_OPTIONS = listOf(7 * 60, 12 * 60, 18 * 60, 20 * 60, 21 * 60 + 30)

/** Hoja para crear un recordatorio: días en círculos y la hora. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderSheet(onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    val colors = LocalAhorroColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var mask by rememberSaveable { mutableIntStateOf(GoalReminder.maskOf(listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))) }
    var minute by rememberSaveable { mutableIntStateOf(20 * 60) }
    var saving by rememberSaveable { mutableStateOf(false) }
    val days = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.reminders_new), style = MaterialTheme.typography.titleLarge, color = colors.text)
            Text(
                if (days.isEmpty()) {
                    stringResource(
                        R.string.reminders_pick_day,
                    )
                } else {
                    stringResource(R.string.reminders_preview, daysText(days), formatMinute(minute))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
            Text(stringResource(R.string.reminders_days), style = MaterialTheme.typography.titleSmall, color = colors.text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DayOfWeek.entries.forEach { d ->
                    val on = mask and (1 shl (d.value - 1)) != 0
                    val label = d.getDisplayName(TextStyle.NARROW, locale)
                    val full = d.getDisplayName(TextStyle.FULL, locale)
                    Box(
                        Modifier.size(42.dp).clip(CircleShape)
                            .then(
                                if (on) {
                                    Modifier.background(
                                        colors.lime,
                                    )
                                } else {
                                    Modifier.border(1.dp, colors.muted.copy(alpha = 0.5f), CircleShape)
                                },
                            )
                            .clickable(role = Role.Checkbox) { mask = mask xor (1 shl (d.value - 1)) }
                            .semantics {
                                contentDescription = full
                                selected = on
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = if (on) colors.onLime else colors.text, fontWeight = FontWeight.ExtraBold) }
                }
            }
            Text(stringResource(R.string.reminders_time), style = MaterialTheme.typography.titleSmall, color = colors.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TIME_OPTIONS.forEach { m ->
                    val on = m == minute
                    Box(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                            .then(
                                if (on) {
                                    Modifier.background(
                                        colors.lime,
                                    )
                                } else {
                                    Modifier.border(1.dp, colors.muted.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                },
                            )
                            .clickable(role = Role.RadioButton) { minute = m }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(formatMinute(m), color = if (on) colors.onLime else colors.text, fontWeight = FontWeight.Bold) }
                }
            }
            Button(
                onClick = {
                    if (!saving) {
                        saving = true
                        scope.launch { sheetState.hide() }.invokeOnCompletion { onSave(mask, minute) }
                    }
                },
                enabled = mask and 0x7F != 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("reminder_save"),
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}
