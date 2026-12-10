package com.tovel.ahorro.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tovel.ahorro.R
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.billing.RestoreResult
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.backup.BackupCodec
import com.tovel.ahorro.data.backup.BackupResult
import com.tovel.ahorro.data.settings.AppSettings
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.shared.SharedException
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.ui.shared.sharedErrorRes
import com.tovel.ahorro.work.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsState(
    val settings: AppSettings = AppSettings(),
    val isPro: Boolean = false,
    val privacyOptionsRequired: Boolean = false,
    val sharedAvailable: Boolean = false,
)

sealed interface SettingsEvent {
    data class Message(val message: Int) : SettingsEvent
    data class NeedsPro(val feature: ProFeature) : SettingsEvent
    data class ConfirmImport(val goals: Int, val payload: BackupResult.Valid) : SettingsEvent
    data class OpenConsent(val intent: android.app.PendingIntent) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val billing: BillingRepository,
    private val repository: GoalRepository,
    private val work: WorkScheduler,
    private val time: TimeProvider,
    ads: AdsController,
    private val shared: SharedGoalsRepository,
    private val google: com.tovel.ahorro.data.backup.GoogleBackupManager,
) : ViewModel() {
    val state: StateFlow<SettingsState> = combine(settings.settings, billing.isPro, ads.privacyOptionsRequired) { s, pro, privacy ->
        SettingsState(s, pro || s.proCached, privacy, shared.isAvailable)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events: Flow<SettingsEvent> = _events.receiveAsFlow()

    private fun requirePro(feature: ProFeature): Boolean {
        val pro = state.value.isPro
        if (!pro) _events.trySend(SettingsEvent.NeedsPro(feature))
        return pro
    }

    /** Cambia el nombre local y, si ya participa en metas compartidas, también en ellas. */
    fun setSharedName(name: String) = viewModelScope.launch {
        val clean = SharedRules.cleanName(name) ?: return@launch
        val hadName = settings.current().sharedName != null
        try {
            if (hadName) shared.rename(clean)
            settings.setSharedName(clean)
            _events.send(SettingsEvent.Message(R.string.settings_shared_name_saved))
        } catch (e: SharedException) {
            _events.send(SettingsEvent.Message(sharedErrorRes(e.error)))
        }
    }

    fun deleteSharedData() = viewModelScope.launch {
        try {
            shared.deleteAllMyData()
            work.setSharedWatch(false)
            _events.send(SettingsEvent.Message(R.string.settings_shared_deleted))
        } catch (e: SharedException) {
            _events.send(SettingsEvent.Message(sharedErrorRes(e.error)))
        }
    }

    fun setCurrency(currency: AppCurrency) = viewModelScope.launch { settings.setCurrency(currency) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settings.setThemeMode(mode) }

    /** Acento y letra: el primero de cada uno es gratis; los demás son de Pro. */
    fun setAccent(index: Int) {
        if (index != 0 && !requirePro(ProFeature.APPEARANCE)) return
        viewModelScope.launch { settings.setAccent(index) }
    }

    fun setFont(index: Int) {
        if (index != 0 && !requirePro(ProFeature.APPEARANCE)) return
        viewModelScope.launch { settings.setFont(index) }
    }

    // ---------- Google Drive ----------

    private var afterConsent: (suspend () -> Unit)? = null

    private suspend fun handleGoogle(result: com.tovel.ahorro.data.backup.GoogleResult, retry: suspend () -> Unit) {
        when (result) {
            com.tovel.ahorro.data.backup.GoogleResult.Done -> {
                work.setGoogleBackup(true)
                _events.send(SettingsEvent.Message(R.string.google_backed_up))
            }
            is com.tovel.ahorro.data.backup.GoogleResult.NeedsConsent -> {
                afterConsent = retry
                _events.send(SettingsEvent.OpenConsent(result.auth.intent))
            }
            com.tovel.ahorro.data.backup.GoogleResult.NothingToRestore -> _events.send(SettingsEvent.Message(R.string.google_nothing))
            com.tovel.ahorro.data.backup.GoogleResult.Failed -> _events.send(SettingsEvent.Message(R.string.google_failed))
        }
    }

    fun connectGoogle() = viewModelScope.launch { handleGoogle(google.connect()) { handleGoogle(google.backupNow()) {} } }

    fun backupGoogle() = viewModelScope.launch { handleGoogle(google.backupNow()) { handleGoogle(google.backupNow()) {} } }

    fun onGoogleConsent(data: android.content.Intent?) = viewModelScope.launch {
        val result = google.onConsent(data)
        if (result is com.tovel.ahorro.data.backup.GoogleResult.Done && afterConsent != null) {
            val next = afterConsent
            afterConsent = null
            work.setGoogleBackup(true)
            next?.invoke()
            if (next == null) _events.send(SettingsEvent.Message(R.string.google_backed_up))
        } else {
            handleGoogle(result) {}
        }
    }

    fun restoreGoogle(): kotlinx.coroutines.Job = viewModelScope.launch {
        val (result, backup) = google.fetchRestore()
        when {
            backup is BackupResult.Valid -> _events.send(SettingsEvent.ConfirmImport(backup.goals.size, backup))
            backup is BackupResult.Invalid -> _events.send(SettingsEvent.Message(R.string.backup_import_invalid))
            else -> handleGoogle(result) { restoreGoogle() }
        }
    }

    fun disconnectGoogle() = viewModelScope.launch {
        google.disconnect()
        work.setGoogleBackup(false)
        _events.send(SettingsEvent.Message(R.string.google_signed_out))
    }

    fun canEnableBiometric(): Boolean = requirePro(ProFeature.BIOMETRIC)

    fun setBiometric(enabled: Boolean) = viewModelScope.launch { settings.setBiometric(enabled) }

    fun setReminders(enabled: Boolean) = viewModelScope.launch {
        settings.setReminders(enabled)
        work.setReminderEnabled(enabled)
    }

    fun setReminderDays(days: Int) = viewModelScope.launch { settings.setReminderDays(days) }

    fun canBackup(): Boolean = requirePro(ProFeature.BACKUP)
    fun canPdf(): Boolean = requirePro(ProFeature.PDF)

    suspend fun goalsForPdf(): List<Goal> = repository.allGoals().filter { !it.archived }

    fun today(): LocalDate = time.today()

    fun backupFileName(): String = "ahorro-respaldo-${time.today()}.json"

    fun export(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                val json = BackupCodec.encode(repository.allGoals(), state.value.settings.currency.code, time.now())
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) } ?: error("sin flujo")
                }
            }.isSuccess
            _events.trySend(SettingsEvent.Message(if (ok) R.string.backup_export_ok else R.string.backup_export_error))
        }
    }

    fun readImport(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readNBytesCompat(MAX_BACKUP_BYTES + 1)
                        if (bytes.size > MAX_BACKUP_BYTES) null else String(bytes, Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            if (text == null) {
                _events.trySend(SettingsEvent.Message(R.string.backup_import_invalid))
                return@launch
            }
            when (val result = withContext(Dispatchers.Default) { BackupCodec.decode(text) }) {
                is BackupResult.Valid -> _events.trySend(SettingsEvent.ConfirmImport(result.goals.size, result))
                is BackupResult.Invalid -> _events.trySend(
                    SettingsEvent.Message(
                        when (result.reason) {
                            BackupResult.Reason.NEWER_VERSION -> R.string.backup_import_newer
                            BackupResult.Reason.WRONG_APP -> R.string.backup_import_wrong_app
                            else -> R.string.backup_import_invalid
                        },
                    ),
                )
            }
        }
    }

    fun confirmImport(payload: BackupResult.Valid) {
        viewModelScope.launch {
            repository.replaceAll(payload.goals)
            settings.setCurrency(AppCurrency.fromCode(payload.currency))
            _events.trySend(SettingsEvent.Message(R.string.backup_import_ok))
        }
    }

    fun restorePurchase() {
        viewModelScope.launch {
            val message = when (billing.restore()) {
                RestoreResult.RESTORED -> R.string.pro_restored
                RestoreResult.NOTHING_TO_RESTORE -> R.string.pro_nothing_to_restore
                RestoreResult.PENDING -> R.string.pro_pending
                RestoreResult.OFFLINE -> R.string.pro_offline
                RestoreResult.ERROR -> R.string.pro_error
            }
            _events.trySend(SettingsEvent.Message(message))
        }
    }

    companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (total < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - total))
        if (read < 0) break
        out.write(buffer, 0, read)
        total += read
    }
    return out.toByteArray()
}
