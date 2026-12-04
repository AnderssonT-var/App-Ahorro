package com.tovel.ahorro.shared

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.R
import com.tovel.ahorro.core.ApplicationScope
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.ContributionAlerts
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.work.Notifications
import com.tovel.ahorro.work.WorkScheduler
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Notificaciones de aportes ajenos en metas compartidas. */
object SharedNotifications {
    const val CHANNEL_ID = "aportes_compartidos"
    const val EXTRA_SHARED_GOAL = "shared_goal_id"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.shared_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.shared_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(context: Context, alert: ContributionAlerts.Alert, goal: SharedGoal) {
        if (!Notifications.canPost(context)) return
        val last = alert.contributions.last()
        val text = if (alert.contributions.size == 1) {
            context.getString(R.string.shared_notif_one, last.name, MoneyFormatter.format(last.amountCents, goal.currency), alert.goalName)
        } else {
            val total = alert.contributions.sumOf { it.amountCents }
            context.resources.getQuantityString(
                R.plurals.shared_notif_many,
                alert.contributions.size,
                alert.contributions.size,
                MoneyFormatter.format(total, goal.currency),
                alert.goalName,
            )
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_SHARED_GOAL, alert.goalId)
        }
        val pending = PendingIntent.getActivity(
            context,
            alert.goalId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.shared_notif_title, goal.percent))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(alert.goalId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Sin permiso de notificaciones: no se avisa.
        }
    }
}

/**
 * Revisa aportes nuevos de otras personas y avisa. Se usa en primer plano (en vivo) y desde
 * el trabajo periódico (con la app cerrada).
 */
@Singleton
class SharedAlertChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: SharedGoalsRepository,
    private val settings: SettingsStore,
) {
    suspend fun process(goals: List<SharedGoal>) {
        val seen = settings.current().sharedSeenAt
        val latest = ContributionAlerts.latest(goals) ?: return
        if (seen == 0L) {
            // Primera revisión: no se avisa de lo que pasó antes de unirse.
            settings.setSharedSeenAt(latest.toEpochMilli())
            return
        }
        val alerts = ContributionAlerts.newFromOthers(goals, repository.myUid, Instant.ofEpochMilli(seen))
        alerts.forEach { alert -> goals.firstOrNull { it.id == alert.goalId }?.let { SharedNotifications.show(context, alert, it) } }
        if (latest.toEpochMilli() > seen) settings.setSharedSeenAt(latest.toEpochMilli())
    }

    suspend fun lastSeen(): Instant = Instant.ofEpochMilli(settings.current().sharedSeenAt)

    /** Marca como visto hasta ahora (al crear o unirse a una meta). */
    suspend fun markSeenNow() {
        settings.setSharedSeenAt(System.currentTimeMillis())
    }
}

/** Con la app abierta: escucha las metas compartidas en vivo y programa la revisión periódica. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SharedLiveWatcher @Inject constructor(
    private val repository: SharedGoalsRepository,
    private val settings: SettingsStore,
    private val checker: SharedAlertChecker,
    private val work: WorkScheduler,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private var started = false

    fun start() {
        if (started || !repository.isAvailable) return
        started = true
        scope.launch {
            settings.settings.map { it.sharedName != null }.distinctUntilChanged()
                .flatMapLatest { used -> if (used) repository.goals() else emptyFlow() }
                .collect { goals ->
                    work.setSharedWatch(goals.isNotEmpty())
                    checker.process(goals)
                }
        }
    }
}

/** Cada ~15 minutos (mínimo de Android) con conexión: avisa de aportes nuevos con la app cerrada. */
@HiltWorker
class SharedContributionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: SharedGoalsRepository,
    private val checker: SharedAlertChecker,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!repository.isAvailable) return Result.success()
        return try {
            checker.process(repository.fetchOnce(checker.lastSeen()))
            Result.success()
        } catch (_: SharedException) {
            Result.retry()
        }
    }
}
