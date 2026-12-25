package com.example.game

import android.os.Bundle

/**
 * Deterministic, pause-safe, rotation-restorable round timer controller.
 * Fixes drift, double-expiration, and negative-delta bugs on background resume.
 */
class RoundTimerController(
    private val roundDurationSec: Float = ArenaConfig.ROUND_DURATION_SEC,
    private val countdownDurationSec: Float = ArenaConfig.BETWEEN_ROUND_COUNTDOWN_SEC
) {
    var phase: DuelPhase = DuelPhase.COUNTDOWN
        private set
    var roundRemainingSec: Float = roundDurationSec
        private set
    var countdownRemainingSec: Float = countdownDurationSec
        private set
    var paused: Boolean = false
        private set
    private var expiredEmittedForPhase: Boolean = false

    enum class TimerEvent {
        NONE,
        COUNTDOWN_FINISHED,
        ROUND_EXPIRED,
        INTERMISSION_FINISHED
    }

    fun startCountdown(countdownSec: Float = countdownDurationSec) {
        phase = DuelPhase.COUNTDOWN
        countdownRemainingSec = countdownSec.coerceAtLeast(0f)
        roundRemainingSec = roundDurationSec
        expiredEmittedForPhase = false
    }

    fun startActiveRound(durationSec: Float = roundDurationSec) {
        phase = DuelPhase.ACTIVE
        roundRemainingSec = durationSec.coerceAtLeast(0f)
        countdownRemainingSec = 0f
        expiredEmittedForPhase = false
    }

    fun startRoundEndIntermission(intermissionSec: Float = 2.6f) {
        phase = DuelPhase.ROUND_END
        countdownRemainingSec = intermissionSec.coerceAtLeast(0f)
        expiredEmittedForPhase = false
    }

    fun markFinished() {
        phase = DuelPhase.FINISHED
        expiredEmittedForPhase = true
    }

    fun syncFromDeadline(deadlineEpochMs: Long, nowEpochMs: Long) {
        if (phase != DuelPhase.ACTIVE || deadlineEpochMs <= 0L) return
        val remaining = ((deadlineEpochMs - nowEpochMs) / 1000.0f).coerceIn(0f, roundDurationSec)
        roundRemainingSec = remaining
    }

    fun pause() {
        paused = true
    }

    fun resume() {
        paused = false
    }

    fun tick(rawDtSec: Float): TimerEvent {
        if (paused || phase == DuelPhase.WAITING || phase == DuelPhase.FINISHED) {
            return TimerEvent.NONE
        }
        val dt = if (rawDtSec.isFinite()) rawDtSec.coerceIn(0f, ArenaConfig.MAX_DELTA_SEC) else 0f

        return when (phase) {
            DuelPhase.COUNTDOWN -> {
                countdownRemainingSec = (countdownRemainingSec - dt).coerceAtLeast(0f)
                if (countdownRemainingSec <= 0f && !expiredEmittedForPhase) {
                    expiredEmittedForPhase = true
                    TimerEvent.COUNTDOWN_FINISHED
                } else TimerEvent.NONE
            }
            DuelPhase.ACTIVE -> {
                roundRemainingSec = (roundRemainingSec - dt).coerceAtLeast(0f)
                if (roundRemainingSec <= 0f && !expiredEmittedForPhase) {
                    expiredEmittedForPhase = true
                    TimerEvent.ROUND_EXPIRED
                } else TimerEvent.NONE
            }
            DuelPhase.ROUND_END -> {
                countdownRemainingSec = (countdownRemainingSec - dt).coerceAtLeast(0f)
                if (countdownRemainingSec <= 0f && !expiredEmittedForPhase) {
                    expiredEmittedForPhase = true
                    TimerEvent.INTERMISSION_FINISHED
                } else TimerEvent.NONE
            }
            else -> TimerEvent.NONE
        }
    }

    fun exportState(): SavedTimerState = SavedTimerState(
        phase = phase.name,
        roundRemainingSec = roundRemainingSec,
        countdownRemainingSec = countdownRemainingSec,
        paused = paused,
        expiredEmittedForPhase = expiredEmittedForPhase
    )

    fun restoreState(state: SavedTimerState?) {
        if (state == null) return
        phase = DuelPhase.fromRaw(state.phase)
        roundRemainingSec = state.roundRemainingSec.coerceIn(0f, roundDurationSec)
        countdownRemainingSec = state.countdownRemainingSec.coerceIn(0f, 10f)
        paused = state.paused
        expiredEmittedForPhase = state.expiredEmittedForPhase
    }

    fun toBundle(): Bundle = Bundle().apply {
        putString("timer_phase", phase.name)
        putFloat("timer_round_rem", roundRemainingSec)
        putFloat("timer_cd_rem", countdownRemainingSec)
        putBoolean("timer_paused", paused)
        putBoolean("timer_expired", expiredEmittedForPhase)
    }

    fun fromBundle(bundle: Bundle?) {
        if (bundle == null) return
        restoreState(
            SavedTimerState(
                phase = bundle.getString("timer_phase") ?: phase.name,
                roundRemainingSec = bundle.getFloat("timer_round_rem", roundRemainingSec),
                countdownRemainingSec = bundle.getFloat("timer_cd_rem", countdownRemainingSec),
                paused = bundle.getBoolean("timer_paused", paused),
                expiredEmittedForPhase = bundle.getBoolean("timer_expired", false)
            )
        )
    }
}

data class SavedTimerState(
    val phase: String,
    val roundRemainingSec: Float,
    val countdownRemainingSec: Float,
    val paused: Boolean,
    val expiredEmittedForPhase: Boolean
)
