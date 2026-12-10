package com.tovel.ahorro.ui

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.billing.FakeBillingRepository
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.AppSettings
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.pdf.PdfReportGenerator
import com.tovel.ahorro.pdf.RecordingReportDocument
import com.tovel.ahorro.testing.FakeSettingsStore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/**
 * Flujos completos de la app, en español: bienvenida → crear meta con cada
 * plantilla → casillas → depósito → hito → recalcular → PDF → respaldo →
 * límite gratis → Pro → compra falsa → restaurar.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "es-w411dp-h891dp")
class AppFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose: ComposeTestRule = createEmptyComposeRule()

    @Inject lateinit var billing: FakeBillingRepository

    @Inject lateinit var settings: FakeSettingsStore

    @Inject lateinit var repository: GoalRepository

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        hilt.inject()
        // Robolectric no implementa PdfDocument: se usa el documento que registra páginas.
        PdfReportGenerator.defaultFactory = { RecordingReportDocument() }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(onboardingDone: Boolean) {
        settings.state.value = AppSettings(onboardingDone = onboardingDone, currency = AppCurrency.USD, currencyChosen = true)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // La animación de entrada dura ~2 s; se espera a que termine antes de tocar nada.
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("intro_animation").fetchSemanticsNodes().isEmpty() }
    }

    private fun waitTag(tag: String, timeout: Long = 10_000): SemanticsNodeInteraction {
        compose.waitUntil(timeout) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithTag(tag, useUnmergedTree = true)
    }

    private fun waitText(text: String, timeout: Long = 10_000) {
        compose.waitUntil(timeout) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun click(tag: String) {
        val node = waitTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    /** Desplaza la lista del detalle hasta el elemento y lo toca. */
    private fun clickInDetail(tag: String) {
        // El aviso con "Deshacer" se queda abajo unos segundos: se espera a que se cierre para no tocarlo por error.
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Deshacer")).fetchSemanticsNodes().isEmpty() }
        // Deja terminar la animación de salida del aviso.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        waitTag("detail_list")
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag(tag))
        // Acción de clic semántica (la que usa TalkBack): no depende de que el elemento quede bajo el aviso.
        waitTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun percent(): String {
        compose.onNodeWithTag("detail_list").performScrollToNode(hasTestTag("detail_percent"))
        return compose.onNodeWithTag("detail_percent", useUnmergedTree = true).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }.replace(" ", "")
    }

    private fun waitPercent(expected: String) {
        try {
            compose.waitUntil(10_000) { runCatching { percent() == expected }.getOrDefault(false) }
        } catch (e: Throwable) {
            val goal = runBlocking { repository.allGoals().firstOrNull() }
            throw AssertionError(
                "Se esperaba $expected; en pantalla ${runCatching { percent() }.getOrNull()}; " +
                    "en la base: ${goal?.savedCents}/${goal?.targetCents} casillas=${goal?.cells?.map { it.isChecked }}",
                e,
            )
        }
    }

    private fun dismissMilestone() {
        waitTag("milestone_overlay").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("milestone_overlay").fetchSemanticsNodes().isEmpty() }
    }

    /** Crea una meta desde el asistente (que ya debe estar abierto). */
    private fun createGoalInWizard(template: String, name: String, amount: String? = null) {
        click("template_$template")
        click("wizard_next")
        waitTag("wizard_name").performTextReplacement(name)
        if (amount != null) waitTag("wizard_amount").performTextReplacement(amount)
        compose.waitForIdle()
        click("wizard_next")
        waitTag("theme_sage")
        click("wizard_next")
        waitTag("wizard_preview")
        click("wizard_save")
        waitTag("detail_list")
    }

    @Test
    fun onboarding_create_cells_deposit_milestones_recalculate_pdf() {
        launch(onboardingDone = false)
        // Bienvenida: 3 pantallas.
        click("onboarding_next")
        click("onboarding_next")
        click("currency_USD")
        click("onboarding_create")
        // Meta libre de $20 con casillas automáticas: 1, 2, 3, 4, 5 y 5.
        createGoalInWizard("FREE", "Bici", amount = "20")
        waitPercent("0%")
        val goal = runBlocking { repository.allGoals().single() }
        assertEquals(listOf(100L, 200L, 300L, 400L, 500L, 500L), goal.cells.map { it.amountCents })

        // Marcar y deshacer.
        clickInDetail("cell_0")
        waitPercent("5%")
        waitText("Deshacer")
        compose.onNodeWithText("Deshacer").performClick()
        waitPercent("0%")
        compose.onNodeWithTag("cell_0", useUnmergedTree = true).assertIsOff()

        // Dos casillas de $5 = 50 %: hito con animación la primera vez.
        clickInDetail("cell_4")
        clickInDetail("cell_5")
        waitPercent("50%")
        dismissMilestone()
        compose.onNodeWithTag("cell_5", useUnmergedTree = true).assertIsOn()

        // Depósito rápido +$5 = 75 %: segundo hito.
        clickInDetail("quick_0")
        waitPercent("75%")
        dismissMilestone()

        // Depósito manual de $3.
        clickInDetail("manual_deposit")
        waitTag("deposit_amount").performTextReplacement("3")
        click("deposit_save")
        waitPercent("90%")
        // 18 de 20 = 90 %: no hay hito nuevo (75 % ya se mostró).
        assertTrue(compose.onAllNodesWithTag("milestone_overlay").fetchSemanticsNodes().isEmpty())

        // Recalcular a $40: solo cambian las pendientes y suman lo que falta.
        click("detail_menu")
        click("menu_recalculate")
        waitTag("recalc_input").performTextReplacement("40")
        click("recalc_confirm")
        waitPercent("45%")
        val recalculated = runBlocking { repository.allGoals().single() }
        assertEquals(4_000L, recalculated.targetCents)
        assertEquals(4_000L - recalculated.savedCents, recalculated.cells.filter { !it.isChecked }.sumOf { it.amountCents })
        assertEquals(listOf(500L, 500L), recalculated.cells.filter { it.isChecked }.map { it.amountCents })

        // La meta menor que lo ahorrado se rechaza.
        click("detail_menu")
        click("menu_recalculate")
        waitTag("recalc_input").performTextReplacement("1")
        click("recalc_confirm")
        waitText("no puede ser menor")
        compose.onNodeWithText("Cancelar").performClick()

        // PDF sin Pro abre la pantalla Pro; con Pro se comparte.
        click("detail_menu")
        click("menu_pdf")
        waitTag("pro_screen")
        click("pro_buy")
        waitTag("pro_active")
        click("pro_close")
        click("detail_menu")
        click("menu_pdf")
        var shared: Intent? = null
        compose.waitUntil(15_000) {
            scenario!!.onActivity { shared = shared ?: shadowOf(it).nextStartedActivity }
            shared != null
        }
        assertEquals(Intent.ACTION_CHOOSER, shared!!.action)
        val inner = shared!!.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("application/pdf", inner.type)
    }

    @Test
    fun everyTemplate_freeLimit_pendingPurchase_restore() {
        launch(onboardingDone = true)
        click("empty_create")
        createGoalInWizard("WEEKS_52", "Reto 52")
        assertEquals(52, runBlocking { repository.allGoals().single().cells.size })
        click("detail_back")

        click("fab_new_goal")
        createGoalInWizard("ENVELOPES_100", "Sobres")
        click("detail_back")
        waitTag("home_list").performScrollToNode(hasTestTag("free_limit_hint"))
        waitTag("free_limit_hint")
        waitTag("home_list").performScrollToNode(hasTestTag("fab_new_goal"))

        // Tercera meta en la versión gratis: aparece la pantalla Pro.
        click("fab_new_goal")
        waitTag("pro_screen")
        billing.nextOutcome = FakeBillingRepository.Outcome.PENDING
        click("pro_buy")
        waitTag("pro_status").assertTextContains("pendiente", substring = true)
        assertTrue(!billing.isPro.value)

        // El pago pendiente se confirma y el usuario restaura la compra.
        billing.completePending()
        click("pro_restore")
        waitTag("pro_active")
        click("pro_close")

        click("fab_new_goal")
        createGoalInWizard("DAYS_365", "Diario")
        waitTag("cells_expand")
        click("detail_back")

        click("fab_new_goal")
        createGoalInWizard("FREE", "Libre", amount = "1500")
        click("detail_back")

        waitTag("home_list")
        val goals = runBlocking { repository.allGoals() }
        assertEquals(4, goals.size)
        assertEquals(setOf(52, 100, 365, 55), goals.map { it.cells.size }.toSet())
        assertTrue(goals.all { g -> g.cells.sumOf { it.amountCents } == g.targetCents })
    }

    @Test
    fun keepGoals_explainsAutomaticBackup_andOpensPhoneSettings_withoutPro() {
        launch(onboardingDone = true)
        click("open_settings")
        click("settings_keep_auto")
        click("settings_keep_open")
        var intent: Intent? = null
        compose.waitUntil(5_000) {
            scenario!!.onActivity { intent = intent ?: shadowOf(it).nextStartedActivity }
            intent != null
        }
        assertEquals(android.provider.Settings.ACTION_SETTINGS, intent!!.action)
    }

    @Test
    fun backup_requiresPro_thenOpensSystemFilePicker() {
        launch(onboardingDone = true)
        click("open_settings")
        waitTag("settings_list").performScrollToNode(hasTestTag("settings_export"))
        click("settings_export")
        waitTag("pro_screen")
        click("pro_buy")
        waitTag("pro_active")
        click("pro_close")
        waitTag("settings_list").performScrollToNode(hasTestTag("settings_export"))
        click("settings_export")
        var intent: Intent? = null
        compose.waitUntil(5_000) {
            scenario!!.onActivity { intent = intent ?: shadowOf(it).nextStartedActivityForResult?.intent }
            intent != null
        }
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent!!.action)
        assertTrue(intent!!.getStringExtra(Intent.EXTRA_TITLE)!!.startsWith("ahorro-respaldo-"))
    }

    @Test
    fun wizardState_survivesRotation() {
        launch(onboardingDone = true)
        click("empty_create")
        click("template_FREE")
        click("wizard_next")
        waitTag("wizard_name").performTextReplacement("Viaje a Quito")
        waitTag("wizard_amount").performTextReplacement("250")
        compose.waitForIdle()
        scenario!!.recreate()
        waitTag("wizard_name").assertTextContains("Viaje a Quito")
        waitTag("wizard_amount").assertTextContains("250", substring = true)
    }

    @Test
    fun backButton_closesWizardStepByStep() {
        launch(onboardingDone = true)
        click("empty_create")
        click("template_WEEKS_52")
        click("wizard_next")
        waitTag("wizard_name")
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitTag("template_WEEKS_52").assertIsDisplayed()
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitTag("empty_create")
    }
}
