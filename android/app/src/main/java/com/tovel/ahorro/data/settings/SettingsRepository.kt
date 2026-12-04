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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
    }

    override val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            onboardingDone = p[Keys.onboarding] ?: false,
            currency = p[Keys.currency]?.let { AppCurrency.fromCode(it) } ?: AppCurrency.suggestedFor(Locale.getDefault()),
            currencyChosen = p[Keys.currency] != null,
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            biometricEnabled = p[Keys.biometric] ?: false,
            remindersEnabled = p[Keys.reminders] ?: false,
            reminderDays = p[Keys.reminderDays] ?: 2,
            lastReminderDay = p[Keys.lastReminder]?.let { LocalDate.ofEpochDay(it) },
            proCached = p[Keys.pro] ?: false,
            launchCount = p[Keys.launches] ?: 0,
            sharedName = p[Keys.sharedName],
            sharedSeenAt = p[Keys.sharedSeen] ?: 0L,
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
}
