package com.tovel.ahorro.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.play.core.review.ReviewManagerFactory
import com.tovel.ahorro.BuildConfig
import com.tovel.ahorro.R
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.data.backup.BackupResult
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.ReminderPolicy
import com.tovel.ahorro.domain.SharedRules
import com.tovel.ahorro.pdf.PdfReportGenerator
import com.tovel.ahorro.security.BiometricAuth
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.ConfirmDialog
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.ShareUtils
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.components.currencyNameRes
import com.tovel.ahorro.ui.components.dialogWidth
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.work.Notifications
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AdsEntryPoint {
    fun ads(): AdsController
}

private enum class Picker { NONE, CURRENCY, THEME, LANGUAGE, REMINDER_DAYS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPro: (String) -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = context as? Activity
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var picker by rememberSaveable { mutableStateOf(Picker.NONE) }
    var pendingImport by remember { mutableStateOf<SettingsEvent.ConfirmImport?>(null) }
    var showAutoBackup by rememberSaveable { mutableStateOf(false) }
    var editSharedName by rememberSaveable { mutableStateOf(false) }
    var confirmSharedDelete by rememberSaveable { mutableStateOf(false) }
    val prefs = state.settings

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) viewModel.export(context.contentResolver, uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) viewModel.readImport(context.contentResolver, uri)
    }
    val googleConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onGoogleConsent(result.data)
    }
    var googleMenu by rememberSaveable { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setReminders(granted)
        if (!granted) scope.launch { snackbar.showSnackbar(resources.getString(R.string.reminders_permission_denied)) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is SettingsEvent.Message -> launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(resources.getString(e.message))
                }
                is SettingsEvent.NeedsPro -> onOpenPro(e.feature.name)
                is SettingsEvent.ConfirmImport -> pendingImport = e
                is SettingsEvent.OpenConsent -> googleConsent.launch(
                    androidx.activity.result.IntentSenderRequest.Builder(e.intent.intentSender).build(),
                )
            }
        }
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                        AppIcon(R.drawable.ic_arrow_back, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().contentWidth().testTag("settings_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Group(stringResource(R.string.settings_keep_title)) {
                        SettingRow(
                            R.drawable.ic_account_circle,
                            stringResource(R.string.settings_google),
                            prefs.googleAccount?.let { email ->
                                if (prefs.googleBackupAt > 0) {
                                    stringResource(
                                        R.string.settings_google_last,
                                        email,
                                        android.text.format.DateUtils.getRelativeTimeSpanString(prefs.googleBackupAt).toString(),
                                    )
                                } else {
                                    email
                                }
                            } ?: stringResource(R.string.settings_google_off),
                            "settings_google",
                        ) { if (prefs.googleAccount == null) viewModel.connectGoogle() else googleMenu = true }
                        SettingRow(
                            R.drawable.ic_cloud_done,
                            stringResource(R.string.settings_keep_auto),
                            stringResource(R.string.settings_keep_auto_body),
                            "settings_keep_auto",
                        ) { showAutoBackup = true }
                        SettingRow(
                            R.drawable.ic_upload,
                            stringResource(R.string.settings_export),
                            stringResource(R.string.settings_keep_save_body),
                            "settings_export",
                            pro = !state.isPro,
                        ) {
                            if (viewModel.canBackup()) exportLauncher.launch(viewModel.backupFileName())
                        }
                        SettingRow(
                            R.drawable.ic_download,
                            stringResource(R.string.settings_import),
                            stringResource(R.string.settings_keep_restore_body),
                            "settings_import",
                            pro = !state.isPro,
                        ) {
                            if (viewModel.canBackup()) {
                                importLauncher.launch(
                                    arrayOf("application/json", "text/plain", "application/octet-stream"),
                                )
                            }
                        }
                    }
                }
                if (state.sharedAvailable) {
                    item {
                        Group(stringResource(R.string.settings_shared)) {
                            SettingRow(
                                R.drawable.ic_group,
                                stringResource(R.string.settings_shared_name),
                                prefs.sharedName ?: stringResource(R.string.settings_shared_name_empty),
                                "settings_shared_name",
                            ) { editSharedName = true }
                            if (prefs.sharedName != null) {
                                SettingRow(
                                    R.drawable.ic_delete,
                                    stringResource(R.string.settings_shared_delete),
                                    null,
                                    "settings_shared_delete",
                                ) { confirmSharedDelete = true }
                            }
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.settings_preferences)) {
                        SettingRow(
                            R.drawable.ic_payments,
                            stringResource(R.string.settings_currency),
                            stringResource(currencyNameRes(prefs.currency)),
                            "settings_currency",
                        ) {
                            picker = Picker.CURRENCY
                        }
                        SettingRow(
                            R.drawable.ic_palette,
                            stringResource(R.string.settings_theme),
                            stringResource(themeModeRes(prefs.themeMode)),
                            "settings_theme",
                        ) {
                            picker = Picker.THEME
                        }
                        AppearanceRow(
                            accent = prefs.accent,
                            font = prefs.font,
                            isPro = state.isPro,
                            onAccent = viewModel::setAccent,
                            onFont = viewModel::setFont,
                        )
                        SettingRow(
                            R.drawable.ic_language,
                            stringResource(R.string.settings_language),
                            currentLanguageLabel(),
                            "settings_language",
                        ) {
                            picker = Picker.LANGUAGE
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.settings_security)) {
                        SwitchRow(
                            R.drawable.ic_fingerprint,
                            stringResource(R.string.settings_biometric),
                            stringResource(R.string.settings_biometric_body),
                            checked = prefs.biometricEnabled && state.isPro,
                            pro = !state.isPro,
                            tag = "settings_biometric",
                        ) { enabled ->
                            if (!enabled) {
                                viewModel.setBiometric(false)
                            } else if (viewModel.canEnableBiometric()) {
                                val fragmentActivity = activity as? androidx.fragment.app.FragmentActivity
                                if (fragmentActivity == null || !BiometricAuth.isAvailable(context)) {
                                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.settings_biometric_unavailable)) }
                                } else {
                                    BiometricAuth.authenticate(
                                        fragmentActivity,
                                        resources.getString(R.string.settings_biometric_confirm),
                                        resources.getString(R.string.lock_prompt_subtitle),
                                        onSuccess = { viewModel.setBiometric(true) },
                                        onFailure = {},
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.settings_notifications)) {
                        SwitchRow(
                            R.drawable.ic_notifications,
                            stringResource(R.string.settings_reminders),
                            stringResource(R.string.settings_reminders_body),
                            checked = prefs.remindersEnabled,
                            tag = "settings_reminders",
                        ) { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canPost(context)) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setReminders(enabled)
                            }
                        }
                        if (prefs.remindersEnabled) {
                            SettingRow(
                                R.drawable.ic_schedule,
                                stringResource(R.string.settings_reminder_days),
                                pluralStringResource(R.plurals.settings_reminder_days_value, prefs.reminderDays, prefs.reminderDays),
                                "settings_reminder_days",
                            ) { picker = Picker.REMINDER_DAYS }
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.settings_data)) {
                        SettingRow(
                            R.drawable.ic_picture_as_pdf,
                            stringResource(R.string.settings_pdf_all),
                            null,
                            "settings_pdf",
                            pro = !state.isPro,
                        ) {
                            if (viewModel.canPdf()) {
                                scope.launch {
                                    runCatching {
                                        PdfReportGenerator(context).generate(viewModel.goalsForPdf(), prefs.currency, viewModel.today())
                                    }
                                        .onSuccess { ShareUtils.sharePdf(context, it) }
                                        .onFailure { snackbar.showSnackbar(resources.getString(R.string.pdf_error)) }
                                }
                            }
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.pro_name)) {
                        SettingRow(
                            R.drawable.ic_workspace_premium,
                            stringResource(R.string.pro_name),
                            stringResource(if (state.isPro) R.string.settings_pro_active else R.string.settings_pro_get),
                            "settings_pro",
                        ) { onOpenPro(ProFeature.NO_ADS.name) }
                        SettingRow(R.drawable.ic_restore, stringResource(R.string.pro_restore), null, "settings_restore") {
                            viewModel.restorePurchase()
                        }
                        if (state.privacyOptionsRequired && !state.isPro && activity != null) {
                            SettingRow(
                                R.drawable.ic_privacy_tip,
                                stringResource(R.string.settings_ads_privacy),
                                null,
                                "settings_ads_privacy",
                            ) {
                                EntryPointAccessors.fromApplication(context, AdsEntryPoint::class.java).ads().showPrivacyOptions(activity)
                            }
                        }
                    }
                }
                item {
                    Group(stringResource(R.string.settings_about_section)) {
                        SettingRow(R.drawable.ic_star, stringResource(R.string.settings_rate), null, "settings_rate") {
                            if (activity != null) rateApp(activity)
                        }
                        SettingRow(R.drawable.ic_shield, stringResource(R.string.settings_privacy), null, "settings_privacy") {
                            ShareUtils.openUrl(context, BuildConfig.PRIVACY_URL)
                        }
                        SettingRow(R.drawable.ic_info, stringResource(R.string.about_title), null, "settings_about") { onOpenAbout() }
                    }
                }
            }
        }
    }

    if (editSharedName) {
        var name by rememberSaveable { mutableStateOf(prefs.sharedName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editSharedName = false },
            modifier = Modifier.dialogWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(stringResource(R.string.settings_shared_name)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(SharedRules.MAX_NAME) },
                    label = { Text(stringResource(R.string.shared_your_name)) },
                    supportingText = { Text(stringResource(R.string.shared_your_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_shared_name_field"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editSharedName = false
                        viewModel.setSharedName(name)
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("settings_shared_name_save"),
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { editSharedName = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmSharedDelete) {
        ConfirmDialog(
            title = stringResource(R.string.settings_shared_delete),
            body = stringResource(R.string.settings_shared_delete_body),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                confirmSharedDelete = false
                viewModel.deleteSharedData()
            },
            onDismiss = { confirmSharedDelete = false },
        )
    }
    if (showAutoBackup) {
        AlertDialog(
            onDismissRequest = { showAutoBackup = false },
            icon = { AppIcon(R.drawable.ic_cloud_done, contentDescription = null, tint = colors.accent) },
            title = { Text(stringResource(R.string.settings_keep_auto)) },
            text = { Text(stringResource(R.string.settings_keep_auto_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAutoBackup = false
                        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                    },
                    modifier = Modifier.testTag("settings_keep_open"),
                ) { Text(stringResource(R.string.settings_keep_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = { showAutoBackup = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    when (picker) {
        Picker.CURRENCY -> ChoiceDialog(
            title = stringResource(R.string.settings_currency),
            options = AppCurrency.entries,
            selected = prefs.currency,
            label = { stringResource(currencyNameRes(it)) },
            onSelect = {
                viewModel.setCurrency(it)
                picker = Picker.NONE
            },
            onDismiss = { picker = Picker.NONE },
            footer = stringResource(R.string.settings_currency_note),
        )
        Picker.THEME -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = prefs.themeMode,
            label = { stringResource(themeModeRes(it)) },
            onSelect = {
                viewModel.setThemeMode(it)
                picker = Picker.NONE
            },
            onDismiss = { picker = Picker.NONE },
        )
        Picker.LANGUAGE -> {
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
            ChoiceDialog(
                title = stringResource(R.string.settings_language),
                options = listOf("", "es", "en"),
                selected = current,
                label = {
                    when (it) {
                        "es" -> stringResource(R.string.language_es)
                        "en" -> stringResource(R.string.language_en)
                        else -> stringResource(R.string.language_system)
                    }
                },
                onSelect = {
                    picker = Picker.NONE
                    AppCompatDelegate.setApplicationLocales(
                        if (it.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(it),
                    )
                },
                onDismiss = { picker = Picker.NONE },
            )
        }
        Picker.REMINDER_DAYS -> ChoiceDialog(
            title = stringResource(R.string.settings_reminder_days),
            options = ReminderPolicy.THRESHOLD_OPTIONS,
            selected = prefs.reminderDays,
            label = { pluralStringResource(R.plurals.settings_reminder_days_value, it, it) },
            onSelect = {
                viewModel.setReminderDays(it)
                picker = Picker.NONE
            },
            onDismiss = { picker = Picker.NONE },
        )
        Picker.NONE -> Unit
    }

    pendingImport?.let { confirm ->
        ConfirmDialog(
            title = stringResource(R.string.backup_import_confirm_title),
            body = pluralStringResource(R.plurals.backup_import_confirm_body, confirm.goals, confirm.goals),
            confirmLabel = stringResource(R.string.backup_import_confirm),
            destructive = true,
            onConfirm = {
                viewModel.confirmImport(confirm.payload as BackupResult.Valid)
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
        )
    }
    if (googleMenu) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { googleMenu = false },
            title = { Text(stringResource(R.string.settings_google)) },
            text = {
                Column {
                    Text(prefs.googleAccount.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.settings_google_body), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        googleMenu = false
                        viewModel.backupGoogle()
                    }, modifier = Modifier.testTag("google_backup_now")) { Text(stringResource(R.string.settings_google_backup)) }
                    TextButton(onClick = {
                        googleMenu = false
                        viewModel.restoreGoogle()
                    }, modifier = Modifier.testTag("google_restore")) { Text(stringResource(R.string.settings_google_restore)) }
                    TextButton(onClick = {
                        googleMenu = false
                        viewModel.disconnectGoogle()
                    }, modifier = Modifier.testTag("google_sign_out")) {
                        Text(stringResource(R.string.settings_google_out), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { googleMenu = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

private fun themeModeRes(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_mode_system
    ThemeMode.LIGHT -> R.string.theme_mode_light
    ThemeMode.DARK -> R.string.theme_mode_dark
}

@Composable
private fun currentLanguageLabel(): String = when (AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')) {
    "es" -> stringResource(R.string.language_es)
    "en" -> stringResource(R.string.language_en)
    else -> stringResource(R.string.language_system)
}

private fun rateApp(activity: Activity) {
    val manager = ReviewManagerFactory.create(activity)
    manager.requestReviewFlow().addOnCompleteListener { request ->
        if (request.isSuccessful) {
            manager.launchReviewFlow(activity, request.result)
        } else {
            val market = Intent(Intent.ACTION_VIEW, "market://details?id=${activity.packageName}".toUri())
            runCatching { activity.startActivity(market) }.onFailure {
                ShareUtils.openUrl(activity, "https://play.google.com/store/apps/details?id=${activity.packageName}")
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        SectionLabel(title, Modifier.padding(start = 4.dp, bottom = 8.dp))
        AhorroCard(padding = PaddingValues(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun SettingRow(icon: Int, title: String, value: String?, tag: String, pro: Boolean = false, onClick: () -> Unit) {
    val colors = LocalAhorroColors.current
    Row(
        Modifier.fillMaxWidth().clickable(
            onClick = onClick,
        ).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon, contentDescription = null, tint = colors.accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
            if (value != null) Text(value, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        if (pro) {
            AppIcon(
                R.drawable.ic_workspace_premium,
                contentDescription = stringResource(R.string.a11y_pro_locked),
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        AppIcon(R.drawable.ic_chevron_right, contentDescription = null, tint = colors.muted)
    }
}

@Composable
private fun SwitchRow(
    icon: Int,
    title: String,
    body: String,
    checked: Boolean,
    tag: String,
    pro: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    val colors = LocalAhorroColors.current
    Row(
        Modifier.fillMaxWidth().selectable(selected = checked, onClick = { onChange(!checked) }, role = Role.Switch)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon, contentDescription = null, tint = colors.accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        if (pro) {
            AppIcon(
                R.drawable.ic_workspace_premium,
                contentDescription = stringResource(R.string.a11y_pro_locked),
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    footer: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                options.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected = option == selected, onClick = {
                            onSelect(option)
                        }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label(option))
                    }
                }
                if (footer != null) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(footer, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Colores de acento (círculos) y letras (chips). Los que no son el primero piden Pro. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppearanceRow(accent: Int, font: Int, isPro: Boolean, onAccent: (Int) -> Unit, onFont: (Int) -> Unit) {
    val colors = LocalAhorroColors.current
    val accentNames =
        listOf(
            R.string.theme_classic,
            R.string.theme_sky,
            R.string.theme_blue,
            R.string.theme_lavender,
            R.string.theme_sage,
            R.string.theme_peach,
            R.string.theme_rose,
            R.string.theme_graphite,
        )
    val fontNames = listOf(R.string.font_modern, R.string.font_rounded, R.string.font_editorial)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).testTag("settings_appearance")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.settings_accent),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.text,
                modifier = Modifier.weight(1f),
            )
            if (!isPro) Text("Pro", style = MaterialTheme.typography.labelMedium, color = colors.muted)
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 4,
        ) {
            com.tovel.ahorro.ui.theme.AccentColor.entries.forEachIndexed { i, a ->
                val label = stringResource(accentNames[i])
                ThemeTile(
                    theme = a,
                    label = label,
                    selected = accent == i,
                    locked = i > 0 && !isPro,
                    onClick = { onAccent(i) },
                    modifier = Modifier.testTag("accent_$i"),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.settings_font), style = MaterialTheme.typography.bodyLarge, color = colors.text)
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            com.tovel.ahorro.ui.theme.AppFont.entries.forEachIndexed { i, f ->
                val on = font == i
                Box(
                    Modifier.heightIn(min = 44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                        .then(
                            if (on) {
                                Modifier.background(
                                    colors.lime,
                                )
                            } else {
                                Modifier.border(
                                    1.dp,
                                    colors.muted.copy(alpha = 0.4f),
                                    androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                                )
                            },
                        )
                        .clickable { onFont(i) }.padding(horizontal = 16.dp).testTag("font_$i"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(fontNames[i]) + if (i > 0 && !isPro) " · Pro" else "",
                        fontFamily = f.family,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = f.family),
                        color = if (on) colors.onLime else colors.text,
                    )
                }
            }
        }
    }
}

/** Miniatura de un tema, al estilo del selector de Google Messages: fondo suave y dos burbujas. */
@Composable
private fun ThemeTile(
    theme: com.tovel.ahorro.ui.theme.AccentColor,
    label: String,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAhorroColors.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    Column(modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(width = 64.dp, height = 88.dp).clip(shape).background(theme.background)
                .then(if (selected) Modifier.border(2.5.dp, colors.text, shape) else Modifier)
                .clickable(onClickLabel = label, onClick = onClick)
                .semantics {
                    contentDescription = label
                    this.selected = selected
                },
        ) {
            Box(
                Modifier.padding(start = 8.dp, top = 14.dp).size(width = 34.dp, height = 12.dp)
                    .clip(
                        androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                    ).background(androidx.compose.ui.graphics.Color(theme.surface)),
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 32.dp).size(width = 34.dp, height = 12.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(
                                androidx.compose.ui.graphics.lerp(theme.main, androidx.compose.ui.graphics.Color.White, 0.15f),
                                theme.main,
                            ),
                        ),
                    ),
            )
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(width = 44.dp, height = 10.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(theme.ink),
            )
            if (selected || locked) {
                Box(
                    Modifier.align(Alignment.Center).size(26.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        if (selected) R.drawable.ic_check else R.drawable.ic_lock,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color(0xFF191919),
                        modifier = Modifier.size(if (selected) 16.dp else 13.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
    }
}
