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
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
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

    /** Vuelve a calcular el próximo recordatorio por meta (días y hora que eligió la persona). */
    fun rescheduleGoalReminders() {}

    /** Respaldo diario en Google Drive (solo si la persona conectó su cuenta). */
    fun setGoogleBackup(enabled: Boolean) {}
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

    override fun rescheduleGoalReminders() {
        workManager.enqueueUniqueWork(
            GOAL_REMINDER_PLAN,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<GoalReminderWorker>().setInputData(workDataOf(GoalReminderWorker.KEY_PLAN_ONLY to true)).build(),
        )
    }

    override fun setGoogleBackup(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(GOOGLE_BACKUP_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<GoogleBackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        workManager.enqueueUniquePeriodicWork(GOOGLE_BACKUP_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val GOOGLE_BACKUP_WORK = "respaldo_google"
        const val GOAL_REMINDER_PLAN = "recordatorios_metas_plan"
        const val GOAL_REMINDER_WORK = "recordatorios_metas"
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

/**
 * Recordatorios por meta. Un solo trabajo pendiente a la vez: espera hasta el próximo
 * recordatorio activo, avisa de los que tocan en ese minuto y se vuelve a programar.
 */
@HiltWorker
class GoalReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GoalRepository,
    private val time: TimeProvider,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val now = ZonedDateTime.ofInstant(time.now(), time.zone())
        val active = repository.activeReminders()
        if (!inputData.getBoolean(KEY_PLAN_ONLY, false)) {
            val dueIds = inputData.getLongArray(KEY_DUE)?.toSet().orEmpty()
            active.filter { it.first.id in dueIds }.forEach { (reminder, goalName) ->
                Notifications.showGoalReminder(applicationContext, reminder.id, reminder.goalId, goalName)
            }
        }
        // Próximo aviso: el más cercano entre todos los recordatorios activos.
        val upcoming = active.mapNotNull { (r, _) -> r.nextAfter(now.plusSeconds(30))?.let { r.id to it } }
        val next = upcoming.minByOrNull { it.second } ?: return Result.success()
        val dueAtNext = upcoming.filter { it.second == next.second }.map { it.first }.toLongArray()
        val delay = Duration.between(now, next.second).toMillis().coerceAtLeast(0)
        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            WorkManagerScheduler.GOAL_REMINDER_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<GoalReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_DUE to dueAtNext))
                .build(),
        )
        return Result.success()
    }

    companion object {
        const val KEY_DUE = "due"
        const val KEY_PLAN_ONLY = "plan_only"
    }
}

/** Sube el respaldo diario a la carpeta privada de la app en Google Drive. */
@HiltWorker
class GoogleBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val google: com.tovel.ahorro.data.backup.GoogleBackupManager,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (google.backupNow()) {
        com.tovel.ahorro.data.backup.GoogleResult.Done -> Result.success()
        // Sin permiso vigente no se insiste: la persona verá en Ajustes que debe volver a conectar.
        is com.tovel.ahorro.data.backup.GoogleResult.NeedsConsent -> Result.success()
        else -> Result.retry()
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

    fun showGoalReminder(context: Context, reminderId: Long, goalId: Long, goalName: String): Boolean {
        if (!canPost(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_GOAL, goalId)
        }
        val pending = PendingIntent.getActivity(
            context,
            (2000 + reminderId).toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.goal_reminder_title, goalName))
            .setContentText(context.getString(R.string.goal_reminder_body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify((2000 + reminderId).toInt(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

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
