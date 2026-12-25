package com.example

import com.example.game.ArenaConfig
import com.example.game.DuelPhase
import com.example.game.RoundTimerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundTimerControllerTest {

    @Test
    fun `clamps huge delta spikes after background resume`() {
        val timer = RoundTimerController(roundDurationSec = 90f)
        timer.startActiveRound()
        timer.tick(30f) // huge spike from background resume
        assertEquals(90f - ArenaConfig.MAX_DELTA_SEC, timer.roundRemainingSec, 0.001f)
    }

    @Test
    fun `pause freezes timer and resume continues accurately`() {
        val timer = RoundTimerController(roundDurationSec = 10f)
        timer.startActiveRound()
        timer.tick(0.05f)
        val frozenAt = timer.roundRemainingSec
        timer.pause()
        assertTrue(timer.paused)
        assertEquals(RoundTimerController.TimerEvent.NONE, timer.tick(0.05f))
        assertEquals(frozenAt, timer.roundRemainingSec, 0.0001f)
        timer.resume()
        assertFalse(timer.paused)
        timer.tick(0.05f)
        assertTrue(timer.roundRemainingSec < frozenAt)
    }

    @Test
    fun `round expiration emits once idempotently`() {
        val timer = RoundTimerController(roundDurationSec = 0.08f)
        timer.startActiveRound()
        assertEquals(RoundTimerController.TimerEvent.NONE, timer.tick(0.05f))
        assertEquals(RoundTimerController.TimerEvent.ROUND_EXPIRED, timer.tick(0.05f))
        assertEquals(RoundTimerController.TimerEvent.NONE, timer.tick(0.05f))
        assertEquals(0f, timer.roundRemainingSec, 0.0001f)
    }

    @Test
    fun `rotation state export and restore preserve phase and remaining time`() {
        val original = RoundTimerController(roundDurationSec = 90f)
        original.startActiveRound()
        repeat(20) { original.tick(0.05f) }
        original.pause()
        val saved = original.exportState()

        val restored = RoundTimerController(roundDurationSec = 90f)
        restored.restoreState(saved)
        assertEquals(DuelPhase.ACTIVE, restored.phase)
        assertEquals(original.roundRemainingSec, restored.roundRemainingSec, 0.0001f)
        assertTrue(restored.paused)
    }
}
