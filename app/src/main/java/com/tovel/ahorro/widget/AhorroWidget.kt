package com.tovel.ahorro.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.layout.Alignment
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

@Composable
private fun WidgetContent(state: WidgetState) {
    val context = LocalContext.current
    val goal = state.goal
    Column(
        modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(20.dp).padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        when {
            !state.isPro -> {
                Text(
                    context.getString(R.string.app_name),
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    context.getString(R.string.widget_pro_only),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                )
            }
            goal == null -> {
                Text(
                    context.getString(R.string.app_name),
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    context.getString(R.string.widget_empty),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                )
            }
            else -> {
                Row(verticalAlignment = Alignment.Vertical.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    Image(ImageProvider(iconRes(goal.icon)), contentDescription = null, modifier = GlanceModifier.size(20.dp))
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        goal.name,
                        maxLines = 1,
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Text(
                    context.getString(
                        R.string.widget_saved_of,
                        MoneyFormatter.formatShort(goal.savedCents, state.currency),
                        MoneyFormatter.formatShort(goal.targetCents, state.currency),
                    ),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                LinearProgressIndicator(
                    progress = goal.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                    color = GlanceTheme.colors.primary,
                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                )
                Spacer(GlanceModifier.height(10.dp))
                val next = goal.nextCellCents
                if (next != null && !goal.isCompleted) {
                    val label = context.getString(R.string.widget_mark_next, MoneyFormatter.format(next, state.currency))
                    Text(
                        text = label,
                        style = TextStyle(color = GlanceTheme.colors.onPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp),
                        modifier = GlanceModifier.fillMaxWidth().background(GlanceTheme.colors.primary).cornerRadius(14.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .semantics { contentDescription = label }
                            .clickable(actionRunCallback<MarkNextCellAction>(actionParametersOf(MarkNextCellAction.GOAL_ID to goal.id))),
                    )
                } else {
                    Text(
                        context.getString(R.string.goal_completed),
                        style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    )
                }
            }
        }
    }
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
