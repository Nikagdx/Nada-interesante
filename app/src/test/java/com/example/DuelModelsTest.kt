package com.example

import com.example.data.DuelRoomDoc
import com.example.data.PlayerCombatDoc
import com.example.game.ArenaTheme
import com.example.game.DuelPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DuelModelsTest {

    @Test
    fun `create map never contains DocumentId key id`() {
        val duel = DuelRoomDoc(id = "doc_123", hostId = "uid_1", hostName = "Vortex", code = "ABC234")
        val map = duel.toCreateMap()
        assertFalse("Must never write @DocumentId 'id' field into Firestore", map.containsKey("id"))
        assertEquals("waiting", map["status"])
        assertEquals(listOf("uid_1"), map["memberUids"])
    }

    @Test
    fun `unknown enum strings fall back safely without throwing`() {
        assertEquals(ArenaTheme.NEON_GRID, ArenaTheme.fromRaw("UNKNOWN_THEME"))
        assertEquals(DuelPhase.WAITING, DuelPhase.fromRaw(null))
        assertEquals(DuelPhase.ACTIVE, DuelPhase.fromRaw("playing"))
    }

    @Test
    fun `raw map numeric coercion safely converts Long Double and invalid types`() {
        val parsed = PlayerCombatDoc.fromRawMap(
            docId = "player_1",
            data = mapOf(
                "userId" to "uid_1",
                "memberUids" to listOf("uid_1", "uid_2"),
                "displayName" to "Spectre",
                "posX" to 4.5f,
                "posZ" to -6,
                "yawDeg" to 120L,
                "hp" to 77.0,
                "shield" to "bad_type",
                "ammo" to 8,
                "seq" to 15L
            )
        )
        assertEquals(4.5, parsed.posX, 0.001)
        assertEquals(-6.0, parsed.posZ, 0.001)
        assertEquals(120.0, parsed.yawDeg, 0.001)
        assertEquals(77L, parsed.hp)
        assertEquals(50L, parsed.shield) // safe fallback
        assertEquals(8L, parsed.ammo)
        assertEquals(15L, parsed.seq)
    }
}
