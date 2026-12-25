package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CyberAiCoach
import com.example.data.CodeAudience
import com.example.data.DuelRepository
import com.example.data.DuelRoomDoc
import com.example.data.EconomyRepository
import com.example.data.EventDoc
import com.example.data.LocalProfileStore
import com.example.data.MailMessageDoc
import com.example.data.OwnerAllowlistDoc
import com.example.data.OwnerPolicy
import com.example.data.PlayerBadge
import com.example.data.PlayerCombatDoc
import com.example.data.PlayerProfile
import com.example.data.ProfileProgression
import com.example.data.RankingEntryDoc
import com.example.data.RedeemCodeDoc
import com.example.data.UserStatsDoc
import com.example.game.ArenaConfig
import com.example.game.ArenaTheme
import com.example.game.BotDifficulty
import com.example.game.BundleDefinition
import com.example.game.DuelPhase
import com.example.game.DuelRenderSnapshot
import com.example.game.DuoLiteSyncFilter
import com.example.game.EconomyCatalog
import com.example.game.EmoteDefinition
import com.example.game.GameEventDefinition
import com.example.game.GameSimulation
import com.example.game.HudFeedbackEvent
import com.example.game.MissionDefinition
import com.example.game.PassTierReward
import com.example.game.PlayerInputFrame
import com.example.game.RankCatalog
import com.example.game.SkinCatalog
import com.example.game.SyncSample
import com.example.game.TeamCodeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AppDestination {
    data object Lobby : AppDestination
    data object Characters : AppDestination
    data object Shop : AppDestination
    data object Inventory : AppDestination
    data object BattlePass : AppDestination
    data object Missions : AppDestination
    data object Events : AppDestination
    data object Mail : AppDestination
    data object Profile : AppDestination
    data object Ranking : AppDestination
    data object AiCoach : AppDestination
    data object OwnerPanel : AppDestination
    data class WaitingRoom(
        val duelId: String,
        val code: String,
        val theme: ArenaTheme,
        val maxRounds: Int,
        val isDuoLite: Boolean = false,
        val isMatchmaking: Boolean = false
    ) : AppDestination
    data class Arena(
        val isBotMatch: Boolean,
        val duelId: String?,
        val isDuoLite: Boolean = false,
        val teamCode: String? = null
    ) : AppDestination
}

data class ArenaInputState(
    val moveRight: Float = 0f,
    val moveForward: Float = 0f,
    val fireHeld: Boolean = false
)

/**
 * Unified ViewModel for CYBERCLUB.
 * Preserves live PvP Firestore sync, Guest local-only safety, permanent verified Owner authority,
 * 13-skin progression, economy, Battle Pass, missions, mail, events, redeem codes, and combat loop.
 */
class CyberDuelViewModel(
    private val repository: DuelRepository?,
    val currentUserId: String,
    initialDisplayName: String,
    val isGuestMode: Boolean = false,
    private val economyRepository: EconomyRepository? = null,
    private val localStore: LocalProfileStore? = null,
    authEmail: String? = null,
    isEmailVerified: Boolean = false
) : ViewModel() {

    private val sessionEmail: String = OwnerPolicy.normalizeEmail(authEmail)
    private val sessionEmailVerified: Boolean = isEmailVerified

    val isProtectedOwnerSession: Boolean =
        !isGuestMode && OwnerPolicy.isProtectedOwnerEmail(authEmail, isEmailVerified)

    private val _isAllowlistedOwner = MutableStateFlow(isProtectedOwnerSession)

    private val defaultName = initialDisplayName.trim().ifBlank { if (isGuestMode) "Invitado" else "CyberPlayer" }.take(24)

    private val _profile = MutableStateFlow(
        (localStore?.loadProfile(currentUserId, defaultName)
            ?: PlayerProfile(userId = currentUserId, displayName = defaultName))
            .let { loaded ->
                if (sessionEmailVerified && sessionEmail.isNotBlank() && loaded.email.isBlank()) {
                    loaded.copy(email = sessionEmail)
                } else {
                    loaded
                }
            }
    )
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    /**
     * Reactive Owner authority across protected emails (fxrnxntelles@gmail.com, itachigdx@gmail.com),
     * chosen allowlisted emails, and profiles granted the permanent OWNER badge.
     */
    val isOwnerSession: StateFlow<Boolean> =
        if (isGuestMode) {
            MutableStateFlow(false).asStateFlow()
        } else {
            combine(_profile, _isAllowlistedOwner) { prof, allowlisted ->
                OwnerPolicy.hasOwnerAccess(
                    email = authEmail,
                    emailVerified = isEmailVerified,
                    badges = prof.badges,
                    isAllowlisted = allowlisted
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                OwnerPolicy.isProtectedOwnerEmail(authEmail, isEmailVerified)
            )
        }

    val displayName: StateFlow<String> = _profile.map { it.displayName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _profile.value.displayName)

    private val _mailList = MutableStateFlow(
        localStore?.loadMail(currentUserId) ?: listOf(
            MailMessageDoc(
                id = "welcome_gift",
                title = "¡Bienvenido a CYBERCLUB!",
                body = "Reclama tu bono inicial por la actualización definitiva.",
                senderName = "CYBERCLUB",
                coins = 1200L,
                diamonds = 100L
            )
        )
    )
    val mailList: StateFlow<List<MailMessageDoc>> = _mailList.asStateFlow()

    private val _priceOverrides = MutableStateFlow(localStore?.loadPriceOverrides() ?: emptyMap())
    val priceOverrides: StateFlow<Map<String, Pair<Int, Int>>> = _priceOverrides.asStateFlow()

    private val _eventsList = MutableStateFlow(EconomyCatalog.defaultEvents)
    val eventsList: StateFlow<List<GameEventDefinition>> = _eventsList.asStateFlow()

    private val defaultRedeemCodeDocs: List<RedeemCodeDoc> = EconomyCatalog.defaultCodes.map {
        RedeemCodeDoc(
            id = it.code,
            code = it.code,
            description = it.description,
            coins = it.coins.toLong(),
            diamonds = it.diamonds.toLong(),
            skinId = it.skinId ?: "",
            audience = CodeAudience.normalize(it.audience),
            maxUses = it.maxUses.toLong(),
            usedCount = 0L,
            active = true
        )
    }

    private val _redeemCodes = MutableStateFlow(defaultRedeemCodeDocs)
    val redeemCodes: StateFlow<List<RedeemCodeDoc>> = _redeemCodes.asStateFlow()

    private val _ownerUsers = MutableStateFlow<List<PlayerProfile>>(emptyList())
    val ownerUsers: StateFlow<List<PlayerProfile>> = _ownerUsers.asStateFlow()

    private val _ownerAllowlist = MutableStateFlow<List<OwnerAllowlistDoc>>(emptyList())
    val ownerAllowlist: StateFlow<List<OwnerAllowlistDoc>> = _ownerAllowlist.asStateFlow()

    private val _monthlyRankings = MutableStateFlow<UiState<List<RankingEntryDoc>>>(UiState.Loading)
    val monthlyRankings: StateFlow<UiState<List<RankingEntryDoc>>> = _monthlyRankings.asStateFlow()
    private var rankingListenerJob: Job? = null

    private val _destination = MutableStateFlow<AppDestination>(AppDestination.Lobby)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _selectedTheme = MutableStateFlow(ArenaTheme.NEON_GRID)
    val selectedTheme: StateFlow<ArenaTheme> = _selectedTheme.asStateFlow()

    private val _selectedMaxRounds = MutableStateFlow(3)
    val selectedMaxRounds: StateFlow<Int> = _selectedMaxRounds.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(true)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _musicEnabled = MutableStateFlow(true)
    val musicEnabled: StateFlow<Boolean> = _musicEnabled.asStateFlow()

    private val _currentMusicTrack = MutableStateFlow(LobbyTrack.NEON_CHILL)
    val currentMusicTrack: StateFlow<LobbyTrack> = _currentMusicTrack.asStateFlow()

    private val _renderSnapshot = MutableStateFlow(DuelRenderSnapshot())
    val renderSnapshot: StateFlow<DuelRenderSnapshot> = _renderSnapshot.asStateFlow()

    private val _feedbackEvent = MutableStateFlow<HudFeedbackEvent?>(null)
    val feedbackEvent: StateFlow<HudFeedbackEvent?> = _feedbackEvent.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.CONNECTING)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _hudLayout = MutableStateFlow(localStore?.loadHudLayout() ?: HudControlsLayout.default())
    val hudLayout: StateFlow<HudControlsLayout> = _hudLayout.asStateFlow()

    private val _activeEmote = MutableStateFlow<EmoteDefinition?>(null)
    val activeEmote: StateFlow<EmoteDefinition?> = _activeEmote.asStateFlow()

    private var emoteClearJob: Job? = null

    private val aiCoach by lazy { CyberAiCoach() }
    private val _aiMessages = MutableStateFlow<List<AiCoachMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiCoachMessage>> = _aiMessages.asStateFlow()
    private val _aiGenerating = MutableStateFlow(false)
    val aiGenerating: StateFlow<Boolean> = _aiGenerating.asStateFlow()
    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()
    private var aiStreamJob: Job? = null
    private var aiNextMsgId = 1L
    private var lastAiQuestion: String? = null

    @Volatile private var lastRemoteHeartbeatMs: Long = 0L

    fun updateHudLayout(layout: HudControlsLayout) {
        _hudLayout.value = layout
        localStore?.saveHudLayout(layout)
    }

    fun resetHudLayout() {
        val defaults = HudControlsLayout.default()
        _hudLayout.value = defaults
        localStore?.saveHudLayout(defaults)
        _statusMessage.value = "Controles restablecidos"
    }

    val openDuels: StateFlow<UiState<List<DuelRoomDoc>>> =
        if (repository == null || isGuestMode) {
            MutableStateFlow<UiState<List<DuelRoomDoc>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observeOpenDuels()
                .map<List<DuelRoomDoc>, UiState<List<DuelRoomDoc>>> { UiState.Success(it) }
                .catch { error ->
                    val fs = unwrapFirestoreError(error)
                    if (fs == null && error is CancellationException) throw error
                    emit(UiState.Error((fs ?: error).message ?: "No se pudieron cargar salas PvP"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        }

    val userStats: StateFlow<UiState<UserStatsDoc?>> =
        if (repository == null || isGuestMode) {
            MutableStateFlow<UiState<UserStatsDoc?>>(UiState.Success(null)).asStateFlow()
        } else {
            repository.observeUserStats(currentUserId)
                .map<UserStatsDoc?, UiState<UserStatsDoc?>> { UiState.Success(it) }
                .catch { error ->
                    val fs = unwrapFirestoreError(error)
                    if (fs == null && error is CancellationException) throw error
                    emit(UiState.Error((fs ?: error).message ?: "No se pudieron cargar estadísticas"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        }

    private var profileCreatedRemote = false
    private var pendingGuestMigration: PlayerProfile? = if (!isGuestMode) localStore?.consumePendingGuestMigration() else null
    private var activeSimulation: GameSimulation = createSimulation(isBot = true, isHost = true, oppId = "cyber_bot", oppName = "SHADOW-X")
    private var activeRoom: DuelRoomDoc? = null
    private var activeIsDuoLite: Boolean = false
    private var activeIsMatchmaking: Boolean = false
    private var simLoopJob: Job? = null
    private var roomListenerJob: Job? = null
    private var playersListenerJob: Job? = null
    private var syncPushJob: Job? = null
    private var matchOutcomeRecorded = false

    @Volatile private var inputState = ArenaInputState()
    @Volatile private var pendingYawDeltaDeg = 0f
    @Volatile private var pendingDash = false
    @Volatile private var pendingReload = false
    @Volatile private var pendingAbility = false

    init {
        if (!isGuestMode && economyRepository != null) {
            startEconomySync()
            refreshMonthlyRankings()
        } else {
            _monthlyRankings.value = UiState.Success(emptyList())
        }
        if (isOwnerSession.value) {
            refreshOwnerDirectory()
        }
        if (!isGuestMode && economyRepository != null) {
            viewModelScope.launch {
                isOwnerSession.collect { isOwner ->
                    if (isOwner) refreshOwnerDirectory()
                }
            }
        }
    }

    private fun startEconomySync() {
        val eco = economyRepository ?: return
        viewModelScope.launch {
            eco.observeOwnAllowlistEntry()
                .catch { Log.w(TAG, "Allowlist sync error", it) }
                .collect { allowlisted ->
                    _isAllowlistedOwner.value = allowlisted
                }
        }
        viewModelScope.launch {
            eco.observeOwnProfile()
                .catch { Log.w(TAG, "Profile sync error", it) }
                .collect { remote ->
                    val guestToMerge = pendingGuestMigration
                    if (remote != null) {
                        profileCreatedRemote = true
                        val hydrated = if (sessionEmailVerified && sessionEmail.isNotBlank() && remote.email.isBlank()) {
                            remote.copy(email = sessionEmail)
                        } else {
                            remote
                        }
                        if (guestToMerge != null) {
                            pendingGuestMigration = null
                            val merged = ProfileProgression.mergeGuestIntoAccount(
                                account = hydrated,
                                guest = guestToMerge,
                                isNewCloudAccount = false
                            )
                            commitProfile(merged)
                            _statusMessage.value = "¡Cuenta vinculada con Google y progreso guardado!"
                        } else {
                            if (hydrated !== remote) {
                                launch { eco.upsertOwnProfile(hydrated, isCreate = false) }
                            }
                            _profile.value = hydrated.sanitized()
                            localStore?.saveProfile(currentUserId, _profile.value)
                        }
                    } else if (!profileCreatedRemote) {
                        profileCreatedRemote = true
                        if (guestToMerge != null) {
                            pendingGuestMigration = null
                            val merged = ProfileProgression.mergeGuestIntoAccount(
                                account = _profile.value,
                                guest = guestToMerge,
                                isNewCloudAccount = true
                            )
                            _profile.value = merged
                            localStore?.saveProfile(currentUserId, merged)
                            eco.upsertOwnProfile(merged, isCreate = true)
                            eco.upsertMonthlyRanking(merged, effectiveBadges().map { it.name })
                            _statusMessage.value = "¡Cuenta vinculada con Google y progreso guardado!"
                        } else {
                            eco.upsertOwnProfile(_profile.value, isCreate = true)
                        }
                    }
                }
        }
        viewModelScope.launch {
            eco.observeMail()
                .catch { Log.w(TAG, "Mail sync error", it) }
                .collect { remoteMail ->
                    if (remoteMail.isNotEmpty()) {
                        _mailList.value = remoteMail
                        localStore?.saveMail(currentUserId, remoteMail)
                    }
                }
        }
        viewModelScope.launch {
            eco.observeEvents()
                .catch { Log.w(TAG, "Event sync error", it) }
                .collect { remoteEvents ->
                    if (remoteEvents.isNotEmpty()) {
                        _eventsList.value = remoteEvents.map { e: EventDoc ->
                            GameEventDefinition(
                                id = e.id.ifBlank { e.title },
                                title = e.title,
                                description = e.description,
                                badgeText = e.badgeText.ifBlank { "ACTIVO" },
                                coinReward = e.coinReward.toInt(),
                                diamondReward = e.diamondReward.toInt(),
                                skinRewardId = e.skinRewardId.ifBlank { null },
                                active = e.active
                            )
                        }
                    }
                }
        }
        viewModelScope.launch {
            eco.observeShopOverrides()
                .catch { Log.w(TAG, "Shop override sync error", it) }
                .collect { docs ->
                    if (docs.isNotEmpty()) {
                        val map = docs.associate { it.itemId to Pair(it.coinPrice.toInt(), it.diamondPrice.toInt()) }
                        _priceOverrides.value = map
                        localStore?.savePriceOverrides(map)
                    }
                }
        }
        viewModelScope.launch {
            eco.observeRedeemCodes()
                .catch { Log.w(TAG, "Codes sync error", it) }
                .collect { remoteCodes ->
                    val mergedByCode = LinkedHashMap<String, RedeemCodeDoc>()
                    defaultRedeemCodeDocs.forEach { d -> mergedByCode[d.code.uppercase()] = d }
                    remoteCodes.forEach { r ->
                        val key = r.code.trim().uppercase()
                        if (key.isNotEmpty()) {
                            val defaultFallback = mergedByCode[key]?.audience ?: CodeAudience.TODOS
                            mergedByCode[key] = r.copy(
                                code = key,
                                audience = if (r.audience.isBlank()) defaultFallback else CodeAudience.normalize(r.audience)
                            )
                        }
                    }
                    val customRemoteFirst = remoteCodes
                        .mapNotNull { r -> mergedByCode[r.code.trim().uppercase()] }
                        .filter { doc -> defaultRedeemCodeDocs.none { it.code.equals(doc.code, ignoreCase = true) } }
                    val mergedDefaults = defaultRedeemCodeDocs.mapNotNull { mergedByCode[it.code.uppercase()] }
                    _redeemCodes.value = (customRemoteFirst + mergedDefaults).distinctBy { it.code.uppercase() }
                }
        }
    }

    private fun commitProfile(next: PlayerProfile) {
        val safe = next.copy(userId = currentUserId).sanitized()
        _profile.value = safe
        localStore?.saveProfile(currentUserId, safe)
        if (!isGuestMode && economyRepository != null) {
            viewModelScope.launch {
                val res = economyRepository.upsertOwnProfile(safe, isCreate = !profileCreatedRemote)
                if (res.isSuccess) {
                    profileCreatedRemote = true
                }
                economyRepository.upsertMonthlyRanking(safe, effectiveBadges().map { it.name })
            }
        }
    }

    fun refreshMonthlyRankings() {
        val eco = economyRepository
        if (isGuestMode || eco == null) {
            _monthlyRankings.value = UiState.Success(emptyList())
            return
        }
        val monthKey = _profile.value.rankMonth.ifBlank { RankCatalog.currentMonthKey() }
        rankingListenerJob?.cancel()
        _monthlyRankings.value = UiState.Loading
        rankingListenerJob = viewModelScope.launch {
            eco.observeMonthlyRankings(monthKey)
                .catch { error ->
                    val fs = unwrapFirestoreError(error)
                    if (fs == null && error is CancellationException) throw error
                    _monthlyRankings.value = UiState.Error((fs ?: error).message ?: "No se pudo cargar el ranking.")
                }
                .collect { entries ->
                    _monthlyRankings.value = UiState.Success(entries)
                }
        }
    }

    fun effectiveBadges(): List<PlayerBadge> = _profile.value.effectiveBadges(isOwnerSession.value)

    fun effectivePrice(itemId: String, defaultCoins: Int, defaultDiamonds: Int): Pair<Int, Int> {
        return _priceOverrides.value[itemId] ?: Pair(defaultCoins, defaultDiamonds)
    }

    fun navigateTo(dest: AppDestination) {
        if (dest is AppDestination.OwnerPanel && !isOwnerSession.value) {
            _statusMessage.value = "Acceso exclusivo del propietario."
            return
        }
        if (dest is AppDestination.OwnerPanel) refreshOwnerDirectory()
        if (dest is AppDestination.Ranking) refreshMonthlyRankings()
        _destination.value = dest
    }

    fun currentSnapshot(): DuelRenderSnapshot = activeSimulation.snapshot()

    fun selectTheme(theme: ArenaTheme) { _selectedTheme.value = theme }
    fun selectMaxRounds(rounds: Int) { _selectedMaxRounds.value = if (rounds == 5) 5 else 3 }
    fun clearStatusMessage() { _statusMessage.value = null }
    fun toggleHaptics() { _hapticsEnabled.value = !_hapticsEnabled.value }
    fun toggleSound() { _soundEnabled.value = !_soundEnabled.value }
    fun toggleMusic() {
        val next = !_musicEnabled.value
        _musicEnabled.value = next
        _statusMessage.value = if (next) "Música: ${_currentMusicTrack.value.displayName}" else "Música del lobby silenciada"
    }
    fun nextMusicTrack() {
        val next = _currentMusicTrack.value.next()
        _currentMusicTrack.value = next
        _musicEnabled.value = true
        _statusMessage.value = "🎵 ${next.displayName} (${next.mood})"
    }

    fun updateDisplayName(name: String) {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(24)
        if (clean.length < 2) {
            _statusMessage.value = "El nombre debe tener al menos 2 caracteres."
            return
        }
        commitProfile(_profile.value.copy(displayName = clean))
        _statusMessage.value = "¡Nombre guardado: $clean!"
    }

    fun updateAvatarUri(uri: String) {
        commitProfile(_profile.value.copy(avatarUri = uri.take(500)))
        _statusMessage.value = if (uri.isBlank()) "Foto de perfil restablecida" else "¡Foto de perfil guardada!"
    }

    fun showErrorMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun updateAimAssist(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        commitProfile(_profile.value.copy(aimAssistStrength = clamped.toDouble()))
        activeSimulation.aimAssistStrength = clamped
    }

    fun updateAimSensitivity(value: Float) {
        commitProfile(_profile.value.copy(aimSensitivity = value.coerceIn(0.12f, 0.75f).toDouble()))
    }

    fun updateBotDifficulty(difficulty: BotDifficulty) {
        commitProfile(_profile.value.copy(botDifficulty = difficulty.name))
    }

    // =========================================================================
    // Loadout, Shop, Inventory, Battle Pass, Missions, Events, Mail, Codes
    // =========================================================================

    fun equipSkin(skinId: String) {
        val p = _profile.value
        if (skinId !in p.ownedSkinIds) return
        commitProfile(p.copy(equippedSkinId = SkinCatalog.byId(skinId).id))
        _statusMessage.value = "Skin equipada: ${SkinCatalog.byId(skinId).name}"
    }

    fun upgradeSkin(skinId: String) {
        val canonical = SkinCatalog.canonicalId(skinId)
        ProfileProgression.upgradeSkin(_profile.value, canonical)
            .onSuccess { updated ->
                val newLvl = updated.skinLevelOf(canonical)
                commitProfile(updated)
                _statusMessage.value = "¡${SkinCatalog.byId(canonical).name} subió a NV.$newLvl!"
            }
            .onFailure { _statusMessage.value = it.message ?: "No se pudo mejorar." }
    }

    fun equipWeapon(weaponId: String) {
        val p = _profile.value
        if (weaponId !in p.ownedWeaponIds) return
        commitProfile(p.copy(equippedWeaponId = EconomyCatalog.weaponById(weaponId).id))
        _statusMessage.value = "Arma equipada: ${EconomyCatalog.weaponById(weaponId).name}"
    }

    fun equipAccessory(accessoryId: String) {
        val p = _profile.value
        if (accessoryId !in p.ownedAccessoryIds) return
        commitProfile(p.copy(equippedAccessoryId = EconomyCatalog.accessoryById(accessoryId).id))
        _statusMessage.value = "Accesorio equipado: ${EconomyCatalog.accessoryById(accessoryId).name}"
    }

    fun equipEmote(emoteId: String) {
        val p = _profile.value
        if (emoteId !in p.ownedEmoteIds) return
        val emote = EconomyCatalog.emoteById(emoteId)
        val nextWheel = ProfileProgression.autoAssignEmoteToWheel(p.emoteWheelIds, emote.id)
        commitProfile(p.copy(equippedEmoteId = emote.id, emoteWheelIds = nextWheel))
        _statusMessage.value = "Emote equipado: ${emote.name}"
        triggerEmote(emote.id)
    }

    fun equipEmoteInWheel(slotIndex: Int, emoteId: String) {
        ProfileProgression.equipEmoteInWheel(_profile.value, slotIndex, emoteId)
            .onSuccess { updated ->
                val emoteName = if (emoteId.isBlank()) "Ranura vacía" else EconomyCatalog.emoteById(emoteId).name
                commitProfile(updated)
                _statusMessage.value = "Rueda #${slotIndex + 1}: $emoteName"
                if (emoteId.isNotBlank()) triggerEmote(emoteId)
            }
            .onFailure { _statusMessage.value = it.message ?: "No se pudo equipar en la rueda." }
    }

    fun triggerEmote(emoteId: String? = null) {
        val id = emoteId ?: _profile.value.equippedEmoteId
        val emote = EconomyCatalog.emoteById(id)
        _activeEmote.value = emote
        emoteClearJob?.cancel()
        emoteClearJob = viewModelScope.launch {
            delay(2800L)
            if (_activeEmote.value?.id == emote.id) {
                _activeEmote.value = null
            }
        }
    }

    fun sendAiCoachPrompt(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || _aiGenerating.value) return
        lastAiQuestion = question
        _aiError.value = null

        val userMsgId = aiNextMsgId++
        val botMsgId = aiNextMsgId++
        val historySummary = _aiMessages.value
            .takeLast(4)
            .joinToString("\n") { (if (it.isUser) "Jugador: " else "Coach: ") + it.text.take(180) }

        _aiMessages.value = _aiMessages.value +
            AiCoachMessage(id = userMsgId, isUser = true, text = question) +
            AiCoachMessage(id = botMsgId, isUser = false, text = "", isStreaming = true)
        _aiGenerating.value = true

        aiStreamJob?.cancel()
        aiStreamJob = viewModelScope.launch {
            try {
                aiCoach.streamAdvice(_profile.value, question, historySummary).collect { fullText ->
                    _aiMessages.value = _aiMessages.value.map { msg ->
                        if (msg.id == botMsgId) msg.copy(text = fullText, isStreaming = true) else msg
                    }
                }
                _aiMessages.value = _aiMessages.value.map { msg ->
                    if (msg.id == botMsgId) msg.copy(isStreaming = false) else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val friendly = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo conectar con Cyber Coach IA. Revisa tu conexión e inténtalo de nuevo."
                _aiError.value = friendly
                _aiMessages.value = _aiMessages.value.filterNot { it.id == botMsgId && it.text.isBlank() }
                    .map { msg -> if (msg.id == botMsgId) msg.copy(isStreaming = false) else msg }
            } finally {
                _aiGenerating.value = false
            }
        }
    }

    fun retryLastAiCoachPrompt() {
        val q = lastAiQuestion ?: return
        _aiError.value = null
        sendAiCoachPrompt(q)
    }

    fun clearAiCoachChat() {
        aiStreamJob?.cancel()
        _aiGenerating.value = false
        _aiError.value = null
        _aiMessages.value = emptyList()
    }

    fun purchaseItem(itemType: String, itemId: String, defaultCoins: Int, defaultDiamonds: Int, useDiamonds: Boolean) {
        val (coins, diamonds) = effectivePrice(itemId, defaultCoins, defaultDiamonds)
        ProfileProgression.buyWithCurrency(_profile.value, itemType, itemId, coins, diamonds, useDiamonds)
            .onSuccess { updated ->
                commitProfile(updated)
                _statusMessage.value = if (itemType == "emote") {
                    "¡Emote desbloqueado y añadido a tu rueda!"
                } else {
                    "¡Compra completada y equipada!"
                }
            }
            .onFailure { _statusMessage.value = it.message ?: "No se pudo completar la compra." }
    }

    fun purchaseBundle(bundle: BundleDefinition) {
        ProfileProgression.buyBundle(_profile.value, bundle)
            .onSuccess { updated ->
                commitProfile(updated)
                _statusMessage.value = "¡${bundle.name} desbloqueado!"
            }
            .onFailure { _statusMessage.value = it.message ?: "Diamantes insuficientes." }
    }

    fun unlockPremiumPass() {
        val p = _profile.value
        if (p.passPremium) return
        if (p.diamonds < ProfileProgression.PREMIUM_PASS_DIAMONDS) {
            _statusMessage.value = "Necesitas ${ProfileProgression.PREMIUM_PASS_DIAMONDS} diamantes."
            return
        }
        commitProfile(p.copy(diamonds = p.diamonds - ProfileProgression.PREMIUM_PASS_DIAMONDS, passPremium = true))
        _statusMessage.value = "¡Pase de Batalla Premium desbloqueado!"
    }

    fun buyPassTiers(count: Int) {
        val previousTier = _profile.value.passTier
        ProfileProgression.buyPassTiers(_profile.value, count)
            .onSuccess { updated ->
                val gained = (updated.passTier - previousTier).coerceAtLeast(1L)
                val tierWord = if (gained == 1L) "nivel" else "niveles"
                commitProfile(updated)
                _statusMessage.value = "¡Compraste +$gained $tierWord del pase! Ahora eres NV.${updated.passTier}."
            }
            .onFailure {
                _statusMessage.value = it.message ?: "No se pudieron comprar niveles del pase."
            }
    }

    fun claimPassTier(reward: PassTierReward, isPremiumTrack: Boolean) {
        ProfileProgression.claimPassReward(_profile.value, reward, isPremiumTrack)
            .onSuccess {
                commitProfile(it)
                _statusMessage.value = "Recompensa del Nivel ${reward.tier} reclamada"
            }
            .onFailure { _statusMessage.value = it.message }
    }

    fun claimMission(mission: MissionDefinition) {
        ProfileProgression.claimMission(_profile.value, mission)
            .onSuccess {
                commitProfile(it)
                _statusMessage.value = "Misión reclamada: +${mission.coinReward} monedas"
            }
            .onFailure { _statusMessage.value = it.message }
    }

    fun claimEvent(event: GameEventDefinition) {
        ProfileProgression.claimEvent(_profile.value, event)
            .onSuccess {
                commitProfile(it)
                _statusMessage.value = "Recompensa de evento recibida"
            }
            .onFailure { _statusMessage.value = it.message }
    }

    fun claimCreatorReward() {
        val p = _profile.value
        val badges = effectiveBadges()
        if (PlayerBadge.CREADOR !in badges && !isOwnerSession.value) {
            _statusMessage.value = "Requiere insignia de CREADOR."
            return
        }
        if (p.creatorRewardClaimed) {
            _statusMessage.value = "Ya reclamaste la recompensa de Creador."
            return
        }
        commitProfile(
            p.copy(
                coins = p.coins + 5000L,
                diamonds = p.diamonds + 350L,
                ownedSkinIds = (p.ownedSkinIds + "senpai_dark").distinct(),
                creatorRewardClaimed = true
            )
        )
        _statusMessage.value = "¡Bono de Creador reclamado: Senpai Dark + 350 diamantes!"
    }

    fun claimMail(mail: MailMessageDoc) {
        if (mail.claimed) return
        val nextProfile = ProfileProgression.applyMailReward(_profile.value, mail)
        commitProfile(nextProfile)
        val updatedMail = _mailList.value.map { if (it.id == mail.id) it.copy(claimed = true) else it }
        _mailList.value = updatedMail
        localStore?.saveMail(currentUserId, updatedMail)
        if (!isGuestMode && economyRepository != null && mail.id.isNotBlank()) {
            viewModelScope.launch { economyRepository.claimMailMessage(mail.id) }
        }
        _statusMessage.value = "¡Recompensa del correo reclamada!"
    }

    fun redeemCode(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.length < 3) {
            _statusMessage.value = "Ingresa un código válido."
            return
        }
        val p = _profile.value
        if (code in p.redeemedCodes) {
            _statusMessage.value = "Ya canjeaste este código."
            return
        }
        val localCode = _redeemCodes.value.firstOrNull { it.code.equals(code, ignoreCase = true) && it.active }
        if (localCode != null) {
            if (!CodeAudience.canUse(localCode.audience, effectiveBadges(), isOwnerSession.value)) {
                _statusMessage.value = "Código exclusivo para rango ${CodeAudience.requiredLabel(localCode.audience)}."
                return
            }
            val next = p.copy(
                coins = p.coins + localCode.coins,
                diamonds = p.diamonds + localCode.diamonds,
                ownedSkinIds = if (localCode.skinId.isNotBlank()) (p.ownedSkinIds + localCode.skinId).distinct() else p.ownedSkinIds,
                redeemedCodes = (p.redeemedCodes + code).distinct()
            )
            commitProfile(next)
            _statusMessage.value = "¡Código $code canjeado!"
            if (!isGuestMode && economyRepository != null) {
                viewModelScope.launch { economyRepository.redeemCode(code) }
            }
            return
        }
        if (!isGuestMode && economyRepository != null) {
            viewModelScope.launch {
                economyRepository.redeemCode(code)
                    .onSuccess { doc ->
                        if (!CodeAudience.canUse(doc.audience, effectiveBadges(), isOwnerSession.value)) {
                            _statusMessage.value = "Código exclusivo para rango ${CodeAudience.requiredLabel(doc.audience)}."
                            return@onSuccess
                        }
                        val next = _profile.value.copy(
                            coins = _profile.value.coins + doc.coins,
                            diamonds = _profile.value.diamonds + doc.diamonds,
                            ownedSkinIds = if (doc.skinId.isNotBlank()) (_profile.value.ownedSkinIds + doc.skinId).distinct() else _profile.value.ownedSkinIds,
                            redeemedCodes = (_profile.value.redeemedCodes + code).distinct()
                        )
                        commitProfile(next)
                        _statusMessage.value = "¡Código $code canjeado!"
                    }
                    .onFailure { _statusMessage.value = it.message ?: "Código inválido." }
            }
        } else {
            _statusMessage.value = "Código no válido."
        }
    }

    // =========================================================================
    // Verified & Protected Owner Admin Panel Actions
    // =========================================================================

    fun refreshOwnerDirectory() {
        if (!isOwnerSession.value) return
        val eco = economyRepository ?: return
        viewModelScope.launch {
            eco.listAllProfilesForOwner()
                .onSuccess { _ownerUsers.value = it }
                .onFailure { _statusMessage.value = it.message }
            eco.listOwnerAllowlist()
                .onSuccess { _ownerAllowlist.value = it }
        }
    }

    fun ownerGrantOwner(targetUid: String) {
        if (!isOwnerSession.value) return
        val cleanUid = targetUid.trim().ifBlank { currentUserId }
        val eco = economyRepository ?: return
        viewModelScope.launch {
            eco.ownerGrantOwnerByUid(cleanUid)
                .onSuccess {
                    if (cleanUid == currentUserId) {
                        val next = _profile.value.copy(
                            badges = OwnerPolicy.mergePermanentOwnerBadges(_profile.value.badges),
                            banned = false
                        )
                        _profile.value = next.sanitized()
                        localStore?.saveProfile(currentUserId, _profile.value)
                    }
                    refreshOwnerDirectory()
                    _statusMessage.value = "Owner protegido asignado a $cleanUid"
                }
                .onFailure { _statusMessage.value = it.message ?: "No se pudo otorgar Owner." }
        }
    }

    fun ownerAddOwnerEmail(rawEmail: String) {
        if (!isOwnerSession.value) return
        val clean = OwnerPolicy.normalizeEmail(rawEmail)
        if (!OwnerPolicy.isValidEmailFormat(clean)) {
            _statusMessage.value = "Ingresa un correo válido (ej. usuario@gmail.com)."
            return
        }
        val eco = economyRepository ?: return
        viewModelScope.launch {
            eco.ownerAddAllowlistEmail(clean)
                .onSuccess {
                    refreshOwnerDirectory()
                    _statusMessage.value = "Correo $clean autorizado como Owner protegido"
                }
                .onFailure { _statusMessage.value = it.message ?: "No se pudo autorizar el correo." }
        }
    }

    fun ownerRemoveOwnerEmail(rawEmail: String) {
        if (!isOwnerSession.value) return
        val clean = OwnerPolicy.normalizeEmail(rawEmail)
        if (clean in OwnerPolicy.PROTECTED_OWNER_EMAILS) {
            _statusMessage.value = "Este correo Owner principal es permanente y no se puede quitar."
            return
        }
        if (!isProtectedOwnerSession) {
            _statusMessage.value = "Solo los correos Owner principales pueden quitar otros correos."
            return
        }
        val eco = economyRepository ?: return
        viewModelScope.launch {
            eco.ownerRemoveAllowlistEmail(clean)
                .onSuccess {
                    refreshOwnerDirectory()
                    _statusMessage.value = "Correo eliminado de la lista."
                }
                .onFailure { _statusMessage.value = it.message ?: "No se pudo quitar el correo." }
        }
    }

    fun ownerGiftCurrency(targetUid: String, addCoins: Long, addDiamonds: Long) {
        if (!isOwnerSession.value) return
        val cleanUid = targetUid.ifBlank { currentUserId }
        if (cleanUid == currentUserId) {
            commitProfile(_profile.value.copy(coins = _profile.value.coins + addCoins, diamonds = _profile.value.diamonds + addDiamonds))
        }
        val eco = economyRepository
        if (eco != null) {
            viewModelScope.launch {
                eco.ownerGiftCurrency(cleanUid, addCoins, addDiamonds)
                    .onSuccess { refreshOwnerDirectory() }
            }
        }
        _statusMessage.value = "Regalo enviado: +$addCoins monedas / +$addDiamonds diamantes"
    }

    fun ownerSendGiftMail(targetUid: String, title: String, coins: Long, diamonds: Long, skinId: String) {
        if (!isOwnerSession.value) return
        val cleanUid = targetUid.ifBlank { currentUserId }
        val newMail = MailMessageDoc(
            id = "gift_${System.currentTimeMillis()}",
            title = title.ifBlank { "Regalo del Owner" },
            body = "Obsequio exclusivo entregado desde el Panel Owner.",
            senderName = "OWNER • CYBERCLUB",
            coins = coins.coerceAtLeast(0L),
            diamonds = diamonds.coerceAtLeast(0L),
            skinId = skinId
        )
        if (cleanUid == currentUserId) {
            val next = listOf(newMail) + _mailList.value
            _mailList.value = next
            localStore?.saveMail(currentUserId, next)
        }
        val eco = economyRepository
        if (eco != null) {
            viewModelScope.launch {
                eco.ownerSendMail(cleanUid, newMail.title, newMail.body, coins, diamonds, skinId)
            }
        }
        _statusMessage.value = "Correo con recompensa enviado."
    }

    fun ownerCreateRedeemCode(
        code: String,
        coins: Long,
        diamonds: Long,
        skinId: String,
        maxUses: Long,
        audience: String = CodeAudience.TODOS
    ) {
        if (!isOwnerSession.value) return
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(24)
        if (clean.length < 3) {
            _statusMessage.value = "Código mínimo 3 caracteres."
            return
        }
        val cleanAudience = CodeAudience.normalize(audience)
        val doc = RedeemCodeDoc(
            id = clean,
            code = clean,
            description = "Código $cleanAudience • Owner",
            coins = coins,
            diamonds = diamonds,
            skinId = skinId,
            audience = cleanAudience,
            maxUses = maxUses.coerceAtLeast(1L),
            active = true
        )
        _redeemCodes.value = listOf(doc) + _redeemCodes.value.filterNot { it.code.equals(clean, ignoreCase = true) }
        economyRepository?.let { eco ->
            viewModelScope.launch {
                eco.ownerUpsertRedeemCode(clean, doc.description, coins, diamonds, skinId, maxUses, cleanAudience)
            }
        }
        _statusMessage.value = "Código $clean ($cleanAudience) activado."
    }

    fun ownerUpsertEvent(title: String, description: String, coins: Int, diamonds: Int, skinId: String) {
        if (!isOwnerSession.value || title.isBlank()) return
        val id = "evt_${System.currentTimeMillis()}"
        val evt = GameEventDefinition(id, title.trim(), description.trim(), "NUEVO", coins, diamonds, skinId.ifBlank { null }, true)
        _eventsList.value = listOf(evt) + _eventsList.value
        economyRepository?.let { eco ->
            viewModelScope.launch { eco.ownerUpsertEvent(id, title, description, "NUEVO", coins.toLong(), diamonds.toLong(), skinId, true) }
        }
        _statusMessage.value = "Evento publicado."
    }

    fun ownerSetPriceOverride(itemId: String, coinPrice: Int, diamondPrice: Int) {
        if (!isOwnerSession.value || itemId.isBlank()) return
        val next = _priceOverrides.value + (itemId to Pair(coinPrice.coerceAtLeast(0), diamondPrice.coerceAtLeast(0)))
        _priceOverrides.value = next
        localStore?.savePriceOverrides(next)
        economyRepository?.let { eco ->
            viewModelScope.launch { eco.ownerSetPriceOverride(itemId, coinPrice.toLong(), diamondPrice.toLong()) }
        }
        _statusMessage.value = "Precio actualizado para $itemId"
    }

    fun ownerBoostPassTier(targetUid: String, targetTier: Int) {
        if (!isOwnerSession.value) return
        val clamped = targetTier.coerceIn(1, 20)
        val cleanUid = targetUid.ifBlank { currentUserId }
        if (cleanUid == currentUserId) {
            commitProfile(_profile.value.copy(passTier = clamped.toLong()))
        }
        economyRepository?.let { eco ->
            viewModelScope.launch {
                eco.ownerBoostPassTier(cleanUid, clamped.toLong()).onSuccess { refreshOwnerDirectory() }
            }
        }
        _statusMessage.value = "Pase adelantado al nivel $clamped"
    }

    fun ownerToggleBadge(targetUid: String, badge: PlayerBadge) {
        if (!isOwnerSession.value) return
        val cleanUid = targetUid.ifBlank { currentUserId }
        if (badge == PlayerBadge.OWNER) {
            ownerGrantOwner(cleanUid)
            return
        }
        val targetProfile = if (cleanUid == currentUserId) _profile.value else _ownerUsers.value.firstOrNull { it.userId == cleanUid } ?: return
        val toggled = if (badge.name in targetProfile.badges) targetProfile.badges - badge.name else targetProfile.badges + badge.name
        val nextBadges = if (OwnerPolicy.isProtectedOwnerAccount(targetProfile.email, targetProfile.badges)) {
            OwnerPolicy.mergePermanentOwnerBadges(toggled)
        } else {
            toggled
        }
        if (cleanUid == currentUserId) {
            val updated = _profile.value.copy(badges = nextBadges).sanitized()
            _profile.value = updated
            localStore?.saveProfile(currentUserId, updated)
        }
        economyRepository?.let { eco ->
            viewModelScope.launch {
                eco.ownerUpdateBadges(cleanUid, nextBadges)
                    .onSuccess { refreshOwnerDirectory() }
                    .onFailure { _statusMessage.value = it.message }
            }
        }
        _statusMessage.value = "Insignia ${badge.label} actualizada"
    }

    fun ownerToggleBan(targetUid: String) {
        if (!isOwnerSession.value || targetUid == currentUserId) return
        val target = _ownerUsers.value.firstOrNull { it.userId == targetUid } ?: return
        if (OwnerPolicy.isProtectedOwnerAccount(target.email, target.badges)) {
            _statusMessage.value = "No se puede suspender a una cuenta Owner protegida."
            return
        }
        val nextBan = !target.banned
        economyRepository?.let { eco ->
            viewModelScope.launch {
                eco.ownerSetBanned(targetUid, nextBan)
                    .onSuccess { refreshOwnerDirectory() }
                    .onFailure { _statusMessage.value = it.message }
            }
        }
        _statusMessage.value = if (nextBan) "Usuario suspendido" else "Usuario rehabilitado"
    }

    // =========================================================================
    // Combat Controls & Simulation
    // =========================================================================

    fun updateMovement(right: Float, forward: Float) {
        inputState = inputState.copy(moveRight = right.coerceIn(-1f, 1f), moveForward = forward.coerceIn(-1f, 1f))
    }

    fun setFireHeld(held: Boolean) { inputState = inputState.copy(fireHeld = held) }

    fun addAimDelta(deltaYawDeg: Float) {
        if (deltaYawDeg.isFinite()) {
            pendingYawDeltaDeg = (pendingYawDeltaDeg + deltaYawDeg).coerceIn(-45f, 45f)
        }
    }

    fun triggerDash() { pendingDash = true }
    fun triggerReload() { pendingReload = true }
    fun triggerAbility() { pendingAbility = true }

    fun setPaused(paused: Boolean) {
        activeSimulation.setPaused(paused)
        _renderSnapshot.value = activeSimulation.snapshot()
    }

    fun onHostLifecyclePause() {
        if (_destination.value is AppDestination.Arena && activeSimulation.isBotMatch) {
            setPaused(true)
        }
        inputState = ArenaInputState()
    }

    private fun createSimulation(isBot: Boolean, isHost: Boolean, oppId: String, oppName: String, theme: ArenaTheme = _selectedTheme.value, maxRounds: Int = _selectedMaxRounds.value): GameSimulation {
        val p = _profile.value
        val rivalSkin = SkinCatalog.all.filter { it.id != p.equippedSkinId }.random().id
        return GameSimulation(
            isBotMatch = isBot,
            isHost = isHost,
            theme = theme,
            maxRounds = maxRounds,
            localId = currentUserId,
            localName = p.displayName,
            opponentId = oppId,
            opponentName = oppName,
            localSkinId = p.equippedSkinId,
            localWeaponId = p.equippedWeaponId,
            localAccessoryId = p.equippedAccessoryId,
            localSkinLevel = p.skinLevelOf(p.equippedSkinId),
            localBadges = effectiveBadges().map { it.name },
            opponentSkinId = rivalSkin,
            botDifficulty = p.parsedBotDifficulty(),
            aimAssistStrength = p.aimAssistStrength.toFloat()
        )
    }

    fun startBotDuel() {
        stopOnlineListeners()
        activeRoom = null
        activeIsDuoLite = false
        activeIsMatchmaking = false
        matchOutcomeRecorded = false
        activeSimulation = createSimulation(isBot = true, isHost = true, oppId = "cyber_bot", oppName = "SHADOW-X")
        _renderSnapshot.value = activeSimulation.snapshot()
        _destination.value = AppDestination.Arena(isBotMatch = true, duelId = null)
        startSimulationLoop(duelId = null)
    }

    fun rematchBotDuel() {
        matchOutcomeRecorded = false
        activeSimulation.resetMatch()
        activeSimulation.setPaused(false)
        _renderSnapshot.value = activeSimulation.snapshot()
    }

    fun createDuoLiteRoom(customTeamCode: String = "") {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para crear equipos Dúo Lite online."
            return
        }
        val cleanCustom = customTeamCode.trim()
        if (cleanCustom.isNotEmpty() && !TeamCodeUtils.isValid(cleanCustom)) {
            _statusMessage.value = "El código de equipo debe tener 6 letras o números."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repo.createDuel(
                displayName = _profile.value.displayName,
                theme = _selectedTheme.value,
                maxRounds = 3,
                customCode = cleanCustom.ifBlank { null }
            )
            _isBusy.value = false
            result.onSuccess { room ->
                activeRoom = room
                activeIsDuoLite = true
                _destination.value = AppDestination.WaitingRoom(
                    duelId = room.id,
                    code = room.code,
                    theme = room.parsedTheme(),
                    maxRounds = room.safeMaxRounds(),
                    isDuoLite = true
                )
                observeOnlineDuelRoom(room.id)
            }.onFailure { _statusMessage.value = it.message ?: "No se pudo crear el equipo." }
        }
    }

    fun joinDuoLiteByCode(rawCode: String) {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para unirte a un equipo Dúo Lite."
            return
        }
        if (!TeamCodeUtils.isValid(rawCode)) {
            _statusMessage.value = "Ingresa un código de equipo válido de 6 caracteres."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repo.joinDuelByCode(TeamCodeUtils.normalize(rawCode), _profile.value.displayName)
            _isBusy.value = false
            result.onSuccess { room ->
                activeIsDuoLite = true
                enterOnlineArena(room, isDuoLite = true)
            }.onFailure { _statusMessage.value = it.message ?: "Código de equipo no encontrado." }
        }
    }

    fun startRandomMatchmaking() {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para buscar rivales aleatorios online."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        _statusMessage.value = "Buscando rival aleatorio..."
        viewModelScope.launch {
            val result = repo.findOrCreateRandomMatch(
                displayName = _profile.value.displayName,
                theme = _selectedTheme.value,
                maxRounds = _selectedMaxRounds.value
            )
            _isBusy.value = false
            result.onSuccess { match ->
                if (match.joinedExisting) {
                    activeIsDuoLite = false
                    activeIsMatchmaking = false
                    _statusMessage.value = "¡Rival encontrado! Entrando a la arena..."
                    enterOnlineArena(match.room, isDuoLite = false)
                } else {
                    activeRoom = match.room
                    activeIsDuoLite = false
                    activeIsMatchmaking = true
                    _statusMessage.value = "Esperando rival aleatorio en línea..."
                    _destination.value = AppDestination.WaitingRoom(
                        duelId = match.room.id,
                        code = match.room.code,
                        theme = match.room.parsedTheme(),
                        maxRounds = match.room.safeMaxRounds(),
                        isDuoLite = false,
                        isMatchmaking = true
                    )
                    observeOnlineDuelRoom(match.room.id)
                }
            }.onFailure {
                _statusMessage.value = it.message ?: "No se pudo emparejar en este momento."
            }
        }
    }

    fun startDuoLiteRandomMatch() {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para emparejamiento aleatorio en Dúo Lite."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        _statusMessage.value = "Buscando pareja Dúo Lite..."
        viewModelScope.launch {
            val result = repo.findOrCreateRandomMatch(
                displayName = _profile.value.displayName,
                theme = _selectedTheme.value,
                maxRounds = 3
            )
            _isBusy.value = false
            result.onSuccess { match ->
                if (match.joinedExisting) {
                    activeIsDuoLite = true
                    activeIsMatchmaking = false
                    _statusMessage.value = "¡Pareja encontrada! Entrando en Dúo Lite..."
                    enterOnlineArena(match.room, isDuoLite = true)
                } else {
                    activeRoom = match.room
                    activeIsDuoLite = true
                    activeIsMatchmaking = true
                    _statusMessage.value = "Esperando compañero aleatorio en Dúo Lite..."
                    _destination.value = AppDestination.WaitingRoom(
                        duelId = match.room.id,
                        code = match.room.code,
                        theme = match.room.parsedTheme(),
                        maxRounds = match.room.safeMaxRounds(),
                        isDuoLite = true,
                        isMatchmaking = true
                    )
                    observeOnlineDuelRoom(match.room.id)
                }
            }.onFailure {
                _statusMessage.value = it.message ?: "No se pudo emparejar en Dúo Lite."
            }
        }
    }

    fun switchWaitingToBotDuel() {
        val dest = _destination.value
        val repo = repository
        stopOnlineListeners()
        if (!isGuestMode && repo != null && dest is AppDestination.WaitingRoom) {
            viewModelScope.launch { repo.forfeitOrLeaveDuel(dest.duelId, true, "") }
        }
        startBotDuel()
    }

    fun createOnlineDuel() {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para crear salas PvP online."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repo.createDuel(_profile.value.displayName, _selectedTheme.value, _selectedMaxRounds.value)
            _isBusy.value = false
            result.onSuccess { room ->
                activeRoom = room
                activeIsDuoLite = false
                activeIsMatchmaking = false
                _destination.value = AppDestination.WaitingRoom(room.id, room.code, room.parsedTheme(), room.safeMaxRounds(), isDuoLite = false, isMatchmaking = false)
                observeOnlineDuelRoom(room.id)
            }.onFailure { _statusMessage.value = it.message ?: "No se pudo crear la sala." }
        }
    }

    fun joinOnlineDuel(duelId: String) {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para unirte a salas PvP."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repo.joinDuelById(duelId, _profile.value.displayName)
            _isBusy.value = false
            result.onSuccess { enterOnlineArena(it) }.onFailure { _statusMessage.value = it.message ?: "No se pudo unir." }
        }
    }

    fun joinOnlineDuelByCode(code: String) {
        val repo = repository
        if (isGuestMode || repo == null) {
            _statusMessage.value = "Conecta Google para unirte por código."
            return
        }
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repo.joinDuelByCode(code, _profile.value.displayName)
            _isBusy.value = false
            result.onSuccess { enterOnlineArena(it) }.onFailure { _statusMessage.value = it.message ?: "Código no encontrado." }
        }
    }

    private fun observeOnlineDuelRoom(duelId: String) {
        val repo = repository ?: return
        roomListenerJob?.cancel()
        roomListenerJob = viewModelScope.launch {
            repo.observeDuel(duelId)
                .catch { error ->
                    val fs = unwrapFirestoreError(error)
                    if (fs == null && error is CancellationException) throw error
                    _statusMessage.value = (fs ?: error).message ?: "Error de sincronización."
                }
                .collect { room ->
                    if (room == null) {
                        if (_destination.value is AppDestination.WaitingRoom) _destination.value = AppDestination.Lobby
                        return@collect
                    }
                    activeRoom = room
                    if (_destination.value is AppDestination.WaitingRoom && room.status == "playing" && room.guestId.isNotBlank()) {
                        enterOnlineArena(room, isDuoLite = activeIsDuoLite)
                    } else if (_destination.value is AppDestination.Arena && !activeSimulation.isBotMatch) {
                        activeSimulation.syncRemoteRoom(room.parsedPhase(), room.safeRoundNumber(), room.safeHostScore(), room.safeGuestScore(), room.roundEndsAtMs, System.currentTimeMillis(), room.winnerId)
                    }
                }
        }
    }

    private fun enterOnlineArena(room: DuelRoomDoc, isDuoLite: Boolean = false) {
        activeRoom = room
        activeIsDuoLite = isDuoLite
        matchOutcomeRecorded = false
        val isHost = room.hostId == currentUserId
        activeSimulation = createSimulation(
            isBot = false,
            isHost = isHost,
            oppId = if (isHost) room.guestId else room.hostId,
            oppName = if (isHost) room.guestName.ifBlank { "Compañero" } else room.hostName.ifBlank { "Líder" },
            theme = room.parsedTheme(),
            maxRounds = room.safeMaxRounds()
        )
        activeSimulation.syncRemoteRoom(room.parsedPhase(), room.safeRoundNumber(), room.safeHostScore(), room.safeGuestScore(), room.roundEndsAtMs, System.currentTimeMillis(), room.winnerId)
        _renderSnapshot.value = activeSimulation.snapshot()
        _destination.value = AppDestination.Arena(
            isBotMatch = false,
            duelId = room.id,
            isDuoLite = isDuoLite,
            teamCode = if (isDuoLite) room.code else null
        )
        observeOnlineDuelRoom(room.id)
        observeOnlinePlayers(room.id)
        startSimulationLoop(duelId = room.id)
        startTelemetrySync(duelId = room.id, isDuoLite = isDuoLite)
    }

    private fun observeOnlinePlayers(duelId: String) {
        val repo = repository ?: return
        playersListenerJob?.cancel()
        playersListenerJob = viewModelScope.launch {
            repo.observeDuelPlayers(duelId)
                .catch { error ->
                    val fs = unwrapFirestoreError(error)
                    if (fs == null && error is CancellationException) throw error
                    Log.w(TAG, "Telemetry error", fs ?: error)
                }
                .collect { players: List<PlayerCombatDoc> ->
                    val remote = players.firstOrNull { it.userId != currentUserId && it.userId.isNotBlank() } ?: return@collect
                    lastRemoteHeartbeatMs = System.currentTimeMillis()
                    _connectionStatus.value = ConnectionStatus.CONNECTED
                    activeSimulation.applyRemoteOpponentState(
                        remote.displayName, remote.posX.toFloat(), remote.posZ.toFloat(), remote.yawDeg.toFloat(),
                        remote.hp.toInt(), remote.shield.toInt(), remote.ammo.toInt(), remote.seq,
                        remote.lastShotAtMs, remote.lastHitAtMs, remote.lastDamage.toInt(),
                        remote.shotsFired.toInt(), remote.shotsHit.toInt()
                    )
                }
        }
    }

    private fun startSimulationLoop(duelId: String?) {
        simLoopJob?.cancel()
        simLoopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            var lastPhase = DuelPhase.COUNTDOWN
            var lastRound = 1
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, ArenaConfig.MAX_DELTA_SEC)
                lastNs = nowNs

                val yawDelta = pendingYawDeltaDeg; pendingYawDeltaDeg = 0f
                val dash = pendingDash; pendingDash = false
                val reload = pendingReload; pendingReload = false
                val ability = pendingAbility; pendingAbility = false

                val cur = inputState
                activeSimulation.step(
                    rawDtSec = dt,
                    input = PlayerInputFrame(cur.moveRight, cur.moveForward, yawDelta, cur.fireHeld, dash, reload, ability)
                )

                val snap = activeSimulation.snapshot()
                _renderSnapshot.value = snap
                val events = activeSimulation.drainEvents()
                if (events.isNotEmpty()) _feedbackEvent.value = events.last()

                if (!activeSimulation.isBotMatch && duelId != null) {
                    val lastBeat = lastRemoteHeartbeatMs
                    val nextStatus = when {
                        lastBeat == 0L -> ConnectionStatus.CONNECTING
                        System.currentTimeMillis() - lastBeat <= 3_500L -> ConnectionStatus.CONNECTED
                        else -> ConnectionStatus.DISCONNECTED
                    }
                    if (_connectionStatus.value != nextStatus) {
                        _connectionStatus.value = nextStatus
                    }
                }

                val room = activeRoom
                val repo = repository
                if (!isGuestMode && repo != null && duelId != null && room != null && room.hostId == currentUserId) {
                    if (snap.phase != lastPhase || snap.roundNumber != lastRound) {
                        lastPhase = snap.phase
                        lastRound = snap.roundNumber
                        val statusStr = when (snap.phase) {
                            DuelPhase.ACTIVE -> "playing"
                            DuelPhase.ROUND_END -> "round_end"
                            DuelPhase.FINISHED -> "finished"
                            else -> "playing"
                        }
                        val deadline = if (snap.phase == DuelPhase.ACTIVE) System.currentTimeMillis() + (snap.timerSec * 1000f).toLong() else 0L
                        val winnerId = if (snap.phase == DuelPhase.FINISHED) when {
                            snap.localScore > snap.opponentScore -> currentUserId
                            snap.opponentScore > snap.localScore -> room.guestId.ifBlank { "draw" }
                            else -> "draw"
                        } else ""
                        launch { repo.updateDuelRoundState(duelId, statusStr, snap.roundNumber, snap.localScore, snap.opponentScore, deadline, winnerId) }
                    }
                }

                if (snap.phase == DuelPhase.FINISHED && !matchOutcomeRecorded) {
                    matchOutcomeRecorded = true
                    val won = snap.localScore > snap.opponentScore
                    val draw = snap.localScore == snap.opponentScore
                    commitProfile(
                        ProfileProgression.recordMatchEnd(
                            _profile.value, won, draw,
                            snap.local.shotsHit, snap.local.shotsFired,
                            snap.local.eliminations, snap.local.abilitiesUsed, snap.local.dashesUsed
                        )
                    )
                    if (!isGuestMode && repo != null) {
                        launch { repo.recordMatchOutcome(won, draw, snap.local.shotsHit, snap.local.shotsFired) }
                    }
                }

                delay(16L)
            }
        }
    }

    private fun startTelemetrySync(duelId: String, isDuoLite: Boolean = false) {
        val repo = repository ?: return
        syncPushJob?.cancel()
        val intervalMs = DuoLiteSyncFilter.intervalMs(isDuoLite)
        syncPushJob = viewModelScope.launch {
            var lastPushedSeq = -1L
            var lastSample: SyncSample? = null
            while (isActive) {
                val snap = activeSimulation.snapshot()
                val room = activeRoom
                if (room != null && snap.phase != DuelPhase.FINISHED) {
                    val sample = SyncSample(
                        posX = snap.local.posX,
                        posZ = snap.local.posZ,
                        yawDeg = snap.local.yawDeg,
                        hp = snap.local.hp,
                        shield = snap.local.shield,
                        ammo = snap.local.ammo,
                        shotsFired = snap.local.shotsFired,
                        shotsHit = snap.local.shotsHit,
                        timestampMs = System.currentTimeMillis()
                    )
                    if (DuoLiteSyncFilter.shouldPush(lastSample, sample, isDuoLite)) {
                        lastSample = sample
                        val members = room.memberUids.ifEmpty { listOf(currentUserId) }
                        val localWithSeq = snap.local.copy(seq = maxOf(snap.local.seq, lastPushedSeq + 1L))
                        lastPushedSeq = localWithSeq.seq
                        repo.pushPlayerState(duelId, members, localWithSeq)
                    }
                }
                delay(intervalMs)
            }
        }
    }

    fun exitToLobby() {
        val dest = _destination.value
        val room = activeRoom
        val repo = repository
        simLoopJob?.cancel()
        stopOnlineListeners()
        inputState = ArenaInputState()

        if (!isGuestMode && repo != null) {
            if (dest is AppDestination.WaitingRoom) {
                viewModelScope.launch { repo.forfeitOrLeaveDuel(dest.duelId, true, "") }
            } else if (dest is AppDestination.Arena && !dest.isBotMatch && dest.duelId != null && room != null && room.status != "finished") {
                val oppId = if (room.hostId == currentUserId) room.guestId else room.hostId
                viewModelScope.launch { repo.forfeitOrLeaveDuel(dest.duelId, false, oppId) }
            }
        }
        activeRoom = null
        activeIsDuoLite = false
        activeIsMatchmaking = false
        lastRemoteHeartbeatMs = 0L
        _connectionStatus.value = ConnectionStatus.CONNECTING
        _destination.value = AppDestination.Lobby
    }

    private fun stopOnlineListeners() {
        roomListenerJob?.cancel()
        playersListenerJob?.cancel()
        syncPushJob?.cancel()
        roomListenerJob = null
        playersListenerJob = null
        syncPushJob = null
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()

    override fun onCleared() {
        super.onCleared()
        simLoopJob?.cancel()
        stopOnlineListeners()
    }

    private companion object {
        const val TAG = "CyberDuelVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
