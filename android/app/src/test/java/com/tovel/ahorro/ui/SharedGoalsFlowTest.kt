package com.tovel.ahorro.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.billing.FakeBillingRepository
import com.tovel.ahorro.data.settings.AppSettings
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MemberRole
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedMember
import com.tovel.ahorro.shared.FakeSharedGoalsRepository
import com.tovel.ahorro.testing.FakeSettingsStore
import com.tovel.ahorro.testing.FakeTime
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Metas compartidas de punta a punta con el repositorio falso (sin Firebase). */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "es-w411dp-h891dp")
class SharedGoalsFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose: ComposeTestRule = createEmptyComposeRule()

    @Inject lateinit var billing: FakeBillingRepository

    @Inject lateinit var settings: FakeSettingsStore

    @Inject lateinit var shared: FakeSharedGoalsRepository

    @Inject lateinit var time: FakeTime

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        hilt.inject()
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(sharedName: String? = null) {
        settings.state.value =
            AppSettings(onboardingDone = true, currency = AppCurrency.USD, currencyChosen = true, sharedName = sharedName)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("intro_animation").fetchSemanticsNodes().isEmpty() }
    }

    private fun waitTag(tag: String, timeout: Long = 10_000): SemanticsNodeInteraction {
        compose.waitUntil(timeout) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithTag(tag, useUnmergedTree = true)
    }

    private fun waitText(text: String, timeout: Long = 10_000) {
        compose.waitUntil(timeout) {
            compose.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun click(tag: String) {
        val node = waitTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private fun scrollHome(tag: String) {
        waitTag("home_list")
        // La lista se llena cuando terminan de cargar las metas: se reintenta hasta encontrar el elemento.
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag(tag)) }.isSuccess }
    }

    private fun inDetail(tag: String) {
        waitTag("shared_detail_list")
        compose.onNodeWithTag("shared_detail_list").performScrollToNode(hasTestTag(tag))
        waitTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun foreignGoal(): SharedGoal {
        val now = time.now()
        return SharedGoal(
            id = "familia", name = "Viaje en familia", theme = GoalTheme.SUNRISE, icon = GoalIcon.BEACH, targetCents = 200_000,
            currency = AppCurrency.USD, code = "K7Q29P", moderatorUid = "ana",
            members = listOf(SharedMember("ana", "Ana", MemberRole.MODERATOR, now)), contributions = emptyList(), createdAt = now,
        )
    }

    @Test
    fun create_requiresPro_thenModeratorInvitesAndSeesContributions() {
        launch()
        scrollHome("shared_create")
        click("shared_create")
        waitTag("pro_screen")
        click("pro_buy")
        waitTag("pro_active")
        click("pro_close")
        scrollHome("shared_create")
        click("shared_create")
        waitTag("shared_create_form")
        // Validación: sin nombre ni monto.
        click("shared_create_confirm")
        waitText("Escribe un nombre para la meta.")
        waitTag("shared_name").performTextReplacement("Casa nueva")
        waitTag("shared_amount").performTextReplacement("5000")
        waitTag("shared_my_name").performTextReplacement("Andersson")
        click("shared_theme_berry")
        click("shared_create_confirm")

        // Recién creada: el código de invitación se muestra arriba.
        waitTag("shared_code")
        val goal = runBlocking { shared.goals().first().single() }
        assertEquals("Casa nueva", goal.name)
        assertEquals(500_000, goal.targetCents)
        assertEquals(GoalTheme.BERRY, goal.theme)
        assertEquals("Andersson", runBlocking { settings.current().sharedName })
        waitText(goal.code.substring(0, 3))

        // Alguien se une y aporta: aparece en integrantes y en el historial desplegable.
        shared.simulateJoin(goal.id, "luis", "Luis")
        shared.simulateContribution(goal.id, "luis", "Luis", 12_000, note = "Quincena")
        click("shared_contribute_pill")
        waitTag("shared_contribute_amount").performTextReplacement("10")
        click("shared_contribute_save")
        compose.waitUntil(5_000) { runBlocking { shared.goals().first().single().savedCents } == 13_000L }
        waitTag("shared_members")
        compose.onNodeWithTag("shared_detail_list").performScrollToNode(hasTestTag("member_Luis"))
        waitText("en 1 aporte")
        compose.onNodeWithTag("shared_detail_list").performScrollToNode(hasTestTag("history_Luis"))
        waitTag("history_Luis").performSemanticsAction(SemanticsActions.OnClick)
        waitText("Quincena")

        // El moderador quita a Luis: sus aportes se quedan.
        compose.onNodeWithTag("shared_detail_list").performScrollToNode(hasTestTag("remove_Luis"))
        waitTag("remove_Luis").performSemanticsAction(SemanticsActions.OnClick)
        clickText("Quitar a Luis")
        compose.waitUntil(5_000) { runBlocking { shared.goals().first().single().members.size } == 1 }
        assertEquals(13_000, runBlocking { shared.goals().first().single().savedCents })
    }

    private fun clickText(text: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        val nodes = compose.onAllNodes(hasText(text))
        nodes[nodes.fetchSemanticsNodes().size - 1].performClick()
        compose.waitForIdle()
    }

    @Test
    fun join_isFree_contributeWithNote_undo_andLeave() {
        val code = shared.seedForeignGoal(foreignGoal())
        launch()
        scrollHome("shared_join")
        click("shared_join")
        waitTag("join_code").performTextReplacement("ZZZ999")
        waitTag("join_name").performTextReplacement("Sofi")
        click("join_confirm")
        waitTag("join_error")
        waitText("No encontramos una meta")
        waitTag("join_code").performTextReplacement(code.lowercase().chunked(3).joinToString("-"))
        click("join_confirm")

        waitTag("shared_header")
        assertTrue(runBlocking { shared.goals().first().single().members.any { it.name == "Sofi" } })
        // No es moderadora: no puede quitar a nadie.
        assertTrue(compose.onAllNodesWithTag("remove_Ana", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        click("shared_contribute_pill")
        waitTag("shared_contribute_amount").performTextReplacement("35,50")
        waitTag("shared_contribute_note").performTextReplacement("Lo del sueldo")
        click("shared_contribute_save")
        compose.waitUntil(5_000) { runBlocking { shared.goals().first().single().savedCents } == 3_550L }
        val note = runBlocking { shared.goals().first().single().contributions.single().note }
        assertEquals("Lo del sueldo", note)

        // Deshacer el aporte desde el aviso.
        waitText("Deshacer")
        clickText("Deshacer")
        compose.waitUntil(5_000) { runBlocking { shared.goals().first().single().savedCents } == 0L }

        // Salir de la meta.
        click("shared_menu")
        click("shared_menu_leave")
        clickText("Salir de la meta")
        compose.waitUntil(5_000) { runBlocking { shared.goals().first().isEmpty() } }
        waitTag("home_list")
        assertNull(runBlocking { shared.goal("familia").first() })
    }

    @Test
    fun removedMember_seesGoneMessage() {
        val code = shared.seedForeignGoal(foreignGoal())
        launch(sharedName = "Sofi")
        scrollHome("shared_join")
        click("shared_join")
        waitTag("join_code").performTextReplacement(code)
        click("join_confirm")
        waitTag("shared_header")
        // La moderadora la quita desde su teléfono.
        runBlocking {
            val g = shared.goals().first().single()
            shared.seedForeignGoal(g.copy(members = g.members.filterNot { it.uid == shared.myUid }))
        }
        waitTag("shared_gone")
    }
}
