package com.tovel.ahorro.shared

import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.SharedGoal
import kotlinx.coroutines.flow.Flow

/** Resultado de unirse con un código. */
sealed interface JoinResult {
    data class Joined(val goalId: String) : JoinResult
    data class AlreadyMember(val goalId: String) : JoinResult
    data object NotFound : JoinResult
    data object InvalidCode : JoinResult
    data object Offline : JoinResult
}

/** Error al escribir: sin conexión, sin permiso (por ejemplo, ya no eres integrante) u otro. */
enum class SharedError { OFFLINE, DENIED, UNKNOWN }

class SharedException(val error: SharedError, cause: Throwable? = null) : Exception(error.name, cause)

data class NewSharedGoal(
    val name: String,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val targetCents: Long,
    val currency: AppCurrency,
)

/**
 * Metas compartidas entre varias personas. La implementación real usa Firebase;
 * las pruebas usan [FakeSharedGoalsRepository].
 */
interface SharedGoalsRepository {
    /** false si esta compilación no tiene proyecto de Firebase: la función se oculta. */
    val isAvailable: Boolean

    /** Identificador anónimo de este teléfono en Firebase (null hasta la primera conexión). */
    val myUid: String?

    /** Metas compartidas en las que participa este teléfono, en tiempo real. */
    fun goals(): Flow<List<SharedGoal>>

    fun goal(id: String): Flow<SharedGoal?>

    /**
     * Lectura única para el trabajo en segundo plano: las metas con solo los aportes posteriores a
     * [since] (sin integrantes), para gastar las menos lecturas posibles de Firebase.
     */
    suspend fun fetchOnce(since: java.time.Instant): List<SharedGoal>

    /** Crea la meta con un código de invitación nuevo; quien la crea es el moderador. */
    suspend fun create(goal: NewSharedGoal, myName: String): String

    suspend fun join(code: String, myName: String): JoinResult

    /** Devuelve el id del aporte, para poder deshacerlo. */
    suspend fun contribute(goalId: String, amountCents: Long, note: String?, myName: String): String

    suspend fun deleteContribution(goalId: String, contributionId: String)

    /** Solo el moderador. */
    suspend fun update(goalId: String, name: String, targetCents: Long)

    /** Solo el moderador. */
    suspend fun removeMember(goalId: String, uid: String)

    /** Salir de la meta (el moderador no puede salir: la elimina). */
    suspend fun leave(goalId: String)

    /** Solo el moderador: elimina la meta para todos. */
    suspend fun delete(goalId: String)

    /** Cambia el nombre con el que este teléfono aparece en todas sus metas compartidas. */
    suspend fun rename(myName: String)

    /** Sale de todas las metas, elimina las que modera y borra la identidad anónima. */
    suspend fun deleteAllMyData()
}
