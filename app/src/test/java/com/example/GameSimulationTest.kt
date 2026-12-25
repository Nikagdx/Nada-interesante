package com.example

import com.example.game.ArenaConfig
import com.example.game.DuelPhase
import com.example.game.GameSimulation
import com.example.game.PlayerInputFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSimulationTest {

    @Test
    fun `countdown transitions to active and firing consumes ammo and spawns bolt`() {
        val sim = GameSimulation(isBotMatch = false, isHost = true, maxRounds = 3)
        // Advance past 3s countdown in clamped 0.05s steps
        repeat(65) { sim.step(0.05f, PlayerInputFrame()) }
        assertEquals(DuelPhase.ACTIVE, sim.snapshot().phase)

        sim.step(0.04f, PlayerInputFrame(fireHeld = true), nowEpochMs = 1000L)
        val snap = sim.snapshot()
        assertEquals(ArenaConfig.MAX_AMMO - 1, snap.local.ammo)
        assertTrue("Expected muzzle flash immediately after firing", snap.local.muzzleFlash > 0.4f)
        assertEquals(1, snap.projectiles.size)
    }

    @Test
    fun `stale out-of-order remote opponent packets are rejected`() {
        val sim = GameSimulation(isBotMatch = false, isHost = true, maxRounds = 3)
        sim.applyRemoteOpponentState(
            name = "Rival", posX = 4f, posZ = -8f, yawDeg = 180f,
            hp = 80, shield = 20, ammo = 9, seq = 10L,
            lastShotAtMs = 0L, lastHitAtMs = 0L, lastDamage = 0, shotsFired = 3, shotsHit = 1
        )
        val acceptedX = sim.snapshot().opponent.posX
        val acceptedHp = sim.snapshot().opponent.hp

        // Send older sequence packet (seq=7 < seq=10)
        sim.applyRemoteOpponentState(
            name = "Rival", posX = -10f, posZ = -10f, yawDeg = 0f,
            hp = 100, shield = 50, ammo = 12, seq = 7L,
            lastShotAtMs = 0L, lastHitAtMs = 0L, lastDamage = 0, shotsFired = 0, shotsHit = 0
        )
        assertEquals(acceptedX, sim.snapshot().opponent.posX, 0.0001f)
        assertEquals(acceptedHp, sim.snapshot().opponent.hp)
    }

    @Test
    fun `pause freezes simulation updates cleanly`() {
        val sim = GameSimulation(isBotMatch = true, isHost = true, maxRounds = 3)
        repeat(65) { sim.step(0.05f, PlayerInputFrame()) }
        val beforeTimer = sim.snapshot().timerSec
        sim.setPaused(true)
        sim.step(0.05f, PlayerInputFrame(moveForward = 1f, fireHeld = true))
        assertEquals(beforeTimer, sim.snapshot().timerSec, 0.0001f)
        assertEquals(ArenaConfig.MAX_AMMO, sim.snapshot().local.ammo)
    }

    @Test
    fun `reload restores full magazine after duration`() {
        val sim = GameSimulation(isBotMatch = false, isHost = true)
        repeat(65) { sim.step(0.05f, PlayerInputFrame()) }
        sim.step(0.04f, PlayerInputFrame(fireHeld = true))
        assertEquals(ArenaConfig.MAX_AMMO - 1, sim.snapshot().local.ammo)
        sim.step(0.04f, PlayerInputFrame(reloadPressed = true))
        assertTrue(sim.snapshot().local.reloading)
        repeat(30) { sim.step(0.05f, PlayerInputFrame()) }
        assertEquals(ArenaConfig.MAX_AMMO, sim.snapshot().local.ammo)
    }
}
