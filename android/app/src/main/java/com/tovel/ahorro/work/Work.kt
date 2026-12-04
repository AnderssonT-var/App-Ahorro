package com.tovel.ahorro.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.R
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.ReminderPolicy
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Programa los trabajos en segundo plano. Interfaz para poder reemplazarla en pruebas. */
interface WorkScheduler {
    fun scheduleScheduledDeposits()
    fun runScheduledDepositsNow()
    fun setReminderEnabled(enabled: Boolean)

    /** Revisión periódica de aportes en metas compartidas (solo si participas en alguna). */
    fun setSharedWatch(enabled: Boolean)
}

@Singleton
class WorkManagerScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val time: TimeProvider,
) : WorkScheduler {
    private val workManager get() = WorkManager.getInstance(context)

    override fun scheduleScheduledDeposits() {
        val request = PeriodicWorkRequestBuilder<ScheduledDepositWorker>(6, TimeUnit.HOURS).build()
        workManager.enqueueUniquePeriodicWork(SCHEDULED_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun runScheduledDepositsNow() {
        workManager.enqueue(OneTimeWorkRequestBuilder<ScheduledDepositWorker>().build())
    }

    override fun setReminderEnabled(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(REMINDER_WORK)
            return
        }
        // Primera ejecución a las 19:00 locales y luego cada día.
        val now = ZonedDateTime.ofInstant(time.now(), time.zone())
        var next = now.with(LocalTime.of(19, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(REMINDER_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    override fun setSharedWatch(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(SHARED_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<com.tovel.ahorro.shared.SharedContributionWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(SHARED_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val SHARED_WORK = "aportes_compartidos"
        const val SCHEDULED_WORK = "depositos_programados"
        const val REMINDER_WORK = "recordatorio_inteligente"
    }
}

/** Registra los depósitos programados vencidos (solo con Ahorro Pro). */
@HiltWorker
class ScheduledDepositWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GoalRepository,
    private val billing: BillingRepository,
    private val settings: SettingsStore,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val isPro = billing.isPro.value || settings.current().proCached
        if (isPro) repository.processSchedules()
        return Result.success()
    }
}

/** Recordatorio inteligente: máximo uno al día y solo si lleva X días sin ahorrar. */
@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GoalRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = settings.current()
        val today = time.today()
        val last = repository.lastActiveDepositDay()
        val first = repository.firstActiveGoalDay()
        val should = ReminderPolicy.shouldRemind(
            enabled = prefs.remindersEnabled,
            hasActiveGoals = repository.countActive() > 0,
            lastDepositDay = last,
            firstGoalDay = first,
            today = today,
            thresholdDays = prefs.reminderDays,
            lastNotifiedDay = prefs.lastReminderDay,
        )
        if (should) {
            val days = ReminderPolicy.daysWithoutSaving(last, first, today).toInt()
            if (Notifications.showReminder(applicationContext, days)) settings.setLastReminderDay(today)
        }
        return Result.success()
    }
}

object Notifications {
    const val CHANNEL_ID = "recordatorios"
    private const val REMINDER_ID = 1001

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showReminder(context: Context, days: Int): Boolean {
        if (!canPost(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags =
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(context.resources.getQuantityString(R.plurals.reminder_body, days, days))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(REMINDER_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
