package com.tovel.ahorro.shared

import com.tovel.ahorro.domain.Contribution
import com.tovel.ahorro.domain.InviteCode
import com.tovel.ahorro.domain.MemberRole
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedMember
import java.time.Instant
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Metas compartidas en memoria: para pruebas, capturas y el prototipo. Simula a otras
 * personas con [seedForeignGoal] y [simulateContribution].
 */
class FakeSharedGoalsRepository(
    override val isAvailable: Boolean = true,
    private val clock: () -> Instant = { Instant.now() },
    private val random: Random = Random(7),
) : SharedGoalsRepository {
    override val myUid: String = "yo"

    /** Todas las metas del "servidor", también aquellas de las que no soy integrante. */
    private val server = MutableStateFlow<Map<String, SharedGoal>>(emptyMap())
    private var nextId = 1
    var offline: Boolean = false

    override fun goals(): Flow<List<SharedGoal>> = server.map { all ->
        all.values.filter { g -> g.members.any { it.uid == myUid } }.sortedBy { it.createdAt }
    }

    override fun goal(id: String): Flow<SharedGoal?> = server.map { all -> all[id]?.takeIf { g -> g.members.any { it.uid == myUid } } }

    override suspend fun fetchOnce(since: Instant): List<SharedGoal> = server.value.values.filter { g -> g.members.any { it.uid == myUid } }
        .map { g -> g.copy(members = emptyList(), contributions = g.contributions.filter { it.at.isAfter(since) }) }

    private fun check() {
        if (offline) throw SharedException(SharedError.OFFLINE)
    }

    private fun put(goal: SharedGoal) {
        server.value = server.value + (goal.id to goal)
    }

    private fun get(id: String): SharedGoal = server.value[id] ?: throw SharedException(SharedError.DENIED)

    override suspend fun create(goal: NewSharedGoal, myName: String): String {
        check()
        val id = "m${nextId++}"
        val now = clock()
        put(
            SharedGoal(
                id = id, name = goal.name, theme = goal.theme, icon = goal.icon, targetCents = goal.targetCents,
                currency = goal.currency, code = uniqueCode(), moderatorUid = myUid,
                members = listOf(SharedMember(myUid, myName, MemberRole.MODERATOR, now)), contributions = emptyList(), createdAt = now,
            ),
        )
        return id
    }

    private fun uniqueCode(): String {
        var code: String
        do code = InviteCode.generate(random) while (server.value.values.any { it.code == code })
        return code
    }

    override suspend fun join(code: String, myName: String): JoinResult {
        val clean = InviteCode.normalize(code) ?: return JoinResult.InvalidCode
        if (offline) return JoinResult.Offline
        val goal = server.value.values.firstOrNull { it.code == clean } ?: return JoinResult.NotFound
        if (goal.members.any { it.uid == myUid }) return JoinResult.AlreadyMember(goal.id)
        put(goal.copy(members = goal.members + SharedMember(myUid, myName, MemberRole.MEMBER, clock())))
        return JoinResult.Joined(goal.id)
    }

    override suspend fun contribute(goalId: String, amountCents: Long, note: String?, myName: String): String {
        check()
        val goal = get(goalId)
        if (goal.members.none { it.uid == myUid }) throw SharedException(SharedError.DENIED)
        val c = Contribution("c${nextId++}", myUid, myName, amountCents, note, clock())
        put(goal.copy(contributions = listOf(c) + goal.contributions))
        return c.id
    }

    override suspend fun deleteContribution(goalId: String, contributionId: String) {
        check()
        val goal = get(goalId)
        put(
            goal.copy(
                contributions = goal.contributions.filterNot {
                    it.id == contributionId && (it.uid == myUid || goal.isModerator(myUid))
                },
            ),
        )
    }

    override suspend fun update(goalId: String, name: String, targetCents: Long) {
        check()
        val goal = get(goalId)
        if (!goal.isModerator(myUid)) throw SharedException(SharedError.DENIED)
        put(goal.copy(name = name, targetCents = targetCents))
    }

    override suspend fun removeMember(goalId: String, uid: String) {
        check()
        val goal = get(goalId)
        if (!goal.isModerator(myUid) || uid == myUid) throw SharedException(SharedError.DENIED)
        put(goal.copy(members = goal.members.filterNot { it.uid == uid }))
    }

    override suspend fun leave(goalId: String) {
        check()
        val goal = get(goalId)
        if (goal.isModerator(myUid)) throw SharedException(SharedError.DENIED)
        put(goal.copy(members = goal.members.filterNot { it.uid == myUid }))
    }

    override suspend fun delete(goalId: String) {
        check()
        val goal = get(goalId)
        if (!goal.isModerator(myUid)) throw SharedException(SharedError.DENIED)
        server.value = server.value - goalId
    }

    override suspend fun rename(myName: String) {
        check()
        server.value = server.value.mapValues { (_, g) ->
            g.copy(members = g.members.map { if (it.uid == myUid) it.copy(name = myName) else it })
        }
    }

    override suspend fun deleteAllMyData() {
        check()
        server.value = server.value.filterValues { !it.isModerator(myUid) }.mapValues { (_, g) ->
            g.copy(members = g.members.filterNot { it.uid == myUid }, contributions = g.contributions.filterNot { it.uid == myUid })
        }
    }

    // ---------- Simulación de otras personas ----------

    /** Crea una meta moderada por otra persona; devuelve su código de invitación. */
    fun seedForeignGoal(goal: SharedGoal): String {
        put(goal)
        return goal.code
    }

    fun simulateJoin(goalId: String, uid: String, name: String) {
        val goal = server.value[goalId] ?: return
        put(goal.copy(members = goal.members + SharedMember(uid, name, MemberRole.MEMBER, clock())))
    }

    fun simulateContribution(goalId: String, uid: String, name: String, amountCents: Long, note: String? = null, at: Instant = clock()) {
        val goal = server.value[goalId] ?: return
        val c = Contribution("c${nextId++}", uid, name, amountCents, note, at)
        put(goal.copy(contributions = (listOf(c) + goal.contributions).sortedByDescending { it.at }))
    }

    fun codeOf(goalId: String): String? = server.value[goalId]?.code
}
