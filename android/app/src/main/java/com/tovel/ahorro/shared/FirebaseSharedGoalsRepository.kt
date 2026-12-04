package com.tovel.ahorro.shared

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.tovel.ahorro.BuildConfig
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Contribution
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.InviteCode
import com.tovel.ahorro.domain.MemberRole
import com.tovel.ahorro.domain.SharedGoal
import com.tovel.ahorro.domain.SharedMember
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Metas compartidas en Cloud Firestore con identidad anónima (Firebase Auth): sin correo ni
 * contraseña. Estructura:
 *  - goals/{id}: nombre, tema, ícono, monto, moneda, código, moderador, memberUids
 *  - goals/{id}/members/{uid}: nombre, rol
 *  - goals/{id}/contributions/{id}: uid, nombre, monto, nota, fecha
 *  - invites/{código}: goalId
 * Las reglas de seguridad están en firebase/firestore.rules.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class FirebaseSharedGoalsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SharedGoalsRepository {
    private val app: FirebaseApp? = runCatching {
        if (BuildConfig.FIREBASE_PROJECT_ID.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank() || BuildConfig.FIREBASE_API_KEY.isBlank()) {
            null
        } else {
            FirebaseApp.getApps(context).firstOrNull { it.name == APP_NAME } ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .build(),
                APP_NAME,
            )
        }
    }.onFailure { Log.w(TAG, "Firebase no se pudo iniciar", it) }.getOrNull()

    private val db: FirebaseFirestore? get() = app?.let { FirebaseFirestore.getInstance(it) }
    private val auth: FirebaseAuth? get() = app?.let { FirebaseAuth.getInstance(it) }

    override val isAvailable: Boolean get() = app != null
    override val myUid: String? get() = auth?.currentUser?.uid

    private suspend fun uid(): String {
        val a = auth ?: throw SharedException(SharedError.UNKNOWN)
        a.currentUser?.let { return it.uid }
        return guard { a.signInAnonymously().await().user?.uid } ?: throw SharedException(SharedError.UNKNOWN)
    }

    private fun goalsRef() = db!!.collection(GOALS)

    // ---------- Lectura ----------

    override fun goals(): Flow<List<SharedGoal>> {
        if (app == null) return flowOf(emptyList())
        return flow { emit(uid()) }
            .flatMapLatest { uid -> goalDocs(uid) }
            .flatMapLatest { docs ->
                if (docs.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(
                        docs.map {
                            full(it)
                        },
                    ) { it.filterNotNull().sortedBy { g -> g.createdAt } }
                }
            }
            .catch { e ->
                Log.w(TAG, "No se pudieron leer las metas compartidas", e)
                emit(emptyList())
            }
    }

    override fun goal(id: String): Flow<SharedGoal?> = goals().map { list -> list.firstOrNull { it.id == id } }

    private fun goalDocs(uid: String): Flow<List<DocumentSnapshot>> = callbackFlow {
        val reg = goalsRef().whereArrayContains(F_MEMBER_UIDS, uid).addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
            } else if (snap != null) {
                trySend(snap.documents)
            }
        }
        awaitClose { reg.remove() }
    }

    private fun full(doc: DocumentSnapshot): Flow<SharedGoal?> {
        val ref = doc.reference
        val members: Flow<List<DocumentSnapshot>> = callbackFlow {
            val reg = ref.collection(MEMBERS).addSnapshotListener { s, e ->
                if (e !=
                    null
                ) {
                    close(e)
                } else if (s != null) {
                    trySend(s.documents)
                }
            }
            awaitClose { reg.remove() }
        }
        val contributions: Flow<List<DocumentSnapshot>> = callbackFlow {
            val reg = ref.collection(CONTRIBUTIONS).orderBy(F_AT, Query.Direction.DESCENDING).limit(MAX_HISTORY)
                .addSnapshotListener { s, e ->
                    if (e != null) {
                        close(e)
                    } else if (s != null) {
                        trySend(s.documents)
                    }
                }
            awaitClose { reg.remove() }
        }
        return combine(members, contributions) { m, c -> toGoal(doc, m, c) }.catch { emit(null) }
    }

    override suspend fun fetchOnce(since: Instant): List<SharedGoal> {
        if (app == null) return emptyList()
        val uid = uid()
        val after = Timestamp(since.epochSecond, since.nano)
        val docs = guard { goalsRef().whereArrayContains(F_MEMBER_UIDS, uid).get(Source.SERVER).await().documents }
        return docs.mapNotNull { doc ->
            val fresh = guard {
                doc.reference.collection(CONTRIBUTIONS).whereGreaterThan(F_AT, after).orderBy(F_AT, Query.Direction.DESCENDING)
                    .limit(ALERT_LIMIT).get(Source.SERVER).await().documents
            }
            toGoal(doc, emptyList(), fresh)
        }
    }

    private fun toGoal(doc: DocumentSnapshot, members: List<DocumentSnapshot>, contributions: List<DocumentSnapshot>): SharedGoal? {
        if (!doc.exists()) return null
        return SharedGoal(
            id = doc.id,
            name = doc.getString(F_NAME).orEmpty(),
            theme = GoalTheme.fromKey(doc.getString(F_THEME)),
            icon = GoalIcon.fromKey(doc.getString(F_ICON)) ?: GoalIcon.SAVINGS,
            targetCents = doc.getLong(F_TARGET) ?: 0L,
            currency = AppCurrency.fromCode(doc.getString(F_CURRENCY)),
            code = doc.getString(F_CODE).orEmpty(),
            moderatorUid = doc.getString(F_MODERATOR).orEmpty(),
            members = members.map { m ->
                SharedMember(
                    uid = m.id,
                    name = m.getString(F_NAME).orEmpty(),
                    role = if (m.getString(F_ROLE) == ROLE_MODERATOR) MemberRole.MODERATOR else MemberRole.MEMBER,
                    joinedAt = instant(m, F_JOINED),
                )
            },
            contributions = contributions.map { c ->
                Contribution(
                    id = c.id,
                    uid = c.getString(F_UID).orEmpty(),
                    name = c.getString(F_NAME).orEmpty(),
                    amountCents = c.getLong(F_AMOUNT) ?: 0L,
                    note = c.getString(F_NOTE),
                    at = instant(c, F_AT),
                )
            },
            createdAt = instant(doc, F_CREATED),
        )
    }

    private fun instant(doc: DocumentSnapshot, field: String): Instant =
        doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toInstant() ?: Instant.now()

    // ---------- Escritura ----------

    override suspend fun create(goal: NewSharedGoal, myName: String): String {
        val uid = uid()
        val db = db!!
        var code = InviteCode.generate()
        for (attempt in 1..5) {
            val taken = guard { db.collection(INVITES).document(code).get(Source.SERVER).await().exists() }
            if (!taken) break
            code = InviteCode.generate()
        }
        val ref = goalsRef().document()
        commit {
            set(
                ref,
                mapOf(
                    F_NAME to goal.name, F_THEME to goal.theme.key, F_ICON to goal.icon.key, F_TARGET to goal.targetCents,
                    F_CURRENCY to goal.currency.code, F_CODE to code, F_MODERATOR to uid, F_MEMBER_UIDS to listOf(uid),
                    F_CREATED to FieldValue.serverTimestamp(),
                ),
            )
            set(
                ref.collection(MEMBERS).document(uid),
                mapOf(
                    F_NAME to myName,
                    F_ROLE to ROLE_MODERATOR,
                    F_JOINED to FieldValue.serverTimestamp(),
                    F_CODE to code,
                ),
            )
            set(db.collection(INVITES).document(code), mapOf(F_GOAL_ID to ref.id))
        }
        return ref.id
    }

    override suspend fun join(code: String, myName: String): JoinResult {
        val clean = InviteCode.normalize(code) ?: return JoinResult.InvalidCode
        return try {
            val uid = uid()
            val invite = guard { db!!.collection(INVITES).document(clean).get(Source.SERVER).await() }
            val goalId = invite.getString(F_GOAL_ID) ?: return JoinResult.NotFound
            val mine = guard { goalsRef().whereArrayContains(F_MEMBER_UIDS, uid).get(Source.SERVER).await().documents.map { it.id } }
            if (goalId in mine) return JoinResult.AlreadyMember(goalId)
            val ref = goalsRef().document(goalId)
            commit {
                set(
                    ref.collection(MEMBERS).document(uid),
                    mapOf(
                        F_NAME to myName,
                        F_ROLE to ROLE_MEMBER,
                        F_JOINED to FieldValue.serverTimestamp(),
                        F_CODE to clean,
                    ),
                )
                update(ref, F_MEMBER_UIDS, FieldValue.arrayUnion(uid))
            }
            JoinResult.Joined(goalId)
        } catch (e: SharedException) {
            when (e.error) {
                SharedError.OFFLINE -> JoinResult.Offline
                else -> JoinResult.NotFound
            }
        }
    }

    override suspend fun contribute(goalId: String, amountCents: Long, note: String?, myName: String): String {
        val uid = uid()
        val ref = goalsRef().document(goalId).collection(CONTRIBUTIONS).document()
        // Sin esperar al servidor: Firestore lo guarda en el teléfono y lo sube al volver la conexión.
        ref.set(
            mapOf(F_UID to uid, F_NAME to myName, F_AMOUNT to amountCents, F_NOTE to note, F_AT to FieldValue.serverTimestamp()),
        ).addOnFailureListener { Log.w(TAG, "Aporte rechazado", it) }
        return ref.id
    }

    override suspend fun deleteContribution(goalId: String, contributionId: String) {
        goalsRef().document(goalId).collection(CONTRIBUTIONS).document(contributionId).delete()
            .addOnFailureListener { Log.w(TAG, "No se pudo deshacer el aporte", it) }
    }

    override suspend fun update(goalId: String, name: String, targetCents: Long) {
        commit { update(goalsRef().document(goalId), mapOf(F_NAME to name, F_TARGET to targetCents)) }
    }

    override suspend fun removeMember(goalId: String, uid: String) {
        val ref = goalsRef().document(goalId)
        commit {
            delete(ref.collection(MEMBERS).document(uid))
            update(ref, F_MEMBER_UIDS, FieldValue.arrayRemove(uid))
        }
    }

    override suspend fun leave(goalId: String) {
        val uid = uid()
        val ref = goalsRef().document(goalId)
        commit {
            delete(ref.collection(MEMBERS).document(uid))
            update(ref, F_MEMBER_UIDS, FieldValue.arrayRemove(uid))
        }
    }

    override suspend fun delete(goalId: String) {
        val ref = goalsRef().document(goalId)
        val code = guard { ref.get(Source.SERVER).await().getString(F_CODE) }
        val children = guard {
            ref.collection(CONTRIBUTIONS).get(Source.SERVER).await().documents +
                ref.collection(MEMBERS).get(Source.SERVER).await().documents
        }
        // Primero los hijos (en lotes) y al final la invitación y la meta.
        children.map { it.reference }.chunked(BATCH_LIMIT).forEach { chunk -> commit { chunk.forEach { delete(it) } } }
        commit {
            if (!code.isNullOrBlank()) delete(db!!.collection(INVITES).document(code))
            delete(ref)
        }
    }

    override suspend fun rename(myName: String) {
        val uid = uid()
        val ids = guard { goalsRef().whereArrayContains(F_MEMBER_UIDS, uid).get(Source.SERVER).await().documents.map { it.id } }
        if (ids.isEmpty()) return
        commit { ids.forEach { update(goalsRef().document(it).collection(MEMBERS).document(uid), F_NAME, myName) } }
    }

    override suspend fun deleteAllMyData() {
        val uid = uid()
        val docs = guard { goalsRef().whereArrayContains(F_MEMBER_UIDS, uid).get(Source.SERVER).await().documents }
        docs.forEach { doc ->
            if (doc.getString(F_MODERATOR) == uid) {
                delete(doc.id)
            } else {
                val mine = guard { doc.reference.collection(CONTRIBUTIONS).whereEqualTo(F_UID, uid).get(Source.SERVER).await().documents }
                mine.map { it.reference }.chunked(BATCH_LIMIT).forEach { chunk -> commit { chunk.forEach { delete(it) } } }
                leave(doc.id)
            }
        }
        guard { auth?.currentUser?.delete()?.await() }
        auth?.signOut()
    }

    // ---------- Utilidades ----------

    private suspend fun commit(block: WriteBatch.() -> Unit) {
        val batch = db!!.batch()
        batch.block()
        guard { batch.commit().await() }
    }

    /** Traduce los errores de Firebase y corta la espera si no hay conexión. */
    private suspend fun <T> guard(block: suspend () -> T): T = try {
        withTimeout(TIMEOUT_MS) { block() }
    } catch (e: TimeoutCancellationException) {
        throw SharedException(SharedError.OFFLINE, e)
    } catch (e: FirebaseFirestoreException) {
        throw SharedException(
            when (e.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> SharedError.OFFLINE
                FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.NOT_FOUND -> SharedError.DENIED
                else -> SharedError.UNKNOWN
            },
            e,
        )
    } catch (e: SharedException) {
        throw e
    } catch (e: Exception) {
        throw SharedException(SharedError.UNKNOWN, e)
    }

    private companion object {
        const val TAG = "MetasCompartidas"
        const val APP_NAME = "ahorro-compartidas"
        const val TIMEOUT_MS = 15_000L
        const val BATCH_LIMIT = 400
        const val MAX_HISTORY = 500L
        const val ALERT_LIMIT = 50L
        const val GOALS = "goals"
        const val MEMBERS = "members"
        const val CONTRIBUTIONS = "contributions"
        const val INVITES = "invites"
        const val F_NAME = "name"
        const val F_THEME = "theme"
        const val F_ICON = "icon"
        const val F_TARGET = "targetCents"
        const val F_CURRENCY = "currency"
        const val F_CODE = "code"
        const val F_MODERATOR = "moderatorUid"
        const val F_MEMBER_UIDS = "memberUids"
        const val F_CREATED = "createdAt"
        const val F_ROLE = "role"
        const val F_JOINED = "joinedAt"
        const val F_UID = "uid"
        const val F_AMOUNT = "amountCents"
        const val F_NOTE = "note"
        const val F_AT = "at"
        const val F_GOAL_ID = "goalId"
        const val ROLE_MODERATOR = "moderator"
        const val ROLE_MEMBER = "member"
    }
}
