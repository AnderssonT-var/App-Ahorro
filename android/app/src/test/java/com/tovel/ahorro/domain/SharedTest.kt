package com.tovel.ahorro.domain

import com.tovel.ahorro.shared.FakeSharedGoalsRepository
import com.tovel.ahorro.shared.JoinResult
import com.tovel.ahorro.shared.NewSharedGoal
import com.tovel.ahorro.shared.SharedError
import com.tovel.ahorro.shared.SharedException
import java.time.Instant
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SharedTest {
    private val t0 = Instant.parse("2026-12-04T15:00:00Z")

    private fun goal(contributions: List<Contribution>, members: List<SharedMember>) = SharedGoal(
        id = "g", name = "Viaje", theme = GoalTheme.OCEAN, icon = GoalIcon.FLIGHT, targetCents = 100_000, currency = AppCurrency.USD,
        code = "K7Q29P", moderatorUid = "ana", members = members, contributions = contributions, createdAt = t0,
    )

    private val ana = SharedMember("ana", "Ana", MemberRole.MODERATOR, t0)
    private val luis = SharedMember("luis", "Luis", MemberRole.MEMBER, t0)
    private val sofi = SharedMember("sofi", "Sofi", MemberRole.MEMBER, t0)

    private fun c(id: String, uid: String, name: String, cents: Long, minutes: Long) = Contribution(
        id,
        uid,
        name,
        cents,
        null,
        t0.plusSeconds(
            minutes * 60,
        ),
    )

    @Test
    fun inviteCode_generatesReadableCodes_andNormalizesInput() {
        val random = Random(1)
        repeat(200) {
            val code = InviteCode.generate(random)
            assertEquals(6, code.length)
            assertTrue(code.none { it in "01OIL" })
            assertEquals(code, InviteCode.normalize(InviteCode.pretty(code).lowercase()))
        }
        assertEquals("K7Q-29P", InviteCode.pretty("K7Q29P"))
        assertEquals("K7Q29P", InviteCode.normalize(" k7q 29p "))
        assertNull(InviteCode.normalize("K7Q29"))
        assertNull(InviteCode.normalize("K7Q2O0"))
    }

    @Test
    fun totals_areSortedAndKeepFormerMembers() {
        val g = goal(
            contributions = listOf(
                c("1", "luis", "Luis", 2_000, 3),
                c("2", "ana", "Ana", 5_000, 2),
                c("3", "pedro", "Pedro", 1_000, 1),
                c("4", "luis", "Luis", 4_000, 0),
            ),
            members = listOf(ana, luis, sofi),
        )
        assertEquals(12_000, g.savedCents)
        assertEquals(12, g.percent)
        val totals = g.totalsByMember()
        assertEquals(listOf("Luis", "Ana", "Pedro", "Sofi"), totals.map { it.name })
        assertEquals(6_000, totals[0].totalCents)
        assertEquals(2, totals[0].count)
        assertFalse(totals.first { it.name == "Pedro" }.stillMember)
        assertEquals(0, totals.first { it.name == "Sofi" }.count)
        assertTrue(g.isModerator("ana"))
        assertFalse(g.isModerator("luis"))
    }

    @Test
    fun alerts_onlyForOthers_afterLastCheck() {
        val g =
            goal(listOf(c("1", "luis", "Luis", 2_000, 10), c("2", "yo", "Yo", 500, 11), c("3", "ana", "Ana", 1_000, 1)), listOf(ana, luis))
        val alerts = ContributionAlerts.newFromOthers(listOf(g), myUid = "yo", since = t0.plusSeconds(5 * 60))
        assertEquals(1, alerts.size)
        assertEquals(listOf("1"), alerts[0].contributions.map { it.id })
        assertEquals(t0.plusSeconds(11 * 60), ContributionAlerts.latest(listOf(g)))
        assertTrue(ContributionAlerts.newFromOthers(listOf(g), "yo", t0.plusSeconds(20 * 60)).isEmpty())
    }

    @Test
    fun rules_nameAmountAndPro() {
        assertEquals("Ana María", SharedRules.cleanName("  Ana    María "))
        assertNull(SharedRules.cleanName("   "))
        assertFalse(SharedRules.validAmount(0))
        assertTrue(SharedRules.validAmount(1))
        assertFalse(SharedRules.canCreate(isPro = false))
        assertTrue(SharedRules.canCreate(isPro = true))
    }

    @Test
    fun fakeRepository_fullCycle() = runBlocking {
        val repo = FakeSharedGoalsRepository(clock = { t0 })
        val id = repo.create(NewSharedGoal("Viaje", GoalTheme.OCEAN, GoalIcon.FLIGHT, 50_000, AppCurrency.USD), "Yo")
        val created = repo.goal(id).first()!!
        assertTrue(created.isModerator(repo.myUid))
        repo.simulateJoin(id, "luis", "Luis")
        repo.contribute(id, 1_000, "Primer aporte", "Yo")
        repo.simulateContribution(id, "luis", "Luis", 2_500)
        assertEquals(3_500, repo.goal(id).first()!!.savedCents)
        // La revisión en segundo plano solo trae aportes posteriores a la última revisión.
        assertEquals(2, repo.fetchOnce(t0.minusSeconds(1)).single().contributions.size)
        assertTrue(repo.fetchOnce(t0).single().contributions.isEmpty())
        repo.removeMember(id, "luis")
        val after = repo.goal(id).first()!!
        assertEquals(1, after.members.size)
        assertEquals(3_500, after.savedCents)

        // Unirse a la meta de otra persona con su código.
        val foreignCode = repo.seedForeignGoal(after.copy(id = "otra", code = "ABC234", moderatorUid = "ana", members = listOf(ana)))
        assertEquals(JoinResult.InvalidCode, repo.join("ABC", "Yo"))
        assertEquals(JoinResult.NotFound, repo.join("ZZZ999", "Yo"))
        assertEquals(JoinResult.Joined("otra"), repo.join(InviteCode.pretty(foreignCode), "Yo"))
        assertEquals(JoinResult.AlreadyMember("otra"), repo.join(foreignCode, "Yo"))
        try {
            repo.delete("otra")
            fail("Solo el moderador elimina")
        } catch (e: SharedException) {
            assertEquals(SharedError.DENIED, e.error)
        }
        repo.leave("otra")
        assertNull(repo.goal("otra").first())

        repo.offline = true
        try {
            repo.contribute(id, 100, null, "Yo")
            fail("Sin conexión debe fallar")
        } catch (e: SharedException) {
            assertEquals(SharedError.OFFLINE, e.error)
        }
        repo.offline = false
        repo.deleteAllMyData()
        assertTrue(repo.goals().first().isEmpty())
    }
}
