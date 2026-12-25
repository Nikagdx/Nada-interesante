package com.example

import com.example.game.ArenaConfig
import com.example.game.ArenaLayout
import com.example.game.ArenaObstacle
import com.example.game.CollisionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CollisionEngineTest {

    @Test
    fun `player position clamps cleanly inside arena walls`() {
        val (rx, rz) = CollisionEngine.resolveCirclePosition(50f, -45f)
        val expectedMax = ArenaConfig.ARENA_HALF_SIZE - ArenaConfig.PLAYER_RADIUS
        assertEquals(expectedMax, rx, 0.001f)
        assertEquals(-expectedMax, rz, 0.001f)
    }

    @Test
    fun `player position pushes out cleanly when placed inside obstacle`() {
        val centerObs = ArenaLayout.standardObstacles.first { it.id == "center_core" }
        val (rx, rz) = CollisionEngine.resolveCirclePosition(0.1f, 0.1f)
        val outside = abs(rx - centerObs.centerX) >= centerObs.halfWidth + ArenaConfig.PLAYER_RADIUS - 0.001f ||
            abs(rz - centerObs.centerZ) >= centerObs.halfDepth + ArenaConfig.PLAYER_RADIUS - 0.001f
        assertTrue("Player must be pushed outside central pillar ($rx, $rz)", outside)
    }

    @Test
    fun `non-finite coordinates recover safely without NaN`() {
        val (rx, rz) = CollisionEngine.resolveCirclePosition(Float.NaN, Float.POSITIVE_INFINITY)
        assertTrue(rx.isFinite())
        assertTrue(rz.isFinite())
    }

    @Test
    fun `swept CCD detects thin bunker wall without tunneling`() {
        val thinWall = ArenaObstacle("thin", centerX = 0f, centerZ = 0f, halfWidth = 2f, halfDepth = 0.05f, height = 2f)
        val hitT = CollisionEngine.segmentIntersectsAabb(0f, 5f, 0f, -5f, thinWall, expandRadius = 0.1f)
        assertNotNull("Fast bolt must hit thin obstacle instead of tunneling", hitT)
        assertTrue(hitT!! in 0.4f..0.6f)
    }

    @Test
    fun `swept circle intersection hits moving target along line`() {
        val hitT = CollisionEngine.segmentIntersectsCircle(0f, 8f, 0f, -8f, 0f, 0f, 0.9f)
        assertNotNull(hitT)
        assertTrue(hitT!! in 0.4f..0.5f)

        val missT = CollisionEngine.segmentIntersectsCircle(3f, 8f, 3f, -8f, 0f, 0f, 0.9f)
        assertNull(missT)
    }

    @Test
    fun `default host and guest spawns are clear of all obstacles`() {
        assertTrue(CollisionEngine.isPointClearOfObstacles(0f, ArenaConfig.HOST_SPAWN_Z))
        assertTrue(CollisionEngine.isPointClearOfObstacles(0f, ArenaConfig.GUEST_SPAWN_Z))
        assertFalse(CollisionEngine.isPointClearOfObstacles(0f, 0f))
    }

    @Test
    fun `overlapping actors separate to minimum safe distance`() {
        val (a, b) = CollisionEngine.resolveActorSeparation(2f, 5f, 2f, 5.2f)
        val dist = kotlin.math.hypot(b.first - a.first, b.second - a.second)
        assertTrue("Expected separation >= 2*radius, got $dist", dist >= ArenaConfig.PLAYER_RADIUS * 2f - 0.01f)
    }
}
