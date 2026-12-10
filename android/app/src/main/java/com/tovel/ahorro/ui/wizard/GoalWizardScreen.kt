package com.tovel.ahorro.ui.wizard

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.GoalCategory
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.TableStyle
import com.tovel.ahorro.ui.components.AhorroCard
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.components.DateField
import com.tovel.ahorro.ui.components.GoalBadge
import com.tovel.ahorro.ui.components.GoalProgressBar
import com.tovel.ahorro.ui.components.MoneyField
import com.tovel.ahorro.ui.components.SectionLabel
import com.tovel.ahorro.ui.components.contentWidth
import com.tovel.ahorro.ui.components.iconRes
import com.tovel.ahorro.ui.components.rememberCoverBitmap
import com.tovel.ahorro.ui.components.themeNameRes
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion
import kotlinx.coroutines.launch

fun templateNameRes(t: GoalTemplate) = when (t) {
    GoalTemplate.WEEKS_52 -> R.string.template_52_weeks
    GoalTemplate.ENVELOPES_100 -> R.string.template_100_envelopes
    GoalTemplate.DAYS_365 -> R.string.template_365_days
    GoalTemplate.FREE -> R.string.template_free
}

private fun templateBodyRes(t: GoalTemplate) = when (t) {
    GoalTemplate.WEEKS_52 -> R.string.template_52_weeks_body
    GoalTemplate.ENVELOPES_100 -> R.string.template_100_envelopes_body
    GoalTemplate.DAYS_365 -> R.string.template_365_days_body
    GoalTemplate.FREE -> R.string.template_free_body
}

private fun templateIcon(t: GoalTemplate) = when (t) {
    GoalTemplate.WEEKS_52 -> R.drawable.ic_calendar_month
    GoalTemplate.ENVELOPES_100 -> R.drawable.ic_grid_view
    GoalTemplate.DAYS_365 -> R.drawable.ic_event_repeat
    GoalTemplate.FREE -> R.drawable.ic_flag
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalWizardScreen(
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenPro: (String) -> Unit,
    viewModel: GoalWizardViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalAhorroColors.current
    val snackbar = remember { SnackbarHostState() }
    val coverError = stringResource(R.string.wizard_cover_error)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importCover(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is WizardEvent.Saved -> onSaved(e.goalId)
                is WizardEvent.NeedsPro -> onOpenPro(e.feature.name)
                WizardEvent.CoverFailed -> launch { snackbar.showSnackbar(coverError) }
            }
        }
    }

    val current = ui ?: return
    val form = current.form
    val close = {
        viewModel.discard()
        onClose()
    }
    BackHandler { if (!viewModel.back()) close() }
    val defaultName = stringResource(templateNameRes(form.template))

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (form.isEdit) R.string.wizard_edit_title else R.string.wizard_new_title)) },
                navigationIcon = {
                    IconButton(onClick = close, modifier = Modifier.testTag("wizard_close")) {
                        AppIcon(R.drawable.ic_close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
        bottomBar = {
            Surface(color = colors.bg) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (form.stepIndex > 0) {
                        OutlinedButton(onClick = {
                            viewModel.back()
                        }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("wizard_back")) {
                            Text(stringResource(R.string.action_back))
                        }
                    }
                    val isLast = form.stepIndex == form.steps.lastIndex
                    Button(
                        onClick = { if (isLast) viewModel.save(defaultName) else viewModel.next() },
                        enabled = current.canContinue,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag(if (isLast) "wizard_save" else "wizard_next"),
                    ) { Text(stringResource(if (isLast) R.string.wizard_save else R.string.action_next)) }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            val stepLabel = stringResource(R.string.wizard_step_of, form.stepIndex + 1, form.steps.size)
            LinearProgressIndicator(
                progress = { (form.stepIndex + 1f) / form.steps.size },
                modifier = Modifier.fillMaxWidth().contentWidth().padding(horizontal = 16.dp).semantics { contentDescription = stepLabel },
            )
            val reduce = LocalReduceMotion.current
            AnimatedContent(
                targetState = form.step,
                transitionSpec = {
                    fadeIn(tween(if (reduce) 0 else Motion.MEDIUM)) togetherWith
                        fadeOut(tween(if (reduce) 0 else Motion.SHORT))
                },
                label = "wizard_step",
                modifier = Modifier.weight(1f),
            ) { step ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).contentWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (step) {
                        WizardStep.TEMPLATE -> TemplateStep(form.template, viewModel::selectTemplate)
                        WizardStep.TABLE -> TableStep(current, viewModel)
                        WizardStep.DETAILS -> DetailsStep(current, viewModel)
                        WizardStep.APPEARANCE -> AppearanceStep(
                            current,
                            viewModel,
                            onPickCover = {
                                if (viewModel.requestCover()) {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            },
                        )
                        WizardStep.PREVIEW -> PreviewStep(current, defaultName)
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateStep(selected: GoalTemplate, onSelect: (GoalTemplate) -> Unit) {
    val colors = LocalAhorroColors.current
    Text(stringResource(R.string.wizard_template_title), style = MaterialTheme.typography.headlineSmall, color = colors.text)
    GoalTemplate.entries.forEach { template ->
        val isSelected = template == selected
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (isSelected) colors.surface2 else colors.surface,
            border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.accent else colors.border),
            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                .selectable(selected = isSelected, onClick = { onSelect(template) }, role = Role.RadioButton)
                .testTag("template_${template.name}"),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(colors.bg), contentAlignment = Alignment.Center) {
                    AppIcon(templateIcon(template), contentDescription = null, tint = colors.accent)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(templateNameRes(template)), style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text(stringResource(templateBodyRes(template)), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
                if (isSelected) AppIcon(R.drawable.ic_check_circle, contentDescription = null, tint = colors.accent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TableStep(ui: WizardUi, vm: GoalWizardViewModel) {
    val colors = LocalAhorroColors.current
    val form = ui.form
    Text(stringResource(R.string.wizard_table_title), style = MaterialTheme.typography.headlineSmall, color = colors.text)
    OutlinedTextField(
        value = form.name,
        onValueChange = vm::setName,
        label = { Text(stringResource(R.string.wizard_name)) },
        placeholder = { Text(stringResource(templateNameRes(form.template))) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("wizard_name"),
    )
    MoneyField(
        value = form.amountText,
        onValueChange = vm::setAmount,
        currency = ui.currency,
        label = stringResource(R.string.wizard_amount),
        error = if (ui.amountError != null) stringResource(R.string.error_amount) else null,
        imeAction = ImeAction.Next,
        testTag = "wizard_amount",
    )
    SectionLabel(stringResource(R.string.wizard_style))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        TableStyle.entries.forEachIndexed { index, style ->
            SegmentedButton(
                selected = form.style == style,
                onClick = { vm.setStyle(style) },
                shape = SegmentedButtonDefaults.itemShape(index, TableStyle.entries.size),
                modifier = Modifier.testTag("style_${style.name}"),
            ) { Text(stringResource(styleNameRes(style)), maxLines = 1) }
        }
    }
    Text(
        stringResource(
            when (form.style) {
                TableStyle.SEQUENTIAL -> R.string.style_sequential_body
                TableStyle.REVERSE -> R.string.style_reverse_body
                TableStyle.PATTERN -> R.string.style_pattern_body
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
    )
    if (form.style != TableStyle.PATTERN && form.template != GoalTemplate.DAYS_365) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.setAutoCells(!form.autoCells) }.testTag("auto_cells"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.wizard_auto_cells), modifier = Modifier.weight(1f), color = colors.text)
            Switch(checked = form.autoCells, onCheckedChange = null)
        }
    }
    if (!form.autoCells || form.style == TableStyle.PATTERN) {
        OutlinedTextField(
            value = form.cellsText,
            onValueChange = vm::setCells,
            label = { Text(stringResource(R.string.wizard_cells)) },
            singleLine = true,
            isError = ui.cellsError != null,
            supportingText = {
                Text(
                    when (ui.cellsError) {
                        FieldError.CELLS_INVALID -> stringResource(R.string.error_cells)
                        FieldError.CELLS_TOO_MANY -> stringResource(R.string.error_cells_too_many)
                        else -> stringResource(R.string.wizard_cells_hint)
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("wizard_cells"),
        )
    }
    if (ui.previewCells.isNotEmpty()) {
        Text(
            pluralStringResource(R.plurals.wizard_cells_summary, ui.previewCells.size, ui.previewCells.size),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
        )
    }
    CategoryPicker(form.category, vm::setCategory)
    MoneyField(
        value = form.initialText,
        onValueChange = vm::setInitial,
        currency = ui.currency,
        label = stringResource(R.string.wizard_initial),
        imeAction = ImeAction.Next,
        testTag = "wizard_initial",
    )
    Text(stringResource(R.string.wizard_initial_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    DateField(
        label = stringResource(R.string.wizard_deadline),
        date = form.deadline,
        onDateChange = vm::setDeadline,
        allowClear = true,
        testTag = "wizard_deadline",
    )
}

fun styleNameRes(style: TableStyle) = when (style) {
    TableStyle.SEQUENTIAL -> R.string.style_sequential
    TableStyle.REVERSE -> R.string.style_reverse
    TableStyle.PATTERN -> R.string.style_pattern
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPicker(selected: GoalCategory, onSelect: (GoalCategory) -> Unit) {
    val colors = LocalAhorroColors.current
    SectionLabel(stringResource(R.string.cat_title))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalCategory.entries.forEach { c ->
            val on = c == selected
            Box(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                    .then(
                        if (on) {
                            Modifier.background(
                                colors.lime,
                            )
                        } else {
                            Modifier.border(1.dp, colors.muted.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        },
                    )
                    .clickable { onSelect(c) }.padding(horizontal = 14.dp).testTag("category_${c.key}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(com.tovel.ahorro.ui.home.categoryRes(c)),
                    color = if (on) colors.onLime else colors.text,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun DetailsStep(ui: WizardUi, vm: GoalWizardViewModel) {
    val colors = LocalAhorroColors.current
    val form = ui.form
    Text(stringResource(R.string.wizard_details_title), style = MaterialTheme.typography.headlineSmall, color = colors.text)
    OutlinedTextField(
        value = form.name,
        onValueChange = vm::setName,
        label = { Text(stringResource(R.string.wizard_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag("wizard_name"),
    )
    CategoryPicker(form.category, vm::setCategory)
    DateField(stringResource(R.string.wizard_deadline), form.deadline, vm::setDeadline, allowClear = true, testTag = "wizard_deadline")
    Text(stringResource(R.string.wizard_edit_amount_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceStep(ui: WizardUi, vm: GoalWizardViewModel, onPickCover: () -> Unit) {
    val colors = LocalAhorroColors.current
    val form = ui.form
    Text(stringResource(R.string.wizard_appearance_title), style = MaterialTheme.typography.headlineSmall, color = colors.text)
    SectionLabel(stringResource(R.string.wizard_theme))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GoalTheme.entries.forEach { theme ->
            val locked = !theme.isFree && !ui.isPro
            val selected = form.theme == theme
            val name = stringResource(themeNameRes(theme))
            val state = when {
                selected -> stringResource(R.string.a11y_selected)
                locked -> stringResource(R.string.a11y_pro_locked)
                else -> ""
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(GoalPalette.of(theme).gradient())
                        .border(if (selected) 3.dp else 0.dp, if (selected) colors.text else Color.Transparent, CircleShape)
                        .selectable(selected = selected, onClick = { vm.setTheme(theme) }, role = Role.RadioButton)
                        .semantics {
                            contentDescription = name
                            stateDescription = state
                        }
                        .testTag("theme_${theme.key}"),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        locked -> AppIcon(
                            R.drawable.ic_lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        selected -> AppIcon(R.drawable.ic_check, contentDescription = null, tint = Color.White)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(name, style = MaterialTheme.typography.labelMedium, color = colors.muted, textAlign = TextAlign.Center)
            }
        }
    }
    SectionLabel(stringResource(R.string.wizard_icon))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalIcon.pickable.forEach { icon ->
            val selected = form.resolvedIcon == icon
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) GoalPalette.of(form.theme).accent(colors.isDark) else colors.surface2)
                    .selectable(selected = selected, onClick = { vm.setIcon(icon) }, role = Role.RadioButton)
                    .testTag("icon_${icon.key}"),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    iconRes(icon),
                    contentDescription = stringResource(R.string.a11y_icon, icon.key.replace('_', ' ')),
                    tint = if (selected) Color.White else colors.text,
                )
            }
        }
    }
    SectionLabel(stringResource(R.string.wizard_cover))
    val cover = rememberCoverBitmap(form.coverPath)
    if (cover != null) {
        Image(
            cover.asImageBitmap(),
            contentDescription = stringResource(R.string.wizard_cover_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(2.4f).clip(MaterialTheme.shapes.large),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPickCover, modifier = Modifier.heightIn(min = 48.dp).testTag("pick_cover")) {
            AppIcon(R.drawable.ic_add_photo_alternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (form.coverPath == null) R.string.wizard_cover_pick else R.string.wizard_cover_change))
            if (!ui.isPro) {
                Spacer(Modifier.width(6.dp))
                AppIcon(
                    R.drawable.ic_workspace_premium,
                    contentDescription = stringResource(R.string.a11y_pro_locked),
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (form.coverPath != null) {
            OutlinedButton(onClick = vm::removeCover, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_remove))
            }
        }
    }
    OutlinedTextField(
        value = form.motivation,
        onValueChange = vm::setMotivation,
        label = { Text(stringResource(R.string.wizard_motivation)) },
        placeholder = { Text(stringResource(R.string.wizard_motivation_hint)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag("wizard_motivation"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewStep(ui: WizardUi, defaultName: String) {
    val colors = LocalAhorroColors.current
    val form = ui.form
    val palette = GoalPalette.of(form.theme)
    Text(stringResource(R.string.wizard_preview_title), style = MaterialTheme.typography.headlineSmall, color = colors.text)
    AhorroCard(Modifier.testTag("wizard_preview")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalBadge(form.resolvedIcon, form.theme, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(form.name.ifBlank { defaultName }, style = MaterialTheme.typography.titleLarge, color = colors.text)
                if (form.motivation.isNotBlank()) {
                    Text(
                        "“${form.motivation}”",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            }
        }
        if (!form.isEdit) {
            val target = ui.previewCells.sum()
            Spacer(Modifier.height(14.dp))
            Text(MoneyFormatter.format(target, ui.currency), style = MaterialTheme.typography.headlineMedium, color = colors.text)
            Text(
                pluralStringResource(R.plurals.wizard_cells_summary, ui.previewCells.size, ui.previewCells.size) + " · " +
                    stringResource(styleNameRes(form.style)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
            Spacer(Modifier.height(10.dp))
            GoalProgressBar(if (target > 0) ui.initialCents.toFloat() / target else 0f, colors.lime)
        }
        form.deadline?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.wizard_deadline_value, com.tovel.ahorro.ui.components.formatDate(it)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
    }
    if (!form.isEdit && ui.previewCells.isNotEmpty()) {
        SectionLabel(stringResource(R.string.wizard_preview_cells))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ui.previewCells.take(24).forEach { amount ->
                Box(
                    Modifier.heightIn(
                        min = 40.dp,
                    ).clip(RoundedCornerShape(10.dp)).background(colors.surface2).padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(MoneyFormatter.formatShort(amount, ui.currency), style = MaterialTheme.typography.labelLarge, color = colors.text)
                }
            }
            if (ui.previewCells.size > 24) {
                Box(Modifier.heightIn(min = 40.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(
                        pluralStringResource(R.plurals.wizard_more_cells, ui.previewCells.size - 24, ui.previewCells.size - 24),
                        color = colors.muted,
                    )
                }
            }
        }
    }
}
