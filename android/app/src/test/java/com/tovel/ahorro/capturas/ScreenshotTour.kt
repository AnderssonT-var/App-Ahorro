package com.tovel.ahorro.capturas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.tovel.ahorro.MainActivity
import com.tovel.ahorro.billing.FakeBillingRepository
import com.tovel.ahorro.data.GoalDraft
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.AppSettings
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MemberRole
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedMember
import com.tovel.ahorro.domain.TableGenerator
import com.tovel.ahorro.domain.TableStyle
import com.tovel.ahorro.pdf.PdfReportGenerator
import com.tovel.ahorro.pdf.RecordingReportDocument
import com.tovel.ahorro.shared.FakeSharedGoalsRepository
import com.tovel.ahorro.shared.NewSharedGoal
import com.tovel.ahorro.testing.FakeSettingsStore
import com.tovel.ahorro.testing.FakeTime
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * Recorrido de capturas: dibuja cada pantalla con el renderizado nativo de
 * Robolectric y la guarda en `capturas/`. Solo corre con -Pcapturas:
 * ./gradlew :app:testDebugUnitTest --tests '*ScreenshotTour*' -Pcapturas
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = PHONE_ES)
class ScreenshotTour {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose: ComposeTestRule = createEmptyComposeRule()

    @Inject lateinit var billing: FakeBillingRepository

    @Inject lateinit var settings: FakeSettingsStore

    @Inject lateinit var repository: GoalRepository

    @Inject lateinit var time: FakeTime

    @Inject lateinit var shared: FakeSharedGoalsRepository

    private var scenario: ActivityScenario<MainActivity>? = null
    private val outDir = File(System.getProperty("ahorro.capturas.dir") ?: "capturas")

    @Before
    fun setUp() {
        assumeTrue("Solo con -Pcapturas", System.getProperty("ahorro.capturas") == "true")
        hilt.inject()
        PdfReportGenerator.defaultFactory = { RecordingReportDocument() }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    // ---------- utilidades ----------

    private fun shot(folder: String, name: String) {
        // Las portadas se cargan en segundo plano: se les da un momento.
        Thread.sleep(400)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        val file = File(outDir, "$folder/$name.png").apply { parentFile?.mkdirs() }
        captureScreenRoboImage(file.absolutePath, RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    private fun waitTag(tag: String, timeout: Long = 10_000): SemanticsNodeInteraction {
        compose.waitUntil(timeout) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithTag(tag, useUnmergedTree = true)
    }

    private fun click(tag: String) {
        val node = waitTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    /** Deja el elemento [index] de la lista arriba de la pantalla. */
    private fun topOf(list: String, index: Int) {
        waitTag(list).performScrollToIndex(index)
        compose.waitForIdle()
    }

    private fun scrollList(list: String, tag: String) {
        waitTag(list)
        compose.onNodeWithTag(list).performScrollToNode(hasTestTag(tag))
        compose.waitForIdle()
    }

    private fun waitNoSnackbar(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty() }
    }

    private fun launch(
        pro: Boolean,
        onboardingDone: Boolean = true,
        mode: ThemeMode = ThemeMode.LIGHT,
        currency: AppCurrency = AppCurrency.USD,
        accent: Int = 0,
    ) {
        if (pro) {
            billing.ownedOnServer = true
            billing.purchase()
            billing.clearPurchaseState()
        }
        settings.state.value = AppSettings(
            onboardingDone = onboardingDone,
            currency = currency,
            currencyChosen = true,
            themeMode = mode,
            proCached = pro,
            accent = accent,
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (skipIntro) compose.waitUntil(10_000) { compose.onAllNodesWithTag("intro_animation").fetchSemanticsNodes().isEmpty() }
    }

    private var skipIntro = true

    /** Datos de ejemplo en el idioma de la captura. */
    private val inEnglish get() = ApplicationProvider.getApplicationContext<Context>().resources.configuration.locales[0].language == "en"
    private fun tr(es: String, en: String) = if (inEnglish) en else es
    private val goalTrip get() = tr("Viaje a la playa", "Beach trip")
    private val goalMoto get() = tr("Moto nueva", "New motorbike")
    private val goalCasa get() = tr("Casa nueva", "New house")
    private val goalFamily get() = tr("Viaje en familia", "Family trip")
    private val goalFund get() = tr("Fondo de emergencia", "Emergency fund")
    private val goalPhone get() = tr("Celular", "Phone")

    private fun day(d: LocalDate) = time.setDay(d)

    private val today: LocalDate = LocalDate.of(2026, 12, 4)

    /** Foto de portada de ejemplo dibujada por código (playa al atardecer). */
    private fun beachCover(): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val w = 1600
        val h = 900
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val sky = Paint().apply {
            shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    h * 0.62f,
                    intArrayOf(0xFF2B556C.toInt(), 0xFFE0A486.toInt(), 0xFFF3C98B.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
        }
        c.drawRect(0f, 0f, w.toFloat(), h * 0.62f, sky)
        c.drawCircle(w * 0.68f, h * 0.55f, 120f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE2A8.toInt() })
        val sea = Paint().apply {
            shader =
                LinearGradient(0f, h * 0.6f, 0f, h * 0.82f, 0xFF447085.toInt(), 0xFF2B556C.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, h * 0.6f, w.toFloat(), h * 0.82f, sea)
        val sand = Path().apply {
            moveTo(0f, h * 0.84f)
            quadTo(w * 0.5f, h * 0.74f, w.toFloat(), h * 0.86f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(0f, h.toFloat())
            close()
        }
        c.drawPath(sand, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9D3A8.toInt() })
        val dir = File(context.filesDir, "portadas").apply { mkdirs() }
        val file = File(dir, "playa.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.absolutePath
    }

    /** Metas de ejemplo realistas, con depósitos en distintos días. */
    private fun seed(withCover: Boolean = true, onlyTwo: Boolean = false): Long = runBlocking {
        val usd = AppCurrency.USD
        day(today.minusDays(120))
        val trip = repository.createGoal(
            GoalDraft(
                goalTrip, 137_800, TableStyle.SEQUENTIAL, GoalTemplate.WEEKS_52,
                TableGenerator.weighted(137_800, 52, TableStyle.SEQUENTIAL, usd), GoalTheme.OCEAN, GoalIcon.BEACH,
                if (withCover) beachCover() else null, tr("Galápagos en julio", "Galápagos in July"), LocalDate.of(2027, 7, 15),
            ),
        )
        val tripCells = repository.getGoal(trip)!!.cells
        tripCells.take(30).forEachIndexed { i, cell ->
            day(today.minusDays(((29 - i) * 4L)))
            repository.toggleCell(trip, cell.id)
        }
        // Racha de los últimos días.
        (5 downTo 1).forEach { d ->
            day(today.minusDays(d.toLong()))
            repository.addDeposit(trip, 500, DepositType.QUICK, time.today(), null)
        }
        day(today.minusDays(9))
        repository.addDeposit(trip, 25_000, DepositType.MANUAL, time.today(), tr("Bono de diciembre", "December bonus"))
        day(today)
        repository.toggleCell(trip, tripCells[30].id)
        repository.addSchedule(trip, 2_500, Frequency.WEEKLY, today.plusDays(1), tr("Viernes de ahorro", "Savings Friday"))
        repository.markMilestonesSeen(trip, 7)

        day(today.minusDays(60))
        val moto = repository.createGoal(
            GoalDraft(
                goalMoto, 250_000, TableStyle.PATTERN, GoalTemplate.FREE,
                TableGenerator.weighted(250_000, 30, TableStyle.PATTERN, usd), GoalTheme.SUNRISE, GoalIcon.MOTORCYCLE,
                null, tr("Para ir al trabajo", "For my commute"), null,
            ),
        )
        repository.getGoal(moto)!!.cells.take(11).forEachIndexed { i, cell ->
            day(today.minusDays(55L - i * 5))
            repository.toggleCell(moto, cell.id)
        }
        repository.markMilestonesSeen(moto, 7)
        if (!onlyTwo) {
            day(today.minusDays(200))
            val fund = repository.createGoal(
                GoalDraft(
                    goalFund, 505_000, TableStyle.SEQUENTIAL, GoalTemplate.ENVELOPES_100,
                    TableGenerator.weighted(505_000, 100, TableStyle.SEQUENTIAL, usd), GoalTheme.SAGE, GoalIcon.SAVINGS,
                    null, null, LocalDate.of(2027, 3, 31),
                ),
            )
            repository.getGoal(fund)!!.cells.shuffled(java.util.Random(7)).take(78).forEachIndexed { i, cell ->
                day(today.minusDays(190L - i * 2))
                repository.toggleCell(fund, cell.id)
            }
            repository.markMilestonesSeen(fund, 7)
            day(today.minusDays(300))
            val phone = repository.createGoal(
                GoalDraft(
                    goalPhone, 40_000, TableStyle.SEQUENTIAL, GoalTemplate.FREE, listOf(10_000, 10_000, 20_000),
                    GoalTheme.BERRY, GoalIcon.PHONE, null, null, null,
                ),
            )
            repository.getGoal(phone)!!.cells.forEach { repository.toggleCell(phone, it.id) }
            repository.markMilestonesSeen(phone, 7)
            repository.setArchived(phone, true)
        }
        day(today)
        // La meta del viaje queda como la más reciente.
        repository.addDeposit(trip, 1_000, DepositType.QUICK, today, null)
        trip
    }

    // ---------- recorridos ----------

    @Test
    fun es_bienvenida() {
        launch(pro = false, onboardingDone = false)
        waitTag("onboarding_next")
        shot("es", "01-bienvenida-1")
        click("onboarding_next")
        shot("es", "02-bienvenida-2")
        click("onboarding_next")
        waitTag("currency_USD")
        shot("es", "03-bienvenida-moneda")
    }

    @Test
    fun es_gratis_vacio_limite_y_pro() {
        launch(pro = false)
        waitTag("empty_create")
        shot("es", "04-inicio-vacio")
        seed(withCover = false, onlyTwo = true)
        waitTag("free_limit_hint")
        compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("free_limit_hint"))
        shot("es", "05-inicio-gratis-limite")
        click("fab_new_goal")
        waitTag("pro_buy")
        shot("es", "60-pro")
        click("pro_buy")
        waitTag("pro_active")
        shot("es", "61-pro-activo")
    }

    @Test
    fun es_inicio_y_detalle() {
        launch(pro = true)
        seed()
        waitTag("goal_card_$goalTrip")
        shot("es", "10-inicio")
        compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("toggle_archived"))
        click("toggle_archived")
        compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("goal_card_$goalPhone"))
        shot("es", "11-inicio-archivadas")
        compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("goal_card_$goalTrip"))
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("es", "20-detalle-portada")
        scrollList("detail_list", "cells_section")
        shot("es", "21-detalle-casillas")
        scrollList("detail_list", "calendar_section")
        shot("es", "22-detalle-grafico-calendario")
        scrollList("detail_list", "planning_section")
        waitTag("simulator_input").performTextReplacement("40")
        compose.waitForIdle()
        scrollList("detail_list", "planning_section")
        shot("es", "23-detalle-ritmo-simulador")
        scrollList("detail_list", "deposits_section")
        shot("es", "24-detalle-programados-historial")
        click("detail_menu")
        shot("es", "25-detalle-menu")
        click("menu_recalculate")
        waitTag("recalc_input")
        shot("es", "26-recalcular")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        scrollList("detail_list", "manual_deposit")
        waitTag("manual_deposit").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("deposit_amount").performTextReplacement("15")
        waitTag("deposit_note").performTextReplacement("Venta de ropa")
        shot("es", "27-deposito-manual")
    }

    @Test
    fun es_hito() {
        launch(pro = true)
        val id = runBlocking {
            day(today)
            repository.createGoal(
                GoalDraft(
                    "Bicicleta", 20_000, TableStyle.SEQUENTIAL, GoalTemplate.FREE,
                    listOf(
                        5_000,
                        4_000,
                        6_000,
                        5_000,
                    ),
                    GoalTheme.BERRY, GoalIcon.FAVORITE, null, "Rodar los domingos", null,
                ),
            )
        }
        runBlocking { repository.toggleCell(id, repository.getGoal(id)!!.cells[0].id) }
        click("goal_card_Bicicleta")
        scrollList("detail_list", "cell_2")
        waitTag("cell_2").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("milestone_overlay")
        compose.mainClock.advanceTimeBy(350)
        shot("es", "28-hito-50")
    }

    @Test
    fun es_asistente() {
        launch(pro = true)
        seed()
        click("fab_new_goal")
        waitTag("template_WEEKS_52")
        click("template_FREE")
        shot("es", "40-asistente-plantillas")
        click("wizard_next")
        waitTag("wizard_name").performTextReplacement("Laptop para la U")
        waitTag("wizard_amount").performTextReplacement("900")
        click("style_PATTERN")
        waitTag("wizard_cells").performTextReplacement("24")
        compose.waitForIdle()
        shot("es", "41-asistente-tabla")
        click("wizard_deadline")
        shot("es", "42-asistente-fecha")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        click("wizard_next")
        click("theme_berry")
        click("icon_school")
        waitTag("wizard_motivation").performTextReplacement("Empiezo en marzo")
        shot("es", "43-asistente-apariencia")
        click("wizard_next")
        waitTag("wizard_preview")
        shot("es", "44-asistente-vista-previa")
    }

    @Test
    fun es_ajustes_y_acerca() {
        launch(pro = true)
        seed()
        click("open_settings")
        waitTag("settings_list")
        shot("es", "50-ajustes")
        click("settings_keep_auto")
        waitTag("settings_keep_open")
        shot("es", "54-ajustes-conservar-metas")
        compose.onNodeWithText("Cerrar").performClick()
        compose.waitForIdle()
        scrollList("settings_list", "settings_reminders")
        click("settings_reminders")
        scrollList("settings_list", "settings_about")
        shot("es", "51-ajustes-abajo")
        scrollList("settings_list", "settings_currency")
        click("settings_currency")
        shot("es", "52-ajustes-moneda")
        compose.onNodeWithText("Cerrar").performClick()
        compose.waitForIdle()
        scrollList("settings_list", "settings_about")
        click("settings_about")
        waitTag("about_signature")
        shot("es", "70-acerca-de")
    }

    @Test
    fun es_extras() {
        launch(pro = true)
        val trip = seed()
        click("open_settings")
        click("settings_language")
        shot("es", "53-ajustes-idioma")
        compose.onNodeWithText("Cerrar").performClick()
        click("settings_back")
        // Meta recién creada: estados vacíos del detalle.
        click("fab_new_goal")
        click("template_FREE")
        click("wizard_next")
        waitTag("wizard_name").performTextReplacement("Regalo de mamá")
        waitTag("wizard_amount").performTextReplacement("150")
        compose.waitForIdle()
        click("wizard_next")
        click("theme_amber")
        click("icon_redeem")
        click("wizard_next")
        click("wizard_save")
        waitTag("detail_list")
        shot("es", "29-meta-nueva")
        scrollList("detail_list", "deposits_section")
        shot("es", "30-meta-nueva-vacios")
        click("detail_menu")
        click("menu_edit")
        waitTag("wizard_name")
        shot("es", "45-editar-meta")
        click("wizard_close")
        click("detail_menu")
        click("menu_delete")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("¿Eliminar meta?")).fetchSemanticsNodes().isNotEmpty() }
        shot("es", "31-confirmar-eliminar")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        scrollList("detail_list", "add_schedule")
        waitTag("add_schedule").performSemanticsAction(SemanticsActions.OnClick)
        waitTag("schedule_amount").performTextReplacement("10")
        compose.waitForIdle()
        shot("es", "32-deposito-programado")
        // Reporte PDF: el mismo código de dibujo, sobre imágenes en vez de PdfDocument (Robolectric no lo implementa).
        val pages = mutableListOf<Bitmap>()
        PdfReportGenerator.defaultFactory = {
            object : com.tovel.ahorro.pdf.ReportDocument {
                override fun startPage(width: Int, height: Int, number: Int): Canvas {
                    val bitmap = Bitmap.createBitmap(width * 2, height * 2, Bitmap.Config.ARGB_8888)
                    pages += bitmap
                    return Canvas(bitmap).apply {
                        drawColor(android.graphics.Color.WHITE)
                        scale(2f, 2f)
                    }
                }
                override fun finishPage() = Unit
                override fun writeTo(out: java.io.OutputStream) = Unit
                override fun close() = Unit
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            PdfReportGenerator(context).generate(listOf(repository.getGoal(trip)!!), AppCurrency.USD, today)
        }
        pages.forEachIndexed { i, page ->
            File(outDir, "es/90-reporte-pdf-pagina-${i + 1}.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    @Config(qualifiers = PHONE_ES)
    fun oscuro() {
        launch(pro = true, mode = ThemeMode.LIGHT)
        seed()
        waitTag("goal_card_$goalTrip")
        shot("oscuro", "10-inicio")
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("oscuro", "20-detalle-portada")
        scrollList("detail_list", "cells_section")
        shot("oscuro", "21-detalle-casillas")
        scrollList("detail_list", "calendar_section")
        shot("oscuro", "22-detalle-grafico-calendario")
        click("detail_back")
        click("open_settings")
        waitTag("settings_list")
        shot("oscuro", "50-ajustes")
    }

    @Test
    @Config(qualifiers = PHONE_EN)
    fun ingles() {
        launch(pro = false)
        seed(withCover = true, onlyTwo = true)
        waitTag("goal_card_$goalTrip")
        shot("en", "10-home")
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("en", "20-detail")
        scrollList("detail_list", "cells_section")
        shot("en", "21-detail-boxes")
        scrollList("detail_list", "planning_section")
        shot("en", "23-detail-pace")
        click("detail_back")
        click("fab_new_goal")
        waitTag("pro_buy")
        shot("en", "60-pro")
    }

    @Test
    @Config(qualifiers = TABLET_ES)
    fun tablet() {
        launch(pro = true)
        seed()
        waitTag("goal_card_$goalTrip")
        shot("tablet", "10-inicio")
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("tablet", "20-detalle")
    }

    @Test
    @Config(qualifiers = SMALL_ES_FONT)
    fun letra_grande() {
        // Texto al 200 % en un teléfono pequeño (360 dp).
        org.robolectric.RuntimeEnvironment.setFontScale(2.0f)
        launch(pro = true)
        seed()
        waitTag("goal_card_$goalTrip")
        shot("letra-grande", "10-inicio")
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        scrollList("detail_list", "progress_section")
        shot("letra-grande", "20-detalle-progreso")
        scrollList("detail_list", "cells_section")
        shot("letra-grande", "21-detalle-casillas")
    }

    @Test
    fun es_bloqueo() {
        // La pantalla de bloqueo, dibujada sola (en Robolectric no hay huella que pedir).
        val lock = ActivityScenario.launch(androidx.activity.ComponentActivity::class.java)
        lock.onActivity { activity ->
            activity.setContent {
                com.tovel.ahorro.ui.theme.AhorroTheme(ThemeMode.LIGHT) { com.tovel.ahorro.ui.lock.LockScreen(onUnlocked = {}) }
            }
        }
        waitTag("lock_screen")
        shot("es", "80-bloqueo")
        lock.close()
    }

    /** Dibuja el widget real (RemoteViews de Glance) sobre un fondo de pantalla de inicio. */
    private fun renderWidget(file: File, screenW: Int, screenH: Int, scale: Float) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val remote = runBlocking {
            com.tovel.ahorro.widget.AhorroWidget().compose(context, size = androidx.compose.ui.unit.DpSize(300.dp, 170.dp))
        }
        val view = remote.apply(context, android.widget.FrameLayout(context))
        val w = (300 * density).toInt()
        val h = (170 * density).toInt()
        val exactly = android.view.View.MeasureSpec.EXACTLY
        view.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, exactly), android.view.View.MeasureSpec.makeMeasureSpec(h, exactly))
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(screenW, screenH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawPaint(
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        screenW.toFloat(),
                        screenH.toFloat(),
                        0xFF6E8265.toInt(),
                        0xFF2B556C.toInt(),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        canvas.save()
        canvas.translate((screenW - w * scale) / 2f, screenH * 0.18f)
        canvas.scale(scale, scale)
        // Esquinas redondeadas como en el teléfono (Robolectric no las dibuja en RemoteViews).
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 24 * density, 24 * density, Path.Direction.CW) })
        view.draw(canvas)
        canvas.restore()
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun es_widget() {
        launch(pro = true)
        seed()
        waitTag("goal_card_$goalTrip")
        val metrics = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics
        renderWidget(File(outDir, "es/81-widget.png"), metrics.widthPixels, (metrics.widthPixels * 1.1f).toInt(), 1f)
    }

    /** Las 8 capturas para la ficha de Google Play (proporción 2:1, la máxima que admite Play). */
    /** Metas compartidas de ejemplo: una que modero y otra a la que me uní. */
    private fun seedShared(): Pair<String, String> {
        val now = time.now()
        val hours = { h: Long -> now.minusSeconds(h * 3_600) }
        settings.state.value = settings.state.value.copy(sharedName = "Andersson")
        val casa =
            runBlocking {
                shared.create(NewSharedGoal(goalCasa, GoalTheme.BERRY, GoalIcon.HOME, 1_500_000, AppCurrency.USD), "Andersson")
            }
        shared.simulateJoin(casa, "luis", "Luis")
        shared.simulateJoin(casa, "sofi", "Sofi")
        shared.simulateContribution(casa, "luis", "Luis", 25_000, tr("Quincena", "Payday"), hours(400))
        shared.simulateContribution(casa, shared.myUid, "Andersson", 40_000, tr("Lo del sueldo", "From my salary"), hours(300))
        shared.simulateContribution(casa, "sofi", "Sofi", 12_000, null, hours(200))
        shared.simulateContribution(casa, "luis", "Luis", 30_000, tr("Bono", "Bonus"), hours(50))
        shared.simulateContribution(casa, shared.myUid, "Andersson", 20_000, null, hours(20))
        shared.simulateContribution(casa, "sofi", "Sofi", 8_000, tr("Ventas del fin de semana", "Weekend sales"), hours(3))
        val familia = shared.seedForeignGoal(
            SharedGoal(
                id = "familia", name = goalFamily, theme = GoalTheme.SUNRISE, icon = GoalIcon.BEACH, targetCents = 300_000,
                currency = AppCurrency.USD, code = "K7Q29P", moderatorUid = "ana",
                members = listOf(
                    SharedMember("ana", "Ana", MemberRole.MODERATOR, hours(900)),
                    SharedMember(shared.myUid, "Andersson", MemberRole.MEMBER, hours(800)),
                    SharedMember("pedro", "Pedro", MemberRole.MEMBER, hours(700)),
                ),
                contributions = emptyList(), createdAt = hours(900),
            ),
        )
        shared.simulateContribution("familia", "ana", "Ana", 60_000, null, hours(600))
        shared.simulateContribution("familia", shared.myUid, "Andersson", 35_000, null, hours(100))
        shared.simulateContribution("familia", "pedro", "Pedro", 20_000, tr("Mi parte", "My share"), hours(10))
        check(familia == "K7Q29P")
        return casa to "familia"
    }

    @Test
    fun es_compartidas() {
        launch(pro = true)
        seed()
        val (casa, _) = seedShared()
        scrollList("home_list", "shared_card_$goalFamily")
        compose.waitForIdle()
        scrollList("home_list", "shared_join")
        shot("es", "100-inicio-compartidas")
        click("shared_card_$goalCasa")
        waitTag("shared_detail_list")
        shot("es", "101-compartida-detalle")
        // Índices de la lista: 0 encabezado, 1 aportar, 2 integrantes, 3 historial, 4 invitación.
        topOf("shared_detail_list", 2)
        shot("es", "102-compartida-integrantes")
        topOf("shared_detail_list", 3)
        click("history_Luis")
        topOf("shared_detail_list", 3)
        shot("es", "103-compartida-historial")
        topOf("shared_detail_list", 4)
        shot("es", "104-compartida-invitar")
        topOf("shared_detail_list", 0)
        click("shared_menu")
        shot("es", "105-compartida-menu-moderador")
        compose.onNodeWithText("Editar meta").performClick()
        compose.waitForIdle()
        shot("es", "106-compartida-editar")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        scrollList("shared_detail_list", "shared_contribute_card")
        click("shared_contribute_other")
        waitTag("shared_contribute_amount").performTextReplacement("15")
        waitTag("shared_contribute_note").performTextReplacement("Propina de diciembre")
        shot("es", "107-compartida-aportar")
        click("shared_contribute_save")
        click("shared_back")
        click("shared_card_$goalFamily")
        waitTag("shared_detail_list")
        click("shared_menu")
        shot("es", "108-compartida-menu-integrante")
        compose.onNodeWithText("Salir de la meta").performClick()
        compose.waitForIdle()
        shot("es", "109-compartida-salir")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        click("shared_back")
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        scrollList("home_list", "shared_join")
        // El botón flotante puede tapar el borde inferior: se usa la acción semántica (la de TalkBack).
        waitTag("shared_join").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        waitTag("join_code").performTextReplacement("K7Q-29P")
        shot("es", "110-unirse-codigo")
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        scrollList("home_list", "shared_create")
        waitTag("shared_create").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        waitTag("shared_create_form")
        waitTag("shared_name").performTextReplacement("Regalo para la abuela")
        waitTag("shared_amount").performTextReplacement("300")
        click("shared_icon_redeem")
        shot("es", "111-crear-compartida")
        check(casa.isNotEmpty())
    }

    @Test
    fun es_compartidas_gratis() {
        launch(pro = false)
        seed()
        scrollList("home_list", "shared_join")
        shot("es", "112-inicio-compartidas-gratis")
        click("shared_create")
        waitTag("pro_screen")
        shot("es", "113-pro-compartidas")
    }

    /** Capturas de la ficha de Google Play con el diseño 1.0.1 (oscuro + lima). */
    private fun storeTour(folder: String, homeTag: String) {
        launch(pro = true, mode = ThemeMode.LIGHT)
        seed()
        seedShared()
        waitTag(homeTag)
        compose.mainClock.advanceTimeBy(2_000)
        shot(folder, "1-inicio")
        click(homeTag)
        waitTag("detail_list")
        shot(folder, "2-detalle")
        topOf("detail_list", 1)
        shot(folder, "3-casillas")
        click("tab_index_1")
        compose.waitForIdle()
        shot(folder, "4-avance")
        click("tab_index_2")
        compose.waitForIdle()
        topOf("detail_list", 0)
        shot(folder, "5-plan")
        click("detail_back")
        scrollList("home_list", "shared_card_$goalCasa")
        click("shared_card_$goalCasa")
        waitTag("shared_detail_list")
        compose.mainClock.advanceTimeBy(2_000)
        shot(folder, "6-compartida")
        click("shared_back")
        compose.onNodeWithTag("home_list").performScrollToIndex(0)
        click("tab_badges")
        waitTag("badges_list")
        shot(folder, "7-logros")
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        // La pantalla de compra se muestra como la ve un usuario gratis.
        billing.ownedOnServer = false
        runBlocking { billing.refresh() }
        settings.state.value = settings.state.value.copy(proCached = false)
        compose.onAllNodes(hasTestTag("tab_pro")).onFirst().performClick()
        waitTag("pro_buy")
        shot(folder, "8-pro")
    }

    @Test
    @Config(qualifiers = STORE_ES)
    fun tienda_es() = storeTour("play-v2-es", "goal_card_$goalTrip")

    @Test
    @Config(qualifiers = STORE_EN)
    fun tienda_en() = storeTour("play-v2-en", "goal_card_$goalTrip")

    /** Rediseño 1.0.1: recorrido en oscuro (y claro) para revisar el diseño nuevo. */
    @Test
    fun v2_rediseno() {
        // Animación de entrada a mitad de camino.
        skipIntro = false
        compose.mainClock.autoAdvance = false
        launch(pro = false, mode = ThemeMode.LIGHT)
        compose.mainClock.advanceTimeBy(1_300)
        val file = File(outDir, "v2/00-animacion-inicio.png").apply { parentFile?.mkdirs() }
        captureScreenRoboImage(file.absolutePath, RoborazziOptions(taskType = RoborazziTaskType.Record))
        compose.mainClock.autoAdvance = true
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("intro_animation").fetchSemanticsNodes().isEmpty() }
        skipIntro = true
        shot("v2", "01-inicio-vacio")
        seed()
        waitTag("goal_card_$goalTrip")
        compose.mainClock.advanceTimeBy(2_000)
        shot("v2", "02-inicio")
        scrollList("home_list", "goal_card_$goalMoto")
        shot("v2", "03-inicio-metas")
        compose.onNodeWithTag("home_list").performScrollToIndex(0)
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("v2", "10-detalle")
        topOf("detail_list", 1)
        shot("v2", "11-detalle-casillas")
        compose.onAllNodes(hasText("Avance")).onFirst().performClick()
        compose.waitForIdle()
        shot("v2", "12-detalle-avance")
        compose.onAllNodes(hasText("Plan")).onFirst().performClick()
        compose.waitForIdle()
        shot("v2", "13-detalle-plan")
        compose.onAllNodes(hasText("Historial")).onFirst().performClick()
        compose.waitForIdle()
        shot("v2", "14-detalle-historial")
        click("detail_back")
        click("tab_badges")
        waitTag("badges_list")
        shot("v2", "20-logros")
    }

    @Test
    fun v2_compartida_y_ajustes() {
        launch(pro = true, mode = ThemeMode.LIGHT)
        seed()
        seedShared()
        scrollList("home_list", "shared_card_$goalFamily")
        click("shared_card_$goalCasa")
        waitTag("shared_detail_list")
        compose.mainClock.advanceTimeBy(2_000)
        shot("v2", "30-compartida")
        compose.onNodeWithTag("shared_detail_list").performScrollToIndex(3)
        shot("v2", "31-compartida-abajo")
        click("shared_back")
        click("tab_settings")
        waitTag("settings_list")
        shot("v2", "40-ajustes")
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_appearance"))
        shot("v2", "41-ajustes-apariencia")
    }

    @Test
    fun v2_claro_y_acento() {
        launch(pro = true, mode = ThemeMode.LIGHT, accent = 1)
        seed()
        waitTag("goal_card_$goalTrip")
        compose.mainClock.advanceTimeBy(2_000)
        shot("v2", "50-inicio-claro-cielo")
        click("goal_card_$goalTrip")
        waitTag("detail_list")
        shot("v2", "51-detalle-claro-cielo")
    }
}

const val PHONE_ES = "es-rEC-w411dp-h891dp-xxhdpi"
const val PHONE_EN = "en-rUS-w411dp-h891dp-xxhdpi"
const val TABLET_ES = "es-rEC-w1280dp-h800dp-xhdpi"
const val STORE_ES = "es-rEC-w411dp-h822dp-xxhdpi"
const val STORE_EN = "en-rUS-w411dp-h822dp-xxhdpi"
const val SMALL_ES_FONT = "es-rEC-w360dp-h740dp-xxhdpi"
