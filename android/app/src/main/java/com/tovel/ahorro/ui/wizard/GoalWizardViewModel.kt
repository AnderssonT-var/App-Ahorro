package com.tovel.ahorro.ui.wizard

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.data.GoalAppearance
import com.tovel.ahorro.data.GoalDraft
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.covers.CoverStore
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.FreeLimits
import com.tovel.ahorro.domain.GoalCategory
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.domain.MoneyParser
import com.tovel.ahorro.domain.ProFeature
import com.tovel.ahorro.domain.TableGenerator
import com.tovel.ahorro.domain.TableStyle
import com.tovel.ahorro.ui.navigation.WizardRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class WizardStep { TEMPLATE, TABLE, DETAILS, APPEARANCE, PREVIEW }

@Serializable
data class WizardForm(
    val editingId: Long = -1L,
    val loaded: Boolean = false,
    val stepIndex: Int = 0,
    val template: GoalTemplate = GoalTemplate.WEEKS_52,
    val name: String = "",
    val amountText: String = "",
    val style: TableStyle = TableStyle.SEQUENTIAL,
    val cellsText: String = "52",
    val autoCells: Boolean = false,
    val deadlineEpochDay: Long? = null,
    val theme: GoalTheme = GoalTheme.SAGE,
    val icon: GoalIcon? = null,
    val coverPath: String? = null,
    val originalCoverPath: String? = null,
    val motivation: String = "",
    val category: GoalCategory = GoalCategory.OTHER,
    /** «¿Ya tienes algo ahorrado?» (opcional). */
    val initialText: String = "",
) {
    val isEdit: Boolean get() = editingId != -1L
    val steps: List<WizardStep> get() = if (isEdit) {
        listOf(WizardStep.DETAILS, WizardStep.APPEARANCE, WizardStep.PREVIEW)
    } else {
        listOf(WizardStep.TEMPLATE, WizardStep.TABLE, WizardStep.APPEARANCE, WizardStep.PREVIEW)
    }
    val step: WizardStep get() = steps[stepIndex.coerceIn(0, steps.lastIndex)]
    val deadline: LocalDate? get() = deadlineEpochDay?.let { LocalDate.ofEpochDay(it) }
    val resolvedIcon: GoalIcon get() = icon ?: theme.defaultIcon
}

enum class FieldError { AMOUNT_INVALID, CELLS_INVALID, CELLS_TOO_MANY, NAME_EMPTY }

data class WizardUi(
    val form: WizardForm,
    val currency: AppCurrency,
    val isPro: Boolean,
    val previewCells: List<Long>,
    val amountError: FieldError?,
    val cellsError: FieldError?,
    val canContinue: Boolean,
    val initialCents: Long = 0,
)

sealed interface WizardEvent {
    data class Saved(val goalId: Long) : WizardEvent
    data class NeedsPro(val feature: ProFeature) : WizardEvent
    data object CoverFailed : WizardEvent
}

@HiltViewModel
class GoalWizardViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: GoalRepository,
    private val settings: SettingsStore,
    private val billing: BillingRepository,
    private val covers: CoverStore,
) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true }
    private val route = savedState.toRoute<WizardRoute>()

    private val _form = MutableStateFlow(
        savedState.get<String>(KEY)?.let { runCatching { json.decodeFromString(WizardForm.serializer(), it) }.getOrNull() }
            ?: WizardForm(editingId = route.goalId),
    )
    val form: StateFlow<WizardForm> = _form.asStateFlow()

    private val _events = Channel<WizardEvent>(Channel.BUFFERED)
    val events: Flow<WizardEvent> = _events.receiveAsFlow()

    private val isPro = combine(billing.isPro, settings.settings.map { it.proCached }) { a, b -> a || b }

    val ui: StateFlow<WizardUi?> = combine(_form, settings.settings, isPro) { form, prefs, pro ->
        buildUi(form, prefs.currency, pro)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val current = _form.value
            if (current.isEdit && !current.loaded) {
                val goal = repository.getGoal(current.editingId) ?: return@launch
                update {
                    it.copy(
                        loaded = true,
                        name = goal.name,
                        theme = goal.theme,
                        icon = goal.icon,
                        coverPath = goal.coverPath,
                        originalCoverPath = goal.coverPath,
                        motivation = goal.motivation.orEmpty(),
                        deadlineEpochDay = goal.deadline?.toEpochDay(),
                        template = goal.template,
                        category = goal.category,
                    )
                }
            } else if (!current.isEdit && !current.loaded) {
                val currency = settings.current().currency
                update { applyTemplate(it.copy(loaded = true), GoalTemplate.WEEKS_52, currency) }
            }
        }
    }

    private fun update(block: (WizardForm) -> WizardForm) {
        _form.update(block)
        savedState[KEY] = json.encodeToString(WizardForm.serializer(), _form.value)
    }

    private fun applyTemplate(form: WizardForm, template: GoalTemplate, currency: AppCurrency) = form.copy(
        template = template,
        amountText = MoneyFormatter.toInput(template.defaultTargetCents(currency), currency),
        style = template.defaultStyle,
        cellsText = template.defaultCells.toString(),
        autoCells = template == GoalTemplate.FREE,
    )

    fun selectTemplate(template: GoalTemplate) {
        viewModelScope.launch {
            val currency = settings.current().currency
            update { applyTemplate(it, template, currency) }
        }
    }

    fun setName(value: String) = update { it.copy(name = value.take(GoalRepository.MAX_NAME)) }
    fun setAmount(value: String) = update { it.copy(amountText = value) }
    fun setStyle(style: TableStyle) = update {
        it.copy(
            style = style,
            autoCells = if (style == TableStyle.PATTERN) {
                false
            } else {
                it.autoCells
            },
        )
    }
    fun setCells(value: String) = update { it.copy(cellsText = value.filter { c -> c.isDigit() }.take(3)) }
    fun setAutoCells(auto: Boolean) = update { it.copy(autoCells = auto) }
    fun setDeadline(day: LocalDate?) = update { it.copy(deadlineEpochDay = day?.toEpochDay()) }
    fun setMotivation(value: String) = update { it.copy(motivation = value.take(GoalRepository.MAX_MOTIVATION)) }
    fun setIcon(icon: GoalIcon) = update { it.copy(icon = icon) }
    fun setCategory(category: GoalCategory) = update { it.copy(category = category) }
    fun setInitial(value: String) = update { it.copy(initialText = value) }

    fun setTheme(theme: GoalTheme) {
        viewModelScope.launch {
            val pro = billing.isPro.value || settings.current().proCached
            if (FreeLimits.canUseTheme(theme, pro)) {
                update {
                    it.copy(theme = theme)
                }
            } else {
                _events.trySend(WizardEvent.NeedsPro(ProFeature.ALL_THEMES))
            }
        }
    }

    fun requestCover(): Boolean {
        // Estado en vivo o en caché: justo al abrir la app la revalidación con Play aún puede estar en curso.
        val pro = billing.isPro.value || ui.value?.isPro == true
        if (!pro) _events.trySend(WizardEvent.NeedsPro(ProFeature.COVER_PHOTO))
        return pro
    }

    fun importCover(uri: Uri) {
        viewModelScope.launch {
            val path = covers.import(uri)
            if (path == null) {
                _events.trySend(WizardEvent.CoverFailed)
                return@launch
            }
            val previous = _form.value.coverPath
            if (previous != null && previous != _form.value.originalCoverPath) covers.delete(previous)
            update { it.copy(coverPath = path) }
        }
    }

    fun removeCover() {
        val current = _form.value
        if (current.coverPath != null && current.coverPath != current.originalCoverPath) covers.delete(current.coverPath)
        update { it.copy(coverPath = null) }
    }

    fun next() = update { it.copy(stepIndex = (it.stepIndex + 1).coerceAtMost(it.steps.lastIndex)) }

    /** Devuelve false si ya estaba en el primer paso (la pantalla debe cerrarse). */
    fun back(): Boolean {
        if (_form.value.stepIndex == 0) return false
        update { it.copy(stepIndex = it.stepIndex - 1) }
        return true
    }

    /** Al cerrar sin guardar se borra la portada nueva que no se usó. */
    fun discard() {
        val current = _form.value
        if (current.coverPath != null && current.coverPath != current.originalCoverPath) covers.delete(current.coverPath)
    }

    fun save(defaultName: String) {
        viewModelScope.launch {
            val form = _form.value
            val prefs = settings.current()
            val pro = billing.isPro.value || prefs.proCached
            val name = form.name.trim().ifEmpty { defaultName }
            if (form.isEdit) {
                repository.updateAppearance(
                    form.editingId,
                    GoalAppearance(name, form.theme, form.resolvedIcon, form.coverPath, form.motivation, form.deadline, form.category),
                )
                if (form.originalCoverPath != null && form.originalCoverPath != form.coverPath) covers.delete(form.originalCoverPath)
                _events.trySend(WizardEvent.Saved(form.editingId))
                return@launch
            }
            if (!FreeLimits.canCreateGoal(repository.countActive(), pro)) {
                _events.trySend(WizardEvent.NeedsPro(ProFeature.UNLIMITED_GOALS))
                return@launch
            }
            val ui = buildUi(form, prefs.currency, pro)
            val target = MoneyParser.parse(form.amountText, prefs.currency)?.let { TableGenerator.roundToUnit(it) } ?: return@launch
            if (ui.previewCells.isEmpty()) return@launch
            val theme = if (FreeLimits.canUseTheme(form.theme, pro)) form.theme else GoalTheme.SAGE
            val id = repository.createGoal(
                GoalDraft(
                    name = name,
                    targetCents = target,
                    style = form.style,
                    template = form.template,
                    cellAmounts = ui.previewCells,
                    theme = theme,
                    icon = form.resolvedIcon,
                    coverPath = if (pro) form.coverPath else null,
                    motivation = form.motivation,
                    deadline = form.deadline,
                    category = form.category,
                    initialCents = ui.initialCents,
                ),
            )
            update { it.copy(originalCoverPath = it.coverPath) }
            _events.trySend(WizardEvent.Saved(id))
        }
    }

    companion object {
        private const val KEY = "wizard_form"

        fun buildUi(form: WizardForm, currency: AppCurrency, pro: Boolean): WizardUi {
            // Las casillas van siempre en números enteros: la meta se redondea a unidades.
            val target = MoneyParser.parse(form.amountText, currency)?.let { TableGenerator.roundToUnit(it) }?.takeIf { it > 0 }
            val amountError = if (!form.isEdit && (target == null || target <= 0)) FieldError.AMOUNT_INVALID else null
            val cells = form.cellsText.toIntOrNull()
            val cellsError = when {
                form.isEdit || form.autoCells -> null
                cells == null || cells < TableGenerator.MIN_CELLS || cells > TableGenerator.MAX_CELLS -> FieldError.CELLS_INVALID
                target != null && target > 0 && cells > target / TableGenerator.stepFor(target, currency) -> FieldError.CELLS_TOO_MANY
                else -> null
            }
            val preview = if (!form.isEdit && amountError == null && cellsError == null && target != null) {
                when {
                    form.template == GoalTemplate.DAYS_365 && cells == TableGenerator.MAX_CELLS -> TableGenerator.daily365(
                        target,
                        form.style,
                        currency,
                    )
                    form.autoCells && form.style != TableStyle.PATTERN -> TableGenerator.sequential(target, currency, form.style)
                    else -> TableGenerator.weighted(target, cells!!, form.style, currency)
                }
            } else {
                emptyList()
            }
            val canContinue = when (form.step) {
                WizardStep.TABLE -> amountError == null && cellsError == null
                WizardStep.PREVIEW -> form.isEdit || preview.isNotEmpty()
                else -> true
            }
            val initial = MoneyParser.parse(form.initialText, currency)?.takeIf { form.initialText.isNotBlank() } ?: 0L
            return WizardUi(form, currency, pro, preview, amountError, cellsError, canContinue, initial)
        }
    }
}
