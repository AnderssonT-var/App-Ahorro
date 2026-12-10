package com.tovel.ahorro.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tovel.ahorro.data.backup.BackupCodec
import com.tovel.ahorro.data.backup.BackupResult
import com.tovel.ahorro.data.covers.CoverStore
import com.tovel.ahorro.data.db.AhorroDatabase
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.Milestone
import com.tovel.ahorro.domain.RecalculationResult
import com.tovel.ahorro.domain.TableGenerator
import com.tovel.ahorro.domain.TableStyle
import com.tovel.ahorro.testing.CountingWidgetUpdater
import com.tovel.ahorro.testing.FakeTime
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RepositoryTest {
    private lateinit var db: AhorroDatabase
    private lateinit var repo: GoalRepository
    private val time = FakeTime()
    private val widget = CountingWidgetUpdater()
    private val usd = AppCurrency.USD

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AhorroDatabase::class.java).allowMainThreadQueries().build()
        repo = GoalRepository(db, time, widget, CoverStore(context))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun create(
        target: Long = 137_800,
        cells: List<Long> = TableGenerator.weighted(137_800, 52, TableStyle.SEQUENTIAL, usd),
        name: String = "Viaje",
    ) = repo.createGoal(
        GoalDraft(name, target, TableStyle.SEQUENTIAL, GoalTemplate.WEEKS_52, cells, GoalTheme.SAGE, GoalIcon.FLIGHT, null, "Playa", null),
    )

    @Test
    fun createGoal_storesCellsAndSummary() = runTest {
        val id = create()
        val goal = repo.getGoal(id)!!
        assertEquals(52, goal.cells.size)
        assertEquals(137_800L, goal.cells.sumOf { it.amountCents })
        val summary = repo.summaries.first().single()
        assertEquals(0L, summary.savedCents)
        assertEquals(100L, summary.nextCellCents)
        assertEquals(52, summary.totalCells)
        assertTrue(widget.updates > 0)
    }

    @Test
    fun toggleCell_checksAndUnchecks_withUndo() = runTest {
        val id = create()
        val cell = repo.getGoal(id)!!.cells[4]
        val checked = repo.toggleCell(id, cell.id) as ToggleResult.Checked
        var goal = repo.getGoal(id)!!
        assertEquals(500L, goal.savedCents)
        assertTrue(goal.cells[4].isChecked)
        val unchecked = repo.toggleCell(id, cell.id) as ToggleResult.Unchecked
        assertEquals(checked.depositId, unchecked.removed.id)
        assertEquals(0L, repo.getGoal(id)!!.savedCents)
        // Deshacer: vuelve con la misma fecha.
        repo.restoreDeposit(unchecked.removed)
        goal = repo.getGoal(id)!!
        assertTrue(goal.cells[4].isChecked)
        assertEquals(unchecked.removed.date, goal.deposits.single().date)
    }

    @Test
    fun cellBelongsToOtherGoal_isIgnored() = runTest {
        val a = create(name = "A")
        val b = create(name = "B")
        val cellOfB = repo.getGoal(b)!!.cells.first()
        assertEquals(ToggleResult.NotFound, repo.toggleCell(a, cellOfB.id))
    }

    @Test
    fun markNextCell_usesFirstPending() = runTest {
        val id = create()
        assertTrue(repo.markNextCell(id))
        assertTrue(repo.markNextCell(id))
        val goal = repo.getGoal(id)!!
        assertEquals(300L, goal.savedCents)
        assertEquals(300L, goal.nextCell!!.amountCents)
    }

    @Test
    fun manualAndQuickDeposits_editAndDelete() = runTest {
        val id = create()
        val manual = repo.addDeposit(id, 2_500, DepositType.MANUAL, LocalDate.of(2026, 12, 1), "  Quincena  ")
        repo.addDeposit(id, 500, DepositType.QUICK, time.today(), null)
        var goal = repo.getGoal(id)!!
        assertEquals(3_000L, goal.savedCents)
        assertEquals("Quincena", goal.deposits.first { it.id == manual }.note)
        repo.updateDeposit(manual, 3_000, LocalDate.of(2026, 12, 2), "")
        goal = repo.getGoal(id)!!
        assertEquals(3_500L, goal.savedCents)
        assertNull(goal.deposits.first { it.id == manual }.note)
        repo.deleteDeposit(manual)
        assertEquals(500L, repo.getGoal(id)!!.savedCents)
    }

    @Test
    fun editingCellDeposit_keepsCellAmount() = runTest {
        val id = create()
        val cell = repo.getGoal(id)!!.cells[9]
        val result = repo.toggleCell(id, cell.id) as ToggleResult.Checked
        repo.updateDeposit(result.depositId, 99_999, LocalDate.of(2026, 11, 30), "nota")
        val deposit = repo.getGoal(id)!!.deposits.single()
        assertEquals(1_000L, deposit.amountCents)
        assertEquals(LocalDate.of(2026, 11, 30), deposit.date)
    }

    @Test
    fun recalculate_appliesOnlyToPending() = runTest {
        val id = create()
        val goal = repo.getGoal(id)!!
        goal.cells.take(10).forEach { repo.toggleCell(id, it.id) }
        repo.addDeposit(id, 1_234, DepositType.MANUAL, time.today(), null)
        val before = repo.getGoal(id)!!
        val result = repo.recalculate(id, 200_000, usd)
        assertTrue(result is RecalculationResult.Ok)
        val after = repo.getGoal(id)!!
        assertEquals(200_000L, after.targetCents)
        assertEquals(before.cells.filter { it.isChecked }, after.cells.filter { it.isChecked })
        assertEquals(before.savedCents, after.savedCents)
        assertEquals(200_000L - after.savedCents, after.cells.filter { !it.isChecked }.sumOf { it.amountCents })
        assertEquals(RecalculationResult.BelowSaved, repo.recalculate(id, 100, usd))
    }

    @Test
    fun archive_duplicate_delete() = runTest {
        val id = create()
        repo.toggleCell(id, repo.getGoal(id)!!.cells.first().id)
        repo.setArchived(id, true)
        assertEquals(0, repo.countActive())
        val copy = repo.duplicate(id, "Viaje (copia)")!!
        val duplicated = repo.getGoal(copy)!!
        assertEquals(52, duplicated.cells.size)
        assertEquals(0L, duplicated.savedCents)
        assertFalse(duplicated.archived)
        repo.delete(id)
        assertNull(repo.getGoal(id))
        assertEquals(1, repo.summaries.first().size)
    }

    @Test
    fun milestones_seenMaskPersists() = runTest {
        val id = create()
        repo.markMilestonesSeen(id, Milestone.HALF.bit)
        repo.markMilestonesSeen(id, Milestone.THREE_QUARTERS.bit)
        assertEquals(3, repo.getGoal(id)!!.milestonesSeen)
    }

    @Test
    fun scheduledDeposits_areIdempotent_andCatchUp() = runTest {
        time.setDay(LocalDate.of(2026, 11, 1))
        val id = create()
        repo.addSchedule(id, 2_000, Frequency.WEEKLY, LocalDate.of(2026, 11, 1), "Viernes")
        assertEquals(1, repo.processSchedules())
        assertEquals(0, repo.processSchedules())
        time.setDay(LocalDate.of(2026, 11, 22))
        assertEquals(3, repo.processSchedules())
        assertEquals(0, repo.processSchedules(LocalDate.of(2026, 11, 22)))
        val goal = repo.getGoal(id)!!
        assertEquals(8_000L, goal.savedCents)
        assertTrue(goal.deposits.all { it.type == DepositType.SCHEDULED && it.note == "Viernes" })
    }

    @Test
    fun schedule_pastStartDate_doesNotChargeBackdated() = runTest {
        time.setDay(LocalDate.of(2026, 12, 4))
        val id = create()
        repo.addSchedule(id, 1_000, Frequency.MONTHLY, LocalDate.of(2026, 6, 4), null)
        assertEquals(1, repo.processSchedules())
        assertEquals(1_000L, repo.getGoal(id)!!.savedCents)
    }

    @Test
    fun pausedSchedule_andArchivedGoal_doNotRun() = runTest {
        time.setDay(LocalDate.of(2026, 11, 1))
        val id = create()
        val schedule = repo.addSchedule(id, 2_000, Frequency.WEEKLY, LocalDate.of(2026, 11, 8), null)
        repo.setScheduleEnabled(schedule, false)
        time.setDay(LocalDate.of(2026, 11, 30))
        assertEquals(0, repo.processSchedules())
        repo.setScheduleEnabled(schedule, true)
        repo.setArchived(id, true)
        assertEquals(0, repo.processSchedules())
    }

    @Test
    fun backup_roundTrip_restoresEverything() = runTest {
        time.setDay(LocalDate.of(2026, 11, 1))
        val id = create()
        val goal = repo.getGoal(id)!!
        repo.toggleCell(id, goal.cells[0].id)
        repo.toggleCell(id, goal.cells[5].id)
        repo.addDeposit(id, 777, DepositType.MANUAL, LocalDate.of(2026, 10, 30), "Extra")
        repo.addSchedule(id, 500, Frequency.BIWEEKLY, LocalDate.of(2026, 11, 1), null)
        repo.processSchedules()
        val second = create(target = 10_000, cells = listOf(4_000, 6_000), name = "Moto")
        repo.setArchived(second, true)
        val original = repo.allGoals()

        val json = BackupCodec.encode(original, "USD", time.now())
        val parsed = BackupCodec.decode(json) as BackupResult.Valid
        repo.replaceAll(parsed.goals)
        val restored = repo.allGoals()

        assertEquals(original.size, restored.size)
        for ((a, b) in original.sortedBy { it.name }.zip(restored.sortedBy { it.name })) {
            assertEquals(a.name, b.name)
            assertEquals(a.targetCents, b.targetCents)
            assertEquals(a.savedCents, b.savedCents)
            assertEquals(a.archived, b.archived)
            assertEquals(a.cells.map { it.amountCents to it.isChecked }, b.cells.map { it.amountCents to it.isChecked })
            assertEquals(a.schedules.map { it.processedCount }, b.schedules.map { it.processedCount })
            assertEquals(
                a.deposits.map {
                    it.date to it.amountCents
                }.sortedBy { it.first },
                b.deposits.map { it.date to it.amountCents }.sortedBy { it.first },
            )
        }
        // Tras importar, programar de nuevo no duplica depósitos.
        assertEquals(0, repo.processSchedules())
    }

    @Test
    fun fiftyGoals_and365Cells_hugeAmounts() = runTest {
        repeat(50) { i -> create(name = "Meta $i") }
        assertEquals(50, repo.countActive())
        val huge = 9_999_999_999_999L
        val cells = TableGenerator.weighted(huge, 365, TableStyle.PATTERN, usd)
        val id = create(target = huge, cells = cells, name = "Enorme")
        val goal = repo.getGoal(id)!!
        assertEquals(365, goal.cells.size)
        goal.cells.forEach { repo.toggleCell(id, it.id) }
        val done = repo.getGoal(id)!!
        assertEquals(huge, done.savedCents)
        assertTrue(done.isCompleted)
        assertEquals(100, done.percent)
        assertNotNull(repo.summaries.first().firstOrNull { it.id == id && it.isCompleted })
    }

    @Test
    fun withdraw_lowersSaved_keepsCells_andCannotGoBelowZero() = kotlinx.coroutines.test.runTest {
        val id = create()
        val goal = repo.getGoal(id)!!
        repo.toggleCell(id, goal.cells[0].id)
        repo.addDeposit(id, 5_000, com.tovel.ahorro.domain.DepositType.MANUAL, time.today(), null)
        val before = repo.getGoal(id)!!.savedCents
        val ok = repo.withdraw(id, 2_000, time.today(), "Pasaje")
        org.junit.Assert.assertTrue(ok is WithdrawResult.Ok)
        val after = repo.getGoal(id)!!
        org.junit.Assert.assertEquals(before - 2_000, after.savedCents)
        org.junit.Assert.assertEquals(1, after.checkedCells)
        val tooMuch = repo.withdraw(id, after.savedCents + 1, time.today(), null)
        org.junit.Assert.assertEquals(WithdrawResult.TooMuch(after.savedCents), tooMuch)
        // Los retiros no cuentan como días de ahorro.
        org.junit.Assert.assertTrue(after.savingDays.size == after.deposits.count { it.amountCents > 0 })
    }

    @Test
    fun initialSavings_andCategory_areSavedOnCreate() = kotlinx.coroutines.test.runTest {
        val id = repo.createGoal(
            GoalDraft(
                "Moto", 100_000, com.tovel.ahorro.domain.TableStyle.REVERSE, com.tovel.ahorro.domain.GoalTemplate.FREE,
                com.tovel.ahorro.domain.TableGenerator.weighted(100_000, 10, com.tovel.ahorro.domain.TableStyle.REVERSE, usd),
                com.tovel.ahorro.domain.GoalTheme.SAGE, com.tovel.ahorro.domain.GoalIcon.MOTORCYCLE, null, null, null,
                category = com.tovel.ahorro.domain.GoalCategory.CAR, initialCents = 15_000,
            ),
        )
        val goal = repo.getGoal(id)!!
        org.junit.Assert.assertEquals(15_000L, goal.savedCents)
        org.junit.Assert.assertEquals(com.tovel.ahorro.domain.GoalCategory.CAR, goal.category)
        org.junit.Assert.assertEquals(com.tovel.ahorro.domain.GoalCategory.CAR, repo.summaries.first().single().category)
        org.junit.Assert.assertEquals(goal.cells.map { it.amountCents }.sortedDescending(), goal.cells.map { it.amountCents })
    }

    @Test
    fun reminders_crud_andOnlyActiveOnes() = kotlinx.coroutines.test.runTest {
        val id = create()
        val r1 = repo.addReminder(id, 0b0010101, 20 * 60)
        repo.addReminder(id, 0b1111111, 7 * 60)
        org.junit.Assert.assertEquals(2, repo.reminderCount(id))
        repo.setReminderEnabled(r1, false)
        org.junit.Assert.assertEquals(1, repo.activeReminders().size)
        repo.deleteReminder(r1)
        org.junit.Assert.assertEquals(1, repo.getGoal(id)!!.reminders.size)
    }
}
