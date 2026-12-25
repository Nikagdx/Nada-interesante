package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.snapshots

/**
 * Firestore repository for Cyberclub profiles, mail, redeem codes, live events,
 * dynamic shop price overrides, and verified Owner admin operations.
 * Bound strictly to R.string.firestore_database_id.
 */
class EconomyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google.")

    fun isCurrentUserProtectedOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return OwnerPolicy.isProtectedOwnerEmail(user.email, user.isEmailVerified)
    }

    fun isCurrentUserVerifiedOwner(): Boolean = isCurrentUserProtectedOwner()

    suspend fun isCurrentUserAuthorizedOwner(): Boolean {
        val user = auth.currentUser ?: return false
        if (OwnerPolicy.isProtectedOwnerEmail(user.email, user.isEmailVerified)) return true
        val emailKey = OwnerPolicy.normalizeEmail(user.email)
        if (user.isEmailVerified && OwnerPolicy.isValidEmailFormat(emailKey)) {
            val allowSnap = runCatching {
                db.collection("owner_allowlist").document(emailKey).get().await()
            }.getOrNull()
            if (allowSnap?.exists() == true && allowSnap.getBoolean("active") == true) {
                return true
            }
        }
        val profileSnap = runCatching {
            db.collection("user_profiles").document(user.uid).get().await()
        }.getOrNull()
        val badges = (profileSnap?.get("badges") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return badges.any { PlayerBadge.fromRaw(it) == PlayerBadge.OWNER }
    }

    fun observeOwnAllowlistEntry(): Flow<Boolean> = flow {
        val user = auth.currentUser ?: run {
            emit(false)
            return@flow
        }
        val emailKey = OwnerPolicy.normalizeEmail(user.email)
        if (!user.isEmailVerified || !OwnerPolicy.isValidEmailFormat(emailKey)) {
            emit(false)
            return@flow
        }
        if (emailKey in OwnerPolicy.PROTECTED_OWNER_EMAILS) {
            emit(true)
            return@flow
        }
        val path = "owner_allowlist/$emailKey"
        emitAll(
            db.collection("owner_allowlist").document(emailKey)
                .snapshots()
                .map { snap -> snap.exists() && snap.getBoolean("active") == true }
                .catch { error ->
                    logIfActive(error, user.uid, OperationType.GET, path)
                    emit(false)
                }
        )
    }

    fun observeOwnProfile(): Flow<PlayerProfile?> = flow {
        val uid = requireUid()
        val path = "user_profiles/$uid"
        emitAll(
            db.collection("user_profiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        PlayerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.sanitized()
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeMail(): Flow<List<MailMessageDoc>> = flow {
        val uid = requireUid()
        val path = "users/$uid/mail"
        emitAll(
            db.collection("users").document(uid).collection("mail")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MailMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeEvents(): Flow<List<EventDoc>> = flow {
        val uid = requireUid()
        val path = "events"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EventDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeShopOverrides(): Flow<List<ShopPriceOverrideDoc>> = flow {
        val uid = requireUid()
        val path = "shop_overrides"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ShopPriceOverrideDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRedeemCodes(): Flow<List<RedeemCodeDoc>> = flow {
        val uid = requireUid()
        val path = "redeem_codes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        RedeemCodeDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun upsertOwnProfile(profile: PlayerProfile, isCreate: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sin sesión"))
        val uid = user.uid
        val path = "user_profiles/$uid"
        return try {
            val verifiedEmail = if (user.isEmailVerified) OwnerPolicy.normalizeEmail(user.email) else ""
            val safe = profile.copy(
                userId = uid,
                email = profile.email.ifBlank { verifiedEmail }
            ).sanitized()
            val ref = db.collection("user_profiles").document(uid)
            val existingExists = if (isCreate) false else ref.get().await().exists()
            val createDoc = isCreate || !existingExists
            val payload = safe.toFirestoreMap(isCreate = createDoc).toMutableMap()
            if (!createDoc) {
                // Never overwrite admin-managed badges or ban flags during normal gameplay syncs.
                payload.remove("badges")
                payload.remove("banned")
            } else if (isCurrentUserAuthorizedOwner()) {
                payload["badges"] = OwnerPolicy.mergePermanentOwnerBadges(safe.badges)
                payload["banned"] = false
            } else {
                payload["badges"] = emptyList<String>()
                payload["banned"] = false
            }
            if (createDoc) {
                ref.set(payload).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMonthlyRanking(profile: PlayerProfile, badges: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val safe = profile.copy(userId = uid).sanitized()
        val monthKey = safe.rankMonth
        val path = "monthly_rankings/$monthKey/entries/$uid"
        return try {
            val entry = RankingEntryDoc(
                userId = uid,
                displayName = safe.displayName,
                monthKey = monthKey,
                rankPoints = safe.monthlyRankPoints,
                wins = safe.monthlyWins,
                matchesPlayed = safe.monthlyMatches,
                level = safe.level,
                equippedSkinId = safe.equippedSkinId,
                badges = badges.distinct().take(10)
            )
            db.collection("monthly_rankings")
                .document(monthKey)
                .collection("entries")
                .document(uid)
                .set(entry.toFirestoreMap())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMonthlyRankings(monthKey: String): Flow<List<RankingEntryDoc>> = flow {
        val uid = requireUid()
        val path = "monthly_rankings/$monthKey/entries"
        emitAll(
            db.collection("monthly_rankings")
                .document(monthKey)
                .collection("entries")
                .orderBy("rankPoints", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        RankingEntryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<RankingEntryDoc> { it.rankPoints }.thenByDescending { it.wins })
                }
                .catch { error ->
                    logIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun claimMailMessage(mailId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid/mail/$mailId"
        return try {
            db.collection("users").document(uid).collection("mail").document(mailId)
                .update(mapOf("claimed" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemCode(rawCode: String): Result<RedeemCodeDoc> {
        val code = rawCode.trim().uppercase()
        val path = "redeem_codes/$code"
        return try {
            requireUid()
            val ref = db.collection("redeem_codes").document(code)
            val snap = ref.get().await()
            val doc = snap.toObject(
                RedeemCodeDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Código no encontrado."))
            if (!doc.active) return Result.failure(IllegalStateException("Código inactivo."))
            if (doc.usedCount >= doc.maxUses) return Result.failure(IllegalStateException("Código agotado."))
            ref.update(mapOf("usedCount" to doc.usedCount + 1L)).await()
            Result.success(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Owner Admin Operations (protected Owners, allowlisted emails & OWNER badge)
    // =========================================================================

    suspend fun listAllProfilesForOwner(): Result<List<PlayerProfile>> {
        val path = "user_profiles"
        return try {
            if (!isCurrentUserAuthorizedOwner()) {
                return Result.failure(SecurityException("Permisos de Owner requeridos."))
            }
            val snap = db.collection(path).get().await()
            val list = snap.toObjects(
                PlayerProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.sanitized() }
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun listOwnerAllowlist(): Result<List<OwnerAllowlistDoc>> {
        val path = "owner_allowlist"
        return try {
            if (!isCurrentUserAuthorizedOwner()) {
                return Result.failure(SecurityException("Permisos de Owner requeridos."))
            }
            val snap = db.collection(path).get().await()
            val docs = snap.toObjects(
                OwnerAllowlistDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.email }
            Result.success(docs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun ownerAddAllowlistEmail(rawEmail: String): Result<Unit> {
        val cleanEmail = OwnerPolicy.normalizeEmail(rawEmail)
        if (!OwnerPolicy.isValidEmailFormat(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Correo inválido."))
        }
        val path = "owner_allowlist/$cleanEmail"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val actorUid = requireUid()
            db.collection("owner_allowlist").document(cleanEmail)
                .set(
                    mapOf(
                        "email" to cleanEmail,
                        "addedBy" to actorUid,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // Also promote any existing profile matching this email immediately.
            val matching = runCatching {
                db.collection("user_profiles").whereEqualTo("email", cleanEmail).get().await()
            }.getOrNull()
            matching?.documents?.forEach { doc ->
                val current = doc.toObject(PlayerProfile::class.java)
                val merged = OwnerPolicy.mergePermanentOwnerBadges(current?.badges.orEmpty())
                doc.reference.update(
                    mapOf(
                        "badges" to merged,
                        "banned" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerRemoveAllowlistEmail(rawEmail: String): Result<Unit> {
        val cleanEmail = OwnerPolicy.normalizeEmail(rawEmail)
        if (cleanEmail in OwnerPolicy.PROTECTED_OWNER_EMAILS) {
            return Result.failure(IllegalStateException("Este correo Owner es permanente y no se puede quitar."))
        }
        val path = "owner_allowlist/$cleanEmail"
        return try {
            if (!isCurrentUserProtectedOwner()) {
                return Result.failure(SecurityException("Solo un Owner principal protegido puede quitar correos de la lista."))
            }
            db.collection("owner_allowlist").document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerGrantOwnerByUid(targetUid: String): Result<Unit> {
        val path = "user_profiles/$targetUid"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val ref = db.collection("user_profiles").document(targetUid)
            val snap = ref.get().await()
            val current = snap.toObject(PlayerProfile::class.java)
                ?: return Result.failure(IllegalStateException("Usuario no encontrado."))
            val merged = OwnerPolicy.mergePermanentOwnerBadges(current.badges)
            ref.update(
                mapOf(
                    "badges" to merged,
                    "banned" to false,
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

    suspend fun ownerGiftCurrency(targetUid: String, addCoins: Long, addDiamonds: Long): Result<Unit> {
        val path = "user_profiles/$targetUid"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val ref = db.collection("user_profiles").document(targetUid)
            val snap = ref.get().await()
            val current = snap.toObject(PlayerProfile::class.java)
                ?: return Result.failure(IllegalStateException("Usuario no encontrado."))
            ref.update(
                mapOf(
                    "coins" to (current.coins + addCoins).coerceAtLeast(0L),
                    "diamonds" to (current.diamonds + addDiamonds).coerceAtLeast(0L),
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

    suspend fun ownerBoostPassTier(targetUid: String, targetTier: Long): Result<Unit> {
        val path = "user_profiles/$targetUid"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            db.collection("user_profiles").document(targetUid)
                .update(
                    mapOf(
                        "passTier" to targetTier.coerceIn(1L, 20L),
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

    suspend fun ownerUpdateBadges(targetUid: String, badges: List<String>): Result<Unit> {
        val path = "user_profiles/$targetUid"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val ref = db.collection("user_profiles").document(targetUid)
            val existing = ref.get().await().toObject(PlayerProfile::class.java)
            val hasExistingOwner = existing != null &&
                OwnerPolicy.isProtectedOwnerAccount(existing.email, existing.badges)
            val requestedOwner = badges.any { PlayerBadge.fromRaw(it) == PlayerBadge.OWNER }
            val finalBadges = if (hasExistingOwner || requestedOwner) {
                OwnerPolicy.mergePermanentOwnerBadges(badges)
            } else {
                badges.mapNotNull { PlayerBadge.fromRaw(it)?.name }.distinct().take(10)
            }
            ref.update(
                mapOf(
                    "badges" to finalBadges,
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

    suspend fun ownerSetBanned(targetUid: String, banned: Boolean): Result<Unit> {
        val path = "user_profiles/$targetUid"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val ref = db.collection("user_profiles").document(targetUid)
            val existing = ref.get().await().toObject(PlayerProfile::class.java)
            if (banned && existing != null && OwnerPolicy.isProtectedOwnerAccount(existing.email, existing.badges)) {
                return Result.failure(IllegalStateException("No se puede suspender a una cuenta Owner protegida."))
            }
            ref.update(
                mapOf(
                    "banned" to banned,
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

    suspend fun ownerSendMail(
        targetUid: String,
        title: String,
        body: String,
        coins: Long,
        diamonds: Long,
        skinId: String = "",
        weaponId: String = "",
        accessoryId: String = ""
    ): Result<Unit> {
        val path = "users/$targetUid/mail"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            val mailRef = db.collection("users").document(targetUid).collection("mail").document()
            mailRef.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Regalo del Owner" }.take(64),
                    "body" to body.trim().take(300),
                    "senderName" to "OWNER • CYBERCLUB",
                    "coins" to coins.coerceAtLeast(0L),
                    "diamonds" to diamonds.coerceAtLeast(0L),
                    "skinId" to skinId.trim(),
                    "weaponId" to weaponId.trim(),
                    "accessoryId" to accessoryId.trim(),
                    "claimed" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerUpsertRedeemCode(
        code: String,
        description: String,
        coins: Long,
        diamonds: Long,
        skinId: String,
        maxUses: Long,
        audience: String = CodeAudience.TODOS
    ): Result<Unit> {
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(24)
        val cleanAudience = CodeAudience.normalize(audience)
        val path = "redeem_codes/$clean"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            if (clean.length < 3) return Result.failure(IllegalArgumentException("Código inválido."))
            db.collection("redeem_codes").document(clean)
                .set(
                    mapOf(
                        "code" to clean,
                        "description" to description.trim().take(120),
                        "coins" to coins.coerceAtLeast(0L),
                        "diamonds" to diamonds.coerceAtLeast(0L),
                        "skinId" to skinId.trim(),
                        "audience" to cleanAudience,
                        "maxUses" to maxUses.coerceAtLeast(1L),
                        "usedCount" to 0L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerUpsertEvent(
        id: String,
        title: String,
        description: String,
        badgeText: String,
        coinReward: Long,
        diamondReward: Long,
        skinRewardId: String,
        active: Boolean
    ): Result<Unit> {
        val safeId = id.trim().ifBlank { "evt_${System.currentTimeMillis()}" }
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        val path = "events/$safeId"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            db.collection("events").document(safeId)
                .set(
                    mapOf(
                        "title" to title.trim().take(64),
                        "description" to description.trim().take(240),
                        "badgeText" to badgeText.trim().ifBlank { "ACTIVO" }.take(20),
                        "coinReward" to coinReward.coerceAtLeast(0L),
                        "diamondReward" to diamondReward.coerceAtLeast(0L),
                        "skinRewardId" to skinRewardId.trim(),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSetPriceOverride(itemId: String, coinPrice: Long, diamondPrice: Long): Result<Unit> {
        val safeId = itemId.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        val path = "shop_overrides/$safeId"
        return try {
            if (!isCurrentUserAuthorizedOwner()) return Result.failure(SecurityException("Solo Owner."))
            db.collection("shop_overrides").document(safeId)
                .set(
                    mapOf(
                        "itemId" to safeId,
                        "coinPrice" to coinPrice.coerceAtLeast(0L),
                        "diamondPrice" to diamondPrice.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logIfActive(error: Throwable, expectedUid: String, op: OperationType, path: String) {
        val firestoreErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreErr == null && error is CancellationException) return
        val ex = firestoreErr ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
