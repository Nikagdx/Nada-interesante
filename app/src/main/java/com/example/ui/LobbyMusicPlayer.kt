package com.example.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Selectable soothing lobby music tracks synthesized smoothly with warm electric-piano chords,
 * soft sub-bass, sparkling chime melodies, and a gentle analog low-pass filter.
 */
enum class LobbyTrack(
    val displayName: String,
    val mood: String,
    val bpm: Int
) {
    NEON_CHILL("Neon Chill", "Synth relajante", 84),
    AURORA_LOFI("Aurora Lo-Fi", "Piano suave", 76),
    CYBER_SUNSET("Sunset Vibe", "Groove cálido", 94);

    fun next(): LobbyTrack {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

/**
 * Crash-safe, zero-asset procedural lobby music synthesizer using Android [AudioTrack].
 * Pre-renders each seamless 4-bar loop once on a background thread with soft saturation and
 * fade envelopes so playback is silky smooth with zero pops, clicks, or heavy CPU use.
 */
class LobbyMusicPlayer {

    @Volatile
    private var playing = false

    @Volatile
    private var activeTrack: LobbyTrack = LobbyTrack.NEON_CHILL

    @Volatile
    private var playbackThread: Thread? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    private val trackCache = HashMap<LobbyTrack, ShortArray>()
    private val lock = Any()

    fun setPlaybackState(shouldPlay: Boolean, track: LobbyTrack) {
        synchronized(lock) {
            val trackChanged = track != activeTrack
            activeTrack = track

            if (!shouldPlay) {
                stopLocked()
                return
            }

            if (playing && !trackChanged && playbackThread?.isAlive == true) {
                return
            }

            if (trackChanged) {
                stopLocked()
            }
            startLocked(track)
        }
    }

    fun release() {
        synchronized(lock) {
            stopLocked()
            trackCache.clear()
        }
    }

    private fun startLocked(track: LobbyTrack) {
        playing = true
        val worker = Thread({
            try {
                val pcm = synchronized(trackCache) {
                    trackCache.getOrPut(track) { synthesizeLoop(track) }
                }
                if (!playing || activeTrack != track) return@Thread

                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val at = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                synchronized(lock) {
                    if (!playing || activeTrack != track) {
                        runCatching { at.release() }
                        return@Thread
                    }
                    audioTrack = at
                }

                runCatching { at.play() }

                val chunkSize = 2048
                var cursor = 0
                var fade = 0f
                val chunkBuf = ShortArray(chunkSize)

                while (playing && activeTrack == track) {
                    for (i in 0 until chunkSize) {
                        if (fade < 1f) fade = (fade + 0.00018f).coerceAtMost(1f)
                        chunkBuf[i] = (pcm[cursor] * fade).toInt().toShort()
                        cursor++
                        if (cursor >= pcm.size) cursor = 0
                    }
                    val written = runCatching { at.write(chunkBuf, 0, chunkSize) }.getOrDefault(-1)
                    if (written < 0) break
                }

                runCatching {
                    at.pause()
                    at.flush()
                    at.release()
                }
                synchronized(lock) {
                    if (audioTrack === at) audioTrack = null
                }
            } catch (_: Throwable) {
                // Ignore audio mixer errors on constrained devices/emulators
            }
        }, "CyberLobbyMusic-${track.name}").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY + 1
        }
        playbackThread = worker
        worker.start()
    }

    private fun stopLocked() {
        playing = false
        val at = audioTrack
        audioTrack = null
        if (at != null) {
            runCatching {
                at.pause()
                at.flush()
                at.release()
            }
        }
        playbackThread?.interrupt()
        playbackThread = null
    }

    private fun synthesizeLoop(track: LobbyTrack): ShortArray {
        val beatsPerBar = 4.0
        val barSec = beatsPerBar * 60.0 / track.bpm.toDouble()
        val totalBars = 4
        val totalSec = barSec * totalBars
        val totalSamples = (totalSec * SAMPLE_RATE).toInt()
        val out = ShortArray(totalSamples)

        // Warm 4-bar chord progressions (frequencies in Hz)
        val chords: Array<DoubleArray>
        val bassRoots: DoubleArray
        val melodyNotes: List<MelodyEvent>
        val hasSoftShaker: Boolean

        when (track) {
            LobbyTrack.NEON_CHILL -> {
                // Fmaj7 -> Em7 -> Dm7 -> Cmaj7 (dreamy warm synthwave)
                chords = arrayOf(
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                    doubleArrayOf(164.81, 196.00, 246.94, 293.66),
                    doubleArrayOf(146.83, 174.61, 220.00, 261.63),
                    doubleArrayOf(130.81, 164.81, 196.00, 246.94)
                )
                bassRoots = doubleArrayOf(87.31, 82.41, 73.42, 65.41)
                melodyNotes = listOf(
                    MelodyEvent(0.0, 523.25, 1.4), MelodyEvent(1.5, 440.00, 1.0), MelodyEvent(2.5, 392.00, 1.2),
                    MelodyEvent(4.0, 493.88, 1.5), MelodyEvent(5.5, 392.00, 1.1), MelodyEvent(7.0, 329.63, 1.0),
                    MelodyEvent(8.0, 440.00, 1.4), MelodyEvent(9.5, 349.23, 1.0), MelodyEvent(10.5, 523.25, 1.3),
                    MelodyEvent(12.0, 493.88, 1.4), MelodyEvent(13.5, 392.00, 1.2), MelodyEvent(15.0, 329.63, 1.1)
                )
                hasSoftShaker = false
            }
            LobbyTrack.AURORA_LOFI -> {
                // Am9 -> Fmaj7 -> Cmaj7 -> G6 (cozy electric piano ballad)
                chords = arrayOf(
                    doubleArrayOf(110.00, 164.81, 196.00, 246.94, 261.63),
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                    doubleArrayOf(130.81, 164.81, 196.00, 246.94),
                    doubleArrayOf(196.00, 246.94, 293.66, 329.63)
                )
                bassRoots = doubleArrayOf(55.00, 87.31, 65.41, 98.00)
                melodyNotes = listOf(
                    MelodyEvent(0.0, 659.25, 1.5), MelodyEvent(2.0, 587.33, 1.2), MelodyEvent(3.0, 523.25, 1.1),
                    MelodyEvent(4.0, 440.00, 1.6), MelodyEvent(6.0, 523.25, 1.4),
                    MelodyEvent(8.0, 587.33, 1.5), MelodyEvent(9.5, 659.25, 1.2), MelodyEvent(11.0, 523.25, 1.2),
                    MelodyEvent(12.0, 493.88, 1.8), MelodyEvent(14.5, 440.00, 1.3)
                )
                hasSoftShaker = false
            }
            LobbyTrack.CYBER_SUNSET -> {
                // Dm9 -> Gm7 -> C9 -> Fmaj7 (uplifting mellow lounge groove)
                chords = arrayOf(
                    doubleArrayOf(146.83, 174.61, 220.00, 261.63, 329.63),
                    doubleArrayOf(196.00, 233.08, 293.66, 349.23),
                    doubleArrayOf(130.81, 164.81, 233.08, 293.66),
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63)
                )
                bassRoots = doubleArrayOf(73.42, 98.00, 65.41, 87.31)
                melodyNotes = listOf(
                    MelodyEvent(0.0, 523.25, 0.9), MelodyEvent(1.0, 587.33, 0.9), MelodyEvent(2.0, 659.25, 1.1), MelodyEvent(3.25, 587.33, 0.7),
                    MelodyEvent(4.0, 587.33, 0.9), MelodyEvent(5.0, 523.25, 0.8), MelodyEvent(6.0, 440.00, 1.3),
                    MelodyEvent(8.0, 466.16, 0.9), MelodyEvent(9.0, 523.25, 0.9), MelodyEvent(10.0, 587.33, 1.2), MelodyEvent(11.5, 523.25, 0.7),
                    MelodyEvent(12.0, 440.00, 1.3), MelodyEvent(13.5, 523.25, 0.9), MelodyEvent(14.5, 659.25, 1.4)
                )
                hasSoftShaker = true
            }
        }

        val beatSec = 60.0 / track.bpm.toDouble()
        var lpState = 0.0
        var lcgSeed = 1337L

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val barFloat = t / barSec
            val barIdx = barFloat.toInt().coerceIn(0, totalBars - 1)
            val barPhase = barFloat - barIdx
            val beatFloat = t / beatSec

            // Smooth pad chord envelope across each bar (gentle swell, zero clicks)
            val padAttack = (barPhase / 0.14).coerceIn(0.0, 1.0)
            val padRelease = ((1.0 - barPhase) / 0.18).coerceIn(0.0, 1.0)
            val padEnv = sin(padAttack * PI * 0.5) * sin(padRelease * PI * 0.5)

            // Warm electric-piano / synth pad voice
            var pad = 0.0
            val chord = chords[barIdx]
            for (n in chord.indices) {
                val freq = chord[n]
                val detune = 1.0 + (n - 1.5) * 0.0014
                val vibrato = sin(2.0 * PI * 0.35 * t + n) * 0.002
                val tone = sin(2.0 * PI * freq * (detune + vibrato) * t) +
                    0.22 * sin(4.0 * PI * freq * t)
                pad += tone
            }
            pad = (pad / chord.size.toDouble()) * padEnv * 0.30

            // Soft warm sub-bass
            val bassFreq = bassRoots[barIdx]
            val bassBeatPos = (beatFloat % 2.0) / 2.0
            val bassEnv = (bassBeatPos / 0.06).coerceIn(0.0, 1.0) * exp(-bassBeatPos * 1.45)
            val bass = (sin(2.0 * PI * bassFreq * t) + 0.15 * sin(4.0 * PI * bassFreq * t)) * bassEnv * 0.22

            // Sparkling bell/Rhodes melody
            var lead = 0.0
            for (ev in melodyNotes) {
                val startSec = ev.beatOffset * beatSec
                val durSec = ev.durationBeats * beatSec
                val dt = t - startSec
                if (dt in 0.0..durSec) {
                    val norm = dt / durSec
                    val env = (dt / 0.025).coerceIn(0.0, 1.0) * exp(-norm * 3.1)
                    val bell = sin(2.0 * PI * ev.freq * dt) +
                        0.28 * sin(4.0 * PI * ev.freq * dt) * exp(-norm * 4.5)
                    lead += bell * env * 0.16
                }
            }

            // Optional ultra-soft brushed lo-fi groove pulse for Cyber Sunset
            var percussion = 0.0
            if (hasSoftShaker) {
                val eighthPos = (beatFloat * 2.0) % 1.0
                val isKickBeat = ((beatFloat % 4.0) < 0.18) || ((beatFloat % 4.0) in 2.0..2.18)
                if (isKickBeat) {
                    val kt = (beatFloat % 2.0) * beatSec
                    val kickEnv = exp(-kt * 26.0)
                    val kickFreq = 58.0 + 70.0 * exp(-kt * 42.0)
                    percussion += sin(2.0 * PI * kickFreq * kt) * kickEnv * 0.16
                }
                if (eighthPos < 0.25) {
                    lcgSeed = lcgSeed * 1664525L + 1013904223L
                    val noise = ((lcgSeed shr 16) and 0xFFFF).toDouble() / 32768.0 - 1.0
                    percussion += noise * exp(-eighthPos * 28.0) * 0.018
                }
            }

            // Gentle analog one-pole low-pass warmth + soft limiter
            val raw = pad + bass + lead + percussion
            lpState += 0.22 * (raw - lpState)
            val master = tanh(lpState * 1.45) * 0.42
            out[i] = (master * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private data class MelodyEvent(
        val beatOffset: Double,
        val freq: Double,
        val durationBeats: Double
    )

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
