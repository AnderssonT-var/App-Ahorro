package com.tovel.ahorro.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.R
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.core.ApplicationScope
import com.tovel.ahorro.core.WidgetUpdater
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.ui.components.iconRes
import com.tovel.ahorro.ui.theme.GoalPalette
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun repository(): GoalRepository
    fun billing(): BillingRepository
    fun settings(): SettingsStore
}

data class WidgetState(val goal: GoalSummary?, val isPro: Boolean, val currency: AppCurrency)

/** Elige la meta activa: la más reciente sin completar y con casillas pendientes. */
fun pickWidgetGoal(goals: List<GoalSummary>): GoalSummary? {
    val active = goals.filter { !it.archived }
    return active.firstOrNull { !it.isCompleted && it.nextCellCents != null } ?: active.firstOrNull()
}

class AhorroWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val flow = combine(entry.repository().summaries, entry.billing().isPro, entry.settings().settings) { goals, pro, prefs ->
            WidgetState(pickWidgetGoal(goals), pro || prefs.proCached, prefs.currency)
        }
        val initial = flow.first()
        provideContent {
            val state by flow.collectAsState(initial)
            GlanceTheme { WidgetContent(state) }
        }
    }
}

/** Colores del widget: la misma paleta de la app, con día y noche. */
private object WidgetColors {
    val background = DayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1B1B1A))
    val text = DayNightColorProvider(day = Color(0xFF1B1C1D), night = Color(0xFFEDEDEA))
    val muted = DayNightColorProvider(day = Color(0xFF63666A), night = Color(0xFFA3A29A))
    val track = DayNightColorProvider(day = Color(0xFFECEFF2), night = Color(0xFF2E2E2C))
    val accent = DayNightColorProvider(day = Color(0xFF4D6246), night = Color(0xFF9CA890))
    val onAccent = DayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF14180F))
}

@Composable
private fun WidgetContent(state: WidgetState) {
    val context = LocalContext.current
    val goal = state.goal
    Column(
        modifier = GlanceModifier.fillMaxSize().background(WidgetColors.background).cornerRadius(24.dp).padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        when {
            !state.isPro -> Message(context.getString(R.string.app_name), context.getString(R.string.widget_pro_only))
            goal == null -> Message(context.getString(R.string.app_name), context.getString(R.string.widget_empty))
            else -> {
                val palette = GoalPalette.of(goal.theme)
                val themeColor = DayNightColorProvider(day = palette.tint, night = palette.tintDark)
                val themeDeep = DayNightColorProvider(day = palette.deep, night = palette.tintDark)
                val onThemeDeep = DayNightColorProvider(day = Color.White, night = Color(0xFF14180F))
                Row(verticalAlignment = Alignment.Vertical.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Box(
                        modifier = GlanceModifier.size(30.dp).background(themeDeep).cornerRadius(15.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            ImageProvider(iconRes(goal.icon)),
                            contentDescription = null,
                            modifier = GlanceModifier.size(17.dp),
                            colorFilter = ColorFilter.tint(onThemeDeep),
                        )
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    Text(
                        goal.name,
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = WidgetColors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    )
                    Text("${goal.percent}%", style = TextStyle(color = themeColor, fontWeight = FontWeight.Bold, fontSize = 18.sp))
                }
                Spacer(GlanceModifier.height(8.dp))
                Text(
                    context.getString(
                        R.string.widget_saved_of,
                        MoneyFormatter.formatShort(goal.savedCents, state.currency),
                        MoneyFormatter.formatShort(goal.targetCents, state.currency),
                    ),
                    style = TextStyle(color = WidgetColors.muted, fontSize = 13.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                LinearProgressIndicator(
                    progress = goal.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp).cornerRadius(4.dp),
                    color = themeColor,
                    backgroundColor = WidgetColors.track,
                )
                Spacer(GlanceModifier.height(12.dp))
                val next = goal.nextCellCents
                if (next != null && !goal.isCompleted) {
                    val label = context.getString(R.string.widget_mark_next, MoneyFormatter.formatCompact(next, state.currency))
                    Text(
                        text = label,
                        maxLines = 1,
                        style = TextStyle(
                            color = onThemeDeep,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = GlanceModifier.fillMaxWidth().background(themeDeep).cornerRadius(18.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .semantics { contentDescription = label }
                            .clickable(actionRunCallback<MarkNextCellAction>(actionParametersOf(MarkNextCellAction.GOAL_ID to goal.id))),
                    )
                } else {
                    Text(
                        context.getString(R.string.goal_completed),
                        style = TextStyle(color = themeColor, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Message(title: String, body: String) {
    Text(title, style = TextStyle(color = WidgetColors.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp))
    Spacer(GlanceModifier.height(6.dp))
    Text(body, style = TextStyle(color = WidgetColors.muted, fontSize = 13.sp))
}

class MarkNextCellAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val goalId = parameters[GOAL_ID] ?: return
        val isPro = entry.billing().isPro.value || entry.settings().current().proCached
        if (isPro) entry.repository().markNextCell(goalId)
        AhorroWidget().updateAll(context)
    }

    companion object {
        val GOAL_ID = ActionParameters.Key<Long>("goal_id")
    }
}

class AhorroWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AhorroWidget()
}

@Singleton
class GlanceWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) : WidgetUpdater {
    override fun requestUpdate() {
        scope.launch { runCatching { AhorroWidget().updateAll(context) } }
    }
}
