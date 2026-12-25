package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.PlayerBadge
import com.example.data.PlayerProfile
import com.example.game.ArenaTheme
import com.example.game.DuelPhase
import com.example.game.DuelRenderSnapshot
import com.example.ui.AuthScreen
import com.example.ui.ConnectionStatus
import com.example.ui.DuelHudOverlay
import com.example.ui.HudControlId
import com.example.ui.HudControlsLayout
import com.example.ui.LobbyScreen
import com.example.ui.UiState
import com.example.ui.theme.CyberclubDuelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h390dp-land")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Cyberclub Duel`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Cyberclub Duel", context.getString(R.string.app_name))
    }

    @Test
    fun `HUD renders timer vitals ammo ability and pause trigger in active duel`() {
        var pausedToggled = false
        var abilityTriggered = false
        composeTestRule.setContent {
            CyberclubDuelTheme {
                DuelHudOverlay(
                    snapshot = DuelRenderSnapshot(
                        phase = DuelPhase.ACTIVE,
                        timerSec = 74.2f,
                        roundNumber = 2,
                        localScore = 1,
                        opponentScore = 0
                    ),
                    isBotMatch = true,
                    soundEnabled = true,
                    hapticsEnabled = true,
                    onMoveInput = { _, _ -> },
                    onAimDelta = {},
                    onFireHeld = {},
                    onDash = {},
                    onAbility = { abilityTriggered = true },
                    onReload = {},
                    onPauseToggle = { pausedToggled = it },
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onRematch = {},
                    onExitToLobby = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("round_timer_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_timer_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_ammo_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_fire_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_ability_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("hud_pause_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(abilityTriggered)
        assertTrue(pausedToggled)
    }

    @Test
    fun `AuthScreen exposes Spanish Guest button alongside Google Sign-In`() {
        var enteredGuest = false
        composeTestRule.setContent {
            CyberclubDuelTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    onPlayAsGuest = { enteredGuest = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_sign_in_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(enteredGuest)
    }

    @Test
    fun `LobbyScreen shows JUGAR button, hides OWNER for guests, and shows OWNER for verified owner`() {
        var botStarted = false
        var ownerOpened = false
        var linkClicked = false
        composeTestRule.setContent {
            CyberclubDuelTheme {
                LobbyScreen(
                    profile = PlayerProfile(userId = "guest_local", displayName = "Invitado"),
                    badges = emptyList(),
                    isOwnerSession = false,
                    isGuestMode = true,
                    unreadMailCount = 1,
                    selectedTheme = ArenaTheme.NEON_GRID,
                    selectedMaxRounds = 3,
                    openDuelsState = UiState.Success(emptyList()),
                    statsState = UiState.Success(null),
                    isBusy = false,
                    statusMessage = null,
                    onSelectTheme = {},
                    onSelectMaxRounds = {},
                    onSelectBotDifficulty = {},
                    onStartBotDuel = { botStarted = true },
                    onCreateOnlineDuel = {},
                    onJoinDuelById = {},
                    onJoinDuelByCode = {},
                    onNavigate = { ownerOpened = true },
                    onDismissMessage = {},
                    onConnectGoogle = { linkClicked = true },
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("guest_panel_google_button").assertIsDisplayed().performClick()
        assertTrue(linkClicked)
        composeTestRule.onNodeWithTag("play_bot_button").assertIsDisplayed().performClick()
        assertTrue(botStarted)
        assertEquals(0, composeTestRule.onAllNodesWithTag("lobby_owner_button").fetchSemanticsNodes().size)
        assertTrue(!ownerOpened)
    }

    @Test
    fun `LobbyScreen permanently shows OWNER panel button for verified Owner session`() {
        var navigatedToOwner = false
        composeTestRule.setContent {
            CyberclubDuelTheme {
                LobbyScreen(
                    profile = PlayerProfile(userId = "owner_1", displayName = "Owner"),
                    badges = listOf(PlayerBadge.OWNER, PlayerBadge.CREADOR, PlayerBadge.VERIFICADO),
                    isOwnerSession = true,
                    isGuestMode = false,
                    unreadMailCount = 0,
                    selectedTheme = ArenaTheme.NEON_GRID,
                    selectedMaxRounds = 3,
                    openDuelsState = UiState.Success(emptyList()),
                    statsState = UiState.Success(null),
                    isBusy = false,
                    statusMessage = null,
                    onSelectTheme = {},
                    onSelectMaxRounds = {},
                    onSelectBotDifficulty = {},
                    onStartBotDuel = {},
                    onCreateOnlineDuel = {},
                    onJoinDuelById = {},
                    onJoinDuelByCode = {},
                    onNavigate = { navigatedToOwner = true },
                    onDismissMessage = {},
                    onConnectGoogle = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lobby_owner_button").assertIsDisplayed().performClick()
        assertTrue(navigatedToOwner)
    }

    @Test
    fun `HudControlsLayout round trips JSON and DuelHudOverlay opens editor with online status`() {
        val custom = HudControlsLayout.default()
            .update(HudControlId.FIRE) { it.copy(offsetXdp = -30f, offsetYdp = -15f, scale = 1.2f, alpha = 0.8f) }
        val restored = HudControlsLayout.fromJson(custom.toJson())
        assertEquals(-30f, restored.get(HudControlId.FIRE).offsetXdp, 0.01f)
        assertEquals(1.2f, restored.get(HudControlId.FIRE).scale, 0.01f)
        assertEquals(0.8f, restored.get(HudControlId.FIRE).alpha, 0.01f)

        var resetClicked = false
        composeTestRule.setContent {
            CyberclubDuelTheme {
                DuelHudOverlay(
                    snapshot = DuelRenderSnapshot(phase = DuelPhase.ACTIVE, timerSec = 60f),
                    isBotMatch = false,
                    isDuoLite = true,
                    teamCode = "CYB202",
                    connectionStatus = ConnectionStatus.CONNECTED,
                    soundEnabled = true,
                    hapticsEnabled = true,
                    hudLayout = restored,
                    onResetHudLayout = { resetClicked = true },
                    onMoveInput = { _, _ -> },
                    onAimDelta = {},
                    onFireHeld = {},
                    onDash = {},
                    onReload = {},
                    onPauseToggle = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onRematch = {},
                    onExitToLobby = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_duo_code_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_connection_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_settings_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_editor_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_editor_reset_button").assertIsDisplayed().performClick()
        assertTrue(resetClicked)
        composeTestRule.onNodeWithTag("hud_editor_done_button").assertIsDisplayed().performClick()
    }
}
