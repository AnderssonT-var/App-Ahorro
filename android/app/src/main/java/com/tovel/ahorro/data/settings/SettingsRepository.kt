package com.tovel.ahorro.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tovel.ahorro.domain.AppCurrency
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val onboardingDone: Boolean = false,
    val currency: AppCurrency = AppCurrency.DEFAULT,
    val currencyChosen: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val biometricEnabled: Boolean = false,
    val remindersEnabled: Boolean = false,
    val reminderDays: Int = 2,
    val lastReminderDay: LocalDate? = null,
    val proCached: Boolean = false,
    val launchCount: Int = 0,
    /** Nombre con el que esta persona aparece en las metas compartidas. */
    val sharedName: String? = null,
    /** Última vez (epoch ms) que se revisaron aportes ajenos para avisar. */
    val sharedSeenAt: Long = 0L,
    /** Color de acento (0 = Lima, gratis; 1-4 son de Pro). */
    val accent: Int = 0,
    /** Letra (0 = Moderna, gratis; 1-2 son de Pro). */
    val font: Int = 0,
    /** Correo de la cuenta de Google con la que se respalda (null = sin conectar). */
    val googleAccount: String? = null,
    /** La persona ocultó la tarjeta «Guarda tus metas en Google». */
    val googleCardHidden: Boolean = false,
    /** Última copia subida a Google Drive (epoch ms, 0 = nunca). */
    val googleBackupAt: Long = 0L,
)

interface SettingsStore {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings = settings.first()
    suspend fun setOnboardingDone(done: Boolean)
    suspend fun setCurrency(currency: AppCurrency)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setBiometric(enabled: Boolean)
    suspend fun setReminders(enabled: Boolean)
    suspend fun setReminderDays(days: Int)
    suspend fun setLastReminderDay(day: LocalDate)
    suspend fun setProCached(isPro: Boolean)
    suspend fun incrementLaunchCount()
    suspend fun setSharedName(name: String)
    suspend fun setSharedSeenAt(epochMillis: Long)
    suspend fun setAccent(index: Int) {}
    suspend fun setFont(index: Int) {}
    suspend fun setGoogleAccount(email: String?) {}
    suspend fun setGoogleCardHidden(hidden: Boolean) {}
    suspend fun setGoogleBackupAt(epochMillis: Long) {}
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ajustes")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsStore {
    private val store = context.dataStore

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme_mode")
        val biometric = booleanPreferencesKey("biometric")
        val reminders = booleanPreferencesKey("reminders")
        val reminderDays = intPreferencesKey("reminder_days")
        val lastReminder = longPreferencesKey("last_reminder_day")
        val pro = booleanPreferencesKey("pro_cached")
        val launches = intPreferencesKey("launch_count")
        val sharedName = stringPreferencesKey("shared_name")
        val sharedSeen = longPreferencesKey("shared_seen_at")
        val accent = intPreferencesKey("accent")
        val font = intPreferencesKey("font")
        val googleAccount = stringPreferencesKey("google_account")
        val googleHidden = booleanPreferencesKey("google_card_hidden")
        val googleBackupAt = longPreferencesKey("google_backup_at")
    }

    override val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            onboardingDone = p[Keys.onboarding] ?: false,
            currency = p[Keys.currency]?.let { AppCurrency.fromCode(it) } ?: AppCurrency.suggestedFor(Locale.getDefault()),
            currencyChosen = p[Keys.currency] != null,
            // Desde 1.0.1 el diseño es oscuro primero: quien nunca eligió tema empieza en oscuro.
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.LIGHT,
            biometricEnabled = p[Keys.biometric] ?: false,
            remindersEnabled = p[Keys.reminders] ?: false,
            reminderDays = p[Keys.reminderDays] ?: 2,
            lastReminderDay = p[Keys.lastReminder]?.let { LocalDate.ofEpochDay(it) },
            proCached = p[Keys.pro] ?: false,
            launchCount = p[Keys.launches] ?: 0,
            sharedName = p[Keys.sharedName],
            sharedSeenAt = p[Keys.sharedSeen] ?: 0L,
            accent = p[Keys.accent] ?: 0,
            font = p[Keys.font] ?: 0,
            googleAccount = p[Keys.googleAccount],
            googleCardHidden = p[Keys.googleHidden] ?: false,
            googleBackupAt = p[Keys.googleBackupAt] ?: 0L,
        )
    }

    override suspend fun setOnboardingDone(done: Boolean) {
        store.edit { it[Keys.onboarding] = done }
    }
    override suspend fun setCurrency(currency: AppCurrency) {
        store.edit { it[Keys.currency] = currency.code }
    }
    override suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.theme] = mode.name }
    }
    override suspend fun setBiometric(enabled: Boolean) {
        store.edit { it[Keys.biometric] = enabled }
    }
    override suspend fun setReminders(enabled: Boolean) {
        store.edit { it[Keys.reminders] = enabled }
    }
    override suspend fun setReminderDays(days: Int) {
        store.edit { it[Keys.reminderDays] = days }
    }
    override suspend fun setLastReminderDay(day: LocalDate) {
        store.edit { it[Keys.lastReminder] = day.toEpochDay() }
    }
    override suspend fun setProCached(isPro: Boolean) {
        store.edit { it[Keys.pro] = isPro }
    }
    override suspend fun incrementLaunchCount() {
        store.edit { it[Keys.launches] = (it[Keys.launches] ?: 0) + 1 }
    }
    override suspend fun setSharedName(name: String) {
        store.edit { it[Keys.sharedName] = name }
    }
    override suspend fun setSharedSeenAt(epochMillis: Long) {
        store.edit { it[Keys.sharedSeen] = epochMillis }
    }
    override suspend fun setAccent(index: Int) {
        store.edit { it[Keys.accent] = index }
    }
    override suspend fun setFont(index: Int) {
        store.edit { it[Keys.font] = index }
    }
    override suspend fun setGoogleAccount(email: String?) {
        store.edit { if (email == null) it.remove(Keys.googleAccount) else it[Keys.googleAccount] = email }
    }
    override suspend fun setGoogleCardHidden(hidden: Boolean) {
        store.edit { it[Keys.googleHidden] = hidden }
    }
    override suspend fun setGoogleBackupAt(epochMillis: Long) {
        store.edit { it[Keys.googleBackupAt] = epochMillis }
    }
}
