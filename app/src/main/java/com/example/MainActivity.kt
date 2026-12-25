package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DuelRepository
import com.example.data.EconomyRepository
import com.example.data.LocalProfileStore
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutUser
import com.example.render.CyberArenaView
import com.example.ui.AiCoachScreen
import com.example.ui.AppDestination
import com.example.ui.AuthScreen
import com.example.ui.BattlePassScreen
import com.example.ui.CharactersScreen
import com.example.ui.CyberDuelViewModel
import com.example.ui.DuelHudOverlay
import com.example.ui.EventsScreen
import com.example.ui.FeedbackEffects
import com.example.ui.InventoryScreen
import com.example.ui.LobbyMusicPlayer
import com.example.ui.LobbyScreen
import com.example.ui.MailScreen
import com.example.ui.MissionsScreen
import com.example.ui.OwnerPanelScreen
import com.example.ui.ProfileScreen
import com.example.ui.RankingScreen
import com.example.ui.ShopScreen
import com.example.ui.WaitingRoomScreen
import com.example.ui.theme.CyberclubDuelTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before any UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            CyberclubDuelTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestSession by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) isGuestSession = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "CyberPlayer"
            key(uid) {
                AuthenticatedAppShell(
                    currentUserId = uid,
                    initialDisplayName = displayName,
                    isGuestMode = false,
                    authEmail = user.email,
                    isEmailVerified = user.isEmailVerified,
                    onConnectGoogle = {},
                    onExitGuestToAuth = {}
                )
            }
        }
        isGuestSession -> {
            key("guest_local") {
                AuthenticatedAppShell(
                    currentUserId = "guest_local",
                    initialDisplayName = "Invitado",
                    isGuestMode = true,
                    authEmail = null,
                    isEmailVerified = false,
                    onConnectGoogle = {
                        isGuestSession = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onExitGuestToAuth = { isGuestSession = false }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestSession = false
                    currentUser = Firebase.auth.currentUser
                },
                onPlayAsGuest = { isGuestSession = true }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    initialDisplayName: String,
    isGuestMode: Boolean,
    authEmail: String?,
    isEmailVerified: Boolean,
    onConnectGoogle: () -> Unit,
    onExitGuestToAuth: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CyberDuelViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val localStore = LocalProfileStore(app)
                val (duelRepo, ecoRepo) = if (isGuestMode) {
                    null to null
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    DuelRepository(db) to EconomyRepository(db)
                }
                CyberDuelViewModel(
                    repository = duelRepo,
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    isGuestMode = isGuestMode,
                    economyRepository = ecoRepo,
                    localStore = localStore,
                    authEmail = authEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val feedback = remember(context) { FeedbackEffects(context) }
    val lobbyMusic = remember { LobbyMusicPlayer() }
    var isAppResumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(feedback, lobbyMusic) {
        onDispose {
            lobbyMusic.release()
            feedback.release()
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isAppResumed = true
                Lifecycle.Event.ON_PAUSE -> {
                    isAppResumed = false
                    viewModel.onHostLifecyclePause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val mailList by viewModel.mailList.collectAsStateWithLifecycle()
    val eventsList by viewModel.eventsList.collectAsStateWithLifecycle()
    val redeemCodes by viewModel.redeemCodes.collectAsStateWithLifecycle()
    val ownerUsers by viewModel.ownerUsers.collectAsStateWithLifecycle()
    val ownerAllowlist by viewModel.ownerAllowlist.collectAsStateWithLifecycle()
    val isOwnerSession by viewModel.isOwnerSession.collectAsStateWithLifecycle()
    val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
    val selectedMaxRounds by viewModel.selectedMaxRounds.collectAsStateWithLifecycle()
    val openDuels by viewModel.openDuels.collectAsStateWithLifecycle()
    val userStats by viewModel.userStats.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snapshot by viewModel.renderSnapshot.collectAsStateWithLifecycle()
    val feedbackEvent by viewModel.feedbackEvent.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val musicEnabled by viewModel.musicEnabled.collectAsStateWithLifecycle()
    val currentMusicTrack by viewModel.currentMusicTrack.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val hudLayout by viewModel.hudLayout.collectAsStateWithLifecycle()
    val activeEmote by viewModel.activeEmote.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiGenerating by viewModel.aiGenerating.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val monthlyRankings by viewModel.monthlyRankings.collectAsStateWithLifecycle()

    val badges = remember(profile.badges, isOwnerSession) { viewModel.effectiveBadges() }
    val unreadMail = remember(mailList) { mailList.count { !it.claimed } }
    var isLinkingGoogle by remember { mutableStateOf(false) }

    val linkGuestToGoogle: () -> Unit = {
        if (isGuestMode && !isLinkingGoogle) {
            isLinkingGoogle = true
            LocalProfileStore(context).savePendingGuestMigration(viewModel.profile.value)
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLinkingGoogle = false
                    onConnectGoogle()
                },
                onAuthError = { msg ->
                    isLinkingGoogle = false
                    viewModel.showErrorMessage(msg)
                },
                onAuthCancelled = {
                    isLinkingGoogle = false
                    viewModel.showErrorMessage("Vinculación cancelada. Sigues en modo Invitado.")
                },
                scope = scope
            )
        }
    }

    LaunchedEffect(isAppResumed, destination, musicEnabled, soundEnabled, currentMusicTrack) {
        val inLobbyOrMeta = destination !is AppDestination.Arena
        lobbyMusic.setPlaybackState(
            shouldPlay = isAppResumed && inLobbyOrMeta && musicEnabled && soundEnabled,
            track = currentMusicTrack
        )
    }

    LaunchedEffect(feedbackEvent?.id) {
        val ev = feedbackEvent ?: return@LaunchedEffect
        feedback.dispatch(ev.type, soundEnabled, hapticsEnabled)
    }

    val goBackToLobby: () -> Unit = { viewModel.navigateTo(AppDestination.Lobby) }

    when (val dest = destination) {
        is AppDestination.Lobby -> LobbyScreen(
            profile = profile,
            badges = badges,
            isOwnerSession = isOwnerSession,
            isGuestMode = isGuestMode,
            unreadMailCount = unreadMail,
            selectedTheme = selectedTheme,
            selectedMaxRounds = selectedMaxRounds,
            openDuelsState = openDuels,
            statsState = userStats,
            isBusy = isBusy || isLinkingGoogle,
            statusMessage = statusMessage,
            onSelectTheme = viewModel::selectTheme,
            onSelectMaxRounds = viewModel::selectMaxRounds,
            onSelectBotDifficulty = viewModel::updateBotDifficulty,
            onStartBotDuel = viewModel::startBotDuel,
            onCreateOnlineDuel = viewModel::createOnlineDuel,
            onJoinDuelById = viewModel::joinOnlineDuel,
            onJoinDuelByCode = viewModel::joinOnlineDuelByCode,
            onCreateDuoLite = viewModel::createDuoLiteRoom,
            onJoinDuoLiteByCode = viewModel::joinDuoLiteByCode,
            onStartRandomMatch = viewModel::startRandomMatchmaking,
            onStartDuoLiteRandom = viewModel::startDuoLiteRandomMatch,
            activeEmote = activeEmote,
            onTriggerEmote = { viewModel.triggerEmote(it) },
            onAssignEmoteSlot = viewModel::equipEmoteInWheel,
            musicEnabled = musicEnabled,
            currentMusicTrack = currentMusicTrack,
            onToggleMusic = viewModel::toggleMusic,
            onNextMusicTrack = viewModel::nextMusicTrack,
            onNavigate = viewModel::navigateTo,
            onDismissMessage = viewModel::clearStatusMessage,
            onConnectGoogle = if (isGuestMode) linkGuestToGoogle else onConnectGoogle,
            onSignOut = {
                if (isGuestMode) onExitGuestToAuth()
                else signOutUser(credentialManager, scope)
            }
        )
        is AppDestination.Characters -> CharactersScreen(
            profile = profile,
            badges = badges,
            statusMessage = statusMessage,
            effectivePrice = viewModel::effectivePrice,
            activeEmote = activeEmote,
            onTriggerEmote = { viewModel.triggerEmote(it) },
            onAssignEmoteSlot = viewModel::equipEmoteInWheel,
            onEquipSkin = viewModel::equipSkin,
            onUpgradeSkin = viewModel::upgradeSkin,
            onPurchaseSkin = { id, c, d, useDiam -> viewModel.purchaseItem("skin", id, c, d, useDiam) },
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Shop -> ShopScreen(
            profile = profile,
            badges = badges,
            statusMessage = statusMessage,
            effectivePrice = viewModel::effectivePrice,
            onBuyItem = viewModel::purchaseItem,
            onBuyBundle = viewModel::purchaseBundle,
            onEquip = { type, id ->
                when (type) {
                    "skin" -> viewModel.equipSkin(id)
                    "weapon" -> viewModel.equipWeapon(id)
                    "accessory" -> viewModel.equipAccessory(id)
                    "emote" -> viewModel.equipEmote(id)
                }
            },
            onAssignEmoteSlot = viewModel::equipEmoteInWheel,
            onTriggerEmote = { viewModel.triggerEmote(it) },
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Inventory -> InventoryScreen(
            profile = profile,
            badges = badges,
            statusMessage = statusMessage,
            onEquipSkin = viewModel::equipSkin,
            onEquipWeapon = viewModel::equipWeapon,
            onEquipAccessory = viewModel::equipAccessory,
            onEquipEmote = viewModel::equipEmote,
            onAssignEmoteSlot = viewModel::equipEmoteInWheel,
            onTriggerEmote = { viewModel.triggerEmote(it) },
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.BattlePass -> BattlePassScreen(
            profile = profile,
            badges = badges,
            statusMessage = statusMessage,
            onUnlockPremium = viewModel::unlockPremiumPass,
            onBuyTiers = viewModel::buyPassTiers,
            onClaimTier = viewModel::claimPassTier,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Missions -> MissionsScreen(
            profile = profile,
            badges = badges,
            statusMessage = statusMessage,
            onClaimMission = viewModel::claimMission,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Events -> EventsScreen(
            profile = profile,
            badges = badges,
            events = eventsList,
            statusMessage = statusMessage,
            onClaimEvent = viewModel::claimEvent,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Mail -> MailScreen(
            profile = profile,
            badges = badges,
            mailList = mailList,
            redeemCodes = redeemCodes,
            statusMessage = statusMessage,
            onClaimMail = viewModel::claimMail,
            onRedeemCode = viewModel::redeemCode,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Profile -> ProfileScreen(
            profile = profile,
            badges = badges,
            isOwnerSession = isOwnerSession,
            isGuestMode = isGuestMode,
            isLinkingGoogle = isLinkingGoogle,
            statusMessage = statusMessage,
            onUpdateName = viewModel::updateDisplayName,
            onUpdateAvatarUri = viewModel::updateAvatarUri,
            onUpdateAimAssist = viewModel::updateAimAssist,
            onUpdateAimSensitivity = viewModel::updateAimSensitivity,
            onUpdateBotDifficulty = viewModel::updateBotDifficulty,
            onClaimCreatorReward = viewModel::claimCreatorReward,
            onOpenOwnerPanel = { viewModel.navigateTo(AppDestination.OwnerPanel) },
            onOpenRanking = { viewModel.navigateTo(AppDestination.Ranking) },
            onConnectGoogle = if (isGuestMode) linkGuestToGoogle else onConnectGoogle,
            onAvatarError = viewModel::showErrorMessage,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.Ranking -> RankingScreen(
            profile = profile,
            badges = badges,
            isGuestMode = isGuestMode,
            rankingState = monthlyRankings,
            statusMessage = statusMessage,
            onRefresh = viewModel::refreshMonthlyRankings,
            onConnectGoogle = if (isGuestMode) linkGuestToGoogle else onConnectGoogle,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.AiCoach -> AiCoachScreen(
            profile = profile,
            badges = badges,
            messages = aiMessages,
            isGenerating = aiGenerating,
            errorMessage = aiError,
            statusMessage = statusMessage,
            onSendPrompt = viewModel::sendAiCoachPrompt,
            onRetryLast = viewModel::retryLastAiCoachPrompt,
            onClearChat = viewModel::clearAiCoachChat,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.OwnerPanel -> OwnerPanelScreen(
            profile = profile,
            badges = badges,
            users = ownerUsers,
            allowlistedOwners = ownerAllowlist,
            redeemCodes = redeemCodes,
            isProtectedOwnerSession = viewModel.isProtectedOwnerSession,
            statusMessage = statusMessage,
            onRefreshUsers = viewModel::refreshOwnerDirectory,
            onGiftCurrency = viewModel::ownerGiftCurrency,
            onSendGiftMail = viewModel::ownerSendGiftMail,
            onCreateCode = viewModel::ownerCreateRedeemCode,
            onRedeemCode = viewModel::redeemCode,
            onPublishEvent = viewModel::ownerUpsertEvent,
            onOverridePrice = viewModel::ownerSetPriceOverride,
            onBoostPass = viewModel::ownerBoostPassTier,
            onToggleBadge = viewModel::ownerToggleBadge,
            onGrantOwnerByUid = viewModel::ownerGrantOwner,
            onAddOwnerEmail = viewModel::ownerAddOwnerEmail,
            onRemoveOwnerEmail = viewModel::ownerRemoveOwnerEmail,
            onToggleBan = viewModel::ownerToggleBan,
            onBack = goBackToLobby,
            onDismissMessage = viewModel::clearStatusMessage
        )
        is AppDestination.WaitingRoom -> WaitingRoomScreen(
            code = dest.code,
            theme = dest.theme,
            maxRounds = dest.maxRounds,
            isDuoLite = dest.isDuoLite,
            isMatchmaking = dest.isMatchmaking,
            onPlayBotFallback = viewModel::switchWaitingToBotDuel,
            onCancel = viewModel::exitToLobby
        )
        is AppDestination.Arena -> Box(modifier = Modifier.fillMaxSize()) {
            CyberArenaView(snapshotProvider = viewModel::currentSnapshot, modifier = Modifier.fillMaxSize())
            DuelHudOverlay(
                snapshot = snapshot,
                isBotMatch = dest.isBotMatch,
                isDuoLite = dest.isDuoLite,
                teamCode = dest.teamCode,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                aimSensitivity = profile.aimSensitivity.toFloat(),
                connectionStatus = connectionStatus,
                hudLayout = hudLayout,
                equippedEmote = remember(profile.equippedEmoteId) { com.example.game.EconomyCatalog.emoteById(profile.equippedEmoteId) },
                activeEmote = activeEmote,
                onTriggerEmote = { viewModel.triggerEmote() },
                onHudLayoutChange = viewModel::updateHudLayout,
                onResetHudLayout = viewModel::resetHudLayout,
                onMoveInput = viewModel::updateMovement,
                onAimDelta = viewModel::addAimDelta,
                onFireHeld = viewModel::setFireHeld,
                onDash = viewModel::triggerDash,
                onAbility = viewModel::triggerAbility,
                onReload = viewModel::triggerReload,
                onPauseToggle = viewModel::setPaused,
                onToggleSound = viewModel::toggleSound,
                onToggleHaptics = viewModel::toggleHaptics,
                onRematch = viewModel::rematchBotDuel,
                onExitToLobby = viewModel::exitToLobby
            )
        }
    }
}
