package com.example.data

import android.content.Context
import com.example.R
import com.example.game.ArenaConfig
import com.example.game.ArenaTheme
import com.example.game.CombatantState
import com.example.game.TeamCodeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

data class RandomMatchResult(
    val room: DuelRoomDoc,
    val joinedExisting: Boolean
)

/**
 * Pure selector filtering out self-hosted, occupied, or non-waiting rooms
 * before picking randomized candidates for Firestore matchmaking.
 */
object RandomMatchSelector {
    fun pickCandidates(rooms: List<DuelRoomDoc>, myUid: String, random: Random = Random.Default): List<DuelRoomDoc> =
        rooms.filter {
            it.id.isNotBlank() &&
                it.status == "waiting" &&
                it.guestId.isBlank() &&
                it.hostId.isNotBlank() &&
                it.hostId != myUid
        }.shuffled(random)
}

/**
 * Firestore repository strictly bound to R.string.firestore_database_id.
 * Enforces fail-fast auth checks, atomic room join batches, query-rule parity, and Result<T> safety.
 */
class DuelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeOpenDuels(): Flow<List<DuelRoomDoc>> = flow {
        val uid = requireUserId()
        val path = "duels"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "waiting")
                .whereEqualTo("guestId", "")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DuelRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.hostId != uid }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDuel(duelId: String): Flow<DuelRoomDoc?> = flow {
        val uid = requireUserId()
        require(duelId.isNotBlank()) { "duelId must not be blank" }
        val path = "duels/$duelId"
        emitAll(
            db.collection("duels").document(duelId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        DuelRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveFirestoreError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeDuelPlayers(duelId: String): Flow<List<PlayerCombatDoc>> = flow {
        val uid = requireUserId()
        require(duelId.isNotBlank()) { "duelId must not be blank" }
        val path = "duels/$duelId/players"
        emitAll(
            db.collection("duels").document(duelId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PlayerCombatDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserStats(userId: String): Flow<UserStatsDoc?> = flow {
        val uid = requireUserId()
        val targetUid = userId.ifBlank { uid }
        val path = "users/$targetUid/stats/summary"
        emitAll(
            db.collection("users").document(targetUid).collection("stats").document("summary")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        UserStatsDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActiveFirestoreError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun createDuel(
        displayName: String,
        theme: ArenaTheme,
        maxRounds: Int,
        customCode: String? = null
    ): Result<DuelRoomDoc> {
        var docPath = "duels"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Agent" }.take(32)
            val safeMaxRounds = if (maxRounds == 5) 5L else 3L
            val roomCode = if (!customCode.isNullOrBlank()) {
                if (!TeamCodeUtils.isValid(customCode)) {
                    return Result.failure(IllegalArgumentException("El código de equipo debe tener 6 letras o números."))
                }
                val normalized = TeamCodeUtils.normalize(customCode)
                val existing = db.collection("duels")
                    .whereEqualTo("code", normalized)
                    .whereEqualTo("status", "waiting")
                    .whereEqualTo("guestId", "")
                    .limit(1)
                    .get()
                    .await()
                if (existing.documents.isNotEmpty()) {
                    return Result.failure(IllegalStateException("Ese código de equipo ya está en uso."))
                }
                normalized
            } else {
                generateRoomCode()
            }
            val duelRef = db.collection("duels").document()
            docPath = duelRef.path
            val duelDoc = DuelRoomDoc(
                id = duelRef.id,
                hostId = uid,
                hostName = cleanName,
                memberUids = listOf(uid),
                code = roomCode,
                maxRounds = safeMaxRounds,
                arenaTheme = theme.name
            )
            val hostPlayer = PlayerCombatDoc(
                userId = uid,
                memberUids = listOf(uid),
                displayName = cleanName,
                posX = 0.0,
                posZ = ArenaConfig.HOST_SPAWN_Z.toDouble(),
                yawDeg = 0.0,
                seq = 1L
            )
            val batch = db.batch()
            batch.set(duelRef, duelDoc.toCreateMap())
            batch.set(duelRef.collection("players").document(uid), hostPlayer.toCreateMap())
            batch.commit().await()
            Result.success(duelDoc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinDuelById(duelId: String, displayName: String): Result<DuelRoomDoc> {
        val docPath = "duels/$duelId"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Challenger" }.take(32)
            val duelRef = db.collection("duels").document(duelId)
            val snap = duelRef.get().await()
            val duel = snap.toObject(
                DuelRoomDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: error("Room not found.")
            if (duel.status != "waiting" || duel.guestId.isNotBlank()) {
                error("Room is no longer available.")
            }
            if (duel.hostId == uid) {
                return Result.success(duel)
            }
            val members = listOf(duel.hostId, uid)
            val deadlineMs = System.currentTimeMillis() + (ArenaConfig.ROUND_DURATION_SEC * 1000f).toLong()
            val guestPlayer = PlayerCombatDoc(
                userId = uid,
                memberUids = members,
                displayName = cleanName,
                posX = 0.0,
                posZ = ArenaConfig.GUEST_SPAWN_Z.toDouble(),
                yawDeg = 180.0,
                seq = 1L
            )
            val batch = db.batch()
            batch.update(
                duelRef,
                mapOf(
                    "guestId" to uid,
                    "guestName" to cleanName,
                    "memberUids" to members,
                    "status" to "playing",
                    "roundEndsAtMs" to deadlineMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(duelRef.collection("players").document(uid), guestPlayer.toCreateMap())
            batch.update(
                duelRef.collection("players").document(duel.hostId),
                mapOf(
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                duel.copy(
                    guestId = uid,
                    guestName = cleanName,
                    memberUids = members,
                    status = "playing",
                    roundEndsAtMs = deadlineMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinDuelByCode(rawCode: String, displayName: String): Result<DuelRoomDoc> {
        val code = rawCode.trim().uppercase()
        if (code.length != 6 || !code.all { it.isLetterOrDigit() }) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        return try {
            requireUserId()
            val query = db.collection("duels")
                .whereEqualTo("code", code)
                .whereEqualTo("status", "waiting")
                .whereEqualTo("guestId", "")
                .limit(1)
                .get()
                .await()
            val room = query.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No waiting duel found for code $code."))
            joinDuelById(room.id, displayName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "duels")
            Result.failure(e)
        }
    }

    /**
     * Random matchmaking backed directly by the existing `duels` collection.
     * Shuffles open waiting rooms from other players and attempts atomic batch joins;
     * falls back to creating a new open waiting room if none are available or all raced.
     */
    suspend fun findOrCreateRandomMatch(
        displayName: String,
        theme: ArenaTheme,
        maxRounds: Int
    ): Result<RandomMatchResult> {
        return try {
            val uid = requireUserId()
            val query = db.collection("duels")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("guestId", "")
                .limit(12)
                .get()
                .await()
            val openRooms = query.toObjects(
                DuelRoomDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val candidates = RandomMatchSelector.pickCandidates(openRooms, uid).take(3)
            for (candidate in candidates) {
                val joined = joinDuelById(candidate.id, displayName)
                if (joined.isSuccess) {
                    return Result.success(RandomMatchResult(joined.getOrThrow(), joinedExisting = true))
                }
            }
            val created = createDuel(displayName, theme, maxRounds)
            created.map { RandomMatchResult(it, joinedExisting = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "duels")
            Result.failure(e)
        }
    }

    suspend fun pushPlayerState(
        duelId: String,
        memberUids: List<String>,
        localState: CombatantState
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val path = "duels/$duelId/players/$uid"
        return try {
            val safeMembers = if (memberUids.isEmpty()) listOf(uid) else memberUids.take(2)
            val payload = mapOf(
                "memberUids" to safeMembers,
                "displayName" to localState.name.ifBlank { "Agent" }.take(32),
                "posX" to localState.posX.toDouble().coerceIn(-18.0, 18.0),
                "posZ" to localState.posZ.toDouble().coerceIn(-18.0, 18.0),
                "yawDeg" to localState.yawDeg.toDouble().coerceIn(-360.0, 360.0),
                "hp" to localState.hp.toLong().coerceIn(0L, 100L),
                "shield" to localState.shield.toLong().coerceIn(0L, 50L),
                "ammo" to localState.ammo.toLong().coerceIn(0L, 18L),
                "seq" to localState.seq.coerceAtLeast(1L),
                "lastShotAtMs" to localState.lastShotAtMs.coerceAtLeast(0L),
                "lastHitAtMs" to localState.lastHitAtMs.coerceAtLeast(0L),
                "lastDamage" to localState.lastDamage.toLong().coerceIn(0L, 100L),
                "shotsFired" to localState.shotsFired.toLong().coerceIn(0L, 9999L),
                "shotsHit" to localState.shotsHit.toLong().coerceIn(0L, 9999L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("duels").document(duelId).collection("players").document(uid)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDuelRoundState(
        duelId: String,
        status: String,
        roundNumber: Int,
        hostScore: Int,
        guestScore: Int,
        roundEndsAtMs: Long,
        winnerId: String
    ): Result<Unit> {
        val path = "duels/$duelId"
        return try {
            requireUserId()
            db.collection("duels").document(duelId).update(
                mapOf(
                    "status" to status,
                    "roundNumber" to roundNumber.toLong().coerceIn(1L, 5L),
                    "hostScore" to hostScore.toLong().coerceIn(0L, 5L),
                    "guestScore" to guestScore.toLong().coerceIn(0L, 5L),
                    "roundEndsAtMs" to roundEndsAtMs.coerceAtLeast(0L),
                    "winnerId" to winnerId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun forfeitOrLeaveDuel(duelId: String, isWaitingHost: Boolean, opponentId: String): Result<Unit> {
        val path = "duels/$duelId"
        return try {
            requireUserId()
            val ref = db.collection("duels").document(duelId)
            if (isWaitingHost) {
                ref.delete().await()
            } else {
                val winner = opponentId.ifBlank { "draw" }
                ref.update(
                    mapOf(
                        "status" to "finished",
                        "winnerId" to winner,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcome(
        won: Boolean,
        isDraw: Boolean,
        hits: Int,
        shots: Int
    ): Result<Unit> {
        var path = "users/unknown/stats/summary"
        return try {
            val uid = requireUserId()
            path = "users/$uid/stats/summary"
            val ref = db.collection("users").document(uid).collection("stats").document("summary")
            val snap = ref.get().await()
            val existing = snap.toObject(
                UserStatsDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (existing == null) {
                val initialStreak = if (won) 1L else 0L
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "wins" to if (won) 1L else 0L,
                        "losses" to if (!won && !isDraw) 1L else 0L,
                        "draws" to if (isDraw) 1L else 0L,
                        "totalHits" to hits.toLong().coerceAtLeast(0L),
                        "totalShots" to shots.toLong().coerceAtLeast(0L),
                        "currentStreak" to initialStreak,
                        "bestStreak" to initialStreak,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val nextStreak = if (won) existing.currentStreak + 1L else 0L
                ref.update(
                    mapOf(
                        "wins" to existing.wins + if (won) 1L else 0L,
                        "losses" to existing.losses + if (!won && !isDraw) 1L else 0L,
                        "draws" to existing.draws + if (isDraw) 1L else 0L,
                        "totalHits" to existing.totalHits + hits.toLong().coerceAtLeast(0L),
                        "totalShots" to existing.totalShots + shots.toLong().coerceAtLeast(0L),
                        "currentStreak" to nextStreak,
                        "bestStreak" to maxOf(existing.bestStreak, nextStreak),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun logIfActiveFirestoreError(
        error: Throwable,
        expectedUid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun generateRoomCode(): String =
            buildString(6) {
                repeat(6) { append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)]) }
            }
    }
}
