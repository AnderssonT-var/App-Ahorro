package com.tovel.ahorro.domain

import java.time.Instant
import kotlin.random.Random

/**
 * Metas compartidas: una meta con monto objetivo a la que aportan varias personas.
 * Vive en Firebase (no en Room) para que todos los integrantes la vean en su teléfono.
 * El dinero siempre en centavos.
 */
enum class MemberRole { MODERATOR, MEMBER }

data class SharedMember(
    val uid: String,
    val name: String,
    val role: MemberRole,
    val joinedAt: Instant,
)

data class Contribution(
    val id: String,
    val uid: String,
    val name: String,
    val amountCents: Long,
    val note: String?,
    val at: Instant,
)

data class MemberTotal(
    val uid: String,
    val name: String,
    val role: MemberRole?,
    val totalCents: Long,
    val count: Int,
    val contributions: List<Contribution>,
    /** false si la persona ya salió de la meta (sus aportes se conservan). */
    val stillMember: Boolean,
)

data class SharedGoal(
    val id: String,
    val name: String,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val targetCents: Long,
    val currency: AppCurrency,
    val code: String,
    val moderatorUid: String,
    val members: List<SharedMember>,
    /** Más recientes primero. */
    val contributions: List<Contribution>,
    val createdAt: Instant,
) {
    val savedCents: Long get() = contributions.sumOf { it.amountCents }
    val remainingCents: Long get() = (targetCents - savedCents).coerceAtLeast(0)
    val progress: Float get() = if (targetCents <= 0) 0f else (savedCents.toDouble() / targetCents).toFloat().coerceIn(0f, 1f)
    val percent: Int get() = if (targetCents <= 0) 0 else ((savedCents.coerceAtMost(targetCents) * 100) / targetCents).toInt()
    val isCompleted: Boolean get() = targetCents > 0 && savedCents >= targetCents
    val moderator: SharedMember? get() = members.firstOrNull { it.uid == moderatorUid }

    fun isModerator(uid: String?): Boolean = uid != null && uid == moderatorUid

    /**
     * Totales por participante, de mayor a menor aporte. Incluye a quien aportó y ya salió,
     * y a los integrantes que todavía no aportaron (con 0).
     */
    fun totalsByMember(): List<MemberTotal> {
        val byUid = contributions.groupBy { it.uid }
        val memberUids = members.map { it.uid }.toSet()
        val fromMembers = members.map { m ->
            val list = byUid[m.uid].orEmpty()
            MemberTotal(m.uid, m.name, m.role, list.sumOf { it.amountCents }, list.size, list, stillMember = true)
        }
        val former = byUid.filterKeys { it !in memberUids }.map { (uid, list) ->
            MemberTotal(uid, list.first().name, null, list.sumOf { it.amountCents }, list.size, list, stillMember = false)
        }
        return (fromMembers + former).sortedWith(
            compareByDescending<MemberTotal> { it.totalCents }.thenBy { it.role != MemberRole.MODERATOR }.thenBy { it.name.lowercase() },
        )
    }
}

/** Códigos de invitación de 6 caracteres sin letras ni números que se confunden (0/O, 1/I/L). */
object InviteCode {
    const val LENGTH = 6
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"

    fun generate(random: Random = Random.Default): String = buildString {
        repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /** "k7q 29p", "K7Q-29P" → "K7Q29P"; null si no es un código válido. */
    fun normalize(input: String): String? {
        val clean = input.uppercase().filter { it.isLetterOrDigit() }
        return clean.takeIf { it.length == LENGTH && it.all { c -> c in ALPHABET } }
    }

    /** "K7Q29P" → "K7Q-29P" para mostrarlo y dictarlo con facilidad. */
    fun pretty(code: String): String = if (code.length == LENGTH) code.substring(0, 3) + "-" + code.substring(3) else code
}

object SharedRules {
    const val MAX_NAME = 40
    const val MAX_GOAL_NAME = 60
    const val MAX_NOTE = 80
    const val MAX_AMOUNT_CENTS = 10_000_000_000L

    fun cleanName(name: String): String? = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME).takeIf { it.isNotEmpty() }

    fun validAmount(cents: Long): Boolean = cents in 1..MAX_AMOUNT_CENTS

    /** Crear metas compartidas es de Pro; unirse es gratis. */
    fun canCreate(isPro: Boolean): Boolean = isPro
}

/** Decide qué aportes ajenos merecen notificación desde la última vez que se revisó. */
object ContributionAlerts {
    data class Alert(val goalId: String, val goalName: String, val contributions: List<Contribution>)

    fun newFromOthers(goals: List<SharedGoal>, myUid: String?, since: Instant): List<Alert> = goals.mapNotNull { g ->
        val fresh = g.contributions.filter { it.uid != myUid && it.at.isAfter(since) }.sortedBy { it.at }
        if (fresh.isEmpty()) null else Alert(g.id, g.name, fresh)
    }

    fun latest(goals: List<SharedGoal>): Instant? = goals.flatMap { it.contributions }.maxOfOrNull { it.at }
}
