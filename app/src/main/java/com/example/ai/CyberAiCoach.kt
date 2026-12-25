package com.example.ai

import com.example.data.PlayerProfile
import com.example.game.EconomyCatalog
import com.example.game.SkinCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

/**
 * Real Firebase AI Logic client powering Cyberclub Duel's tactical Gemini coach.
 * Uses primary gemini-4-hydrogen (ThinkingLevel.LOW) with split-timeout failover
 * to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient overload/timeout only.
 */
class CyberAiCoach {

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    /**
     * Streams concise Spanish coaching text for the player's question and live loadout.
     * Emits cumulative text chunks so the UI updates smoothly in real time.
     */
    fun streamAdvice(
        profile: PlayerProfile,
        userQuestion: String,
        historySummary: String
    ): Flow<String> = flow {
        val promptText = buildPrompt(profile, userQuestion, historySummary)
        try {
            val accumulated = StringBuilder()
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContentStream(promptText).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isEmpty()) {
                throw IllegalStateException("La IA no devolvió respuesta. Inténtalo de nuevo.")
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                emitFromFallback(promptText, ::emit)
            } else {
                throw e
            }
        } catch (e: Throwable) {
            if (shouldFailOver(e)) {
                emitFromFallback(promptText, ::emit)
            } else {
                throw e
            }
        }
    }

    private suspend fun emitFromFallback(promptText: String, emitChunk: suspend (String) -> Unit) {
        val accumulated = StringBuilder()
        withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContentStream(content { text(promptText) }).collect { chunk ->
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) {
                    accumulated.append(piece)
                    emitChunk(accumulated.toString())
                }
            }
        }
        if (accumulated.isEmpty()) {
            throw IllegalStateException("No se pudo obtener respuesta en este momento.")
        }
    }

    private fun shouldFailOver(error: Throwable): Boolean = when (error) {
        is TimeoutCancellationException,
        is RequestTimeoutException,
        is QuotaExceededException -> true
        is ServerException -> {
            val msg = error.message.orEmpty()
            msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true)
        }
        else -> false
    }

    private fun buildPrompt(
        profile: PlayerProfile,
        userQuestion: String,
        historySummary: String
    ): String {
        val skin = SkinCatalog.byId(profile.equippedSkinId)
        val weapon = EconomyCatalog.weaponById(profile.equippedWeaponId)
        val accessory = EconomyCatalog.accessoryById(profile.equippedAccessoryId)
        val emote = EconomyCatalog.emoteById(profile.equippedEmoteId)
        val wheelNames = profile.emoteWheelIds
            .filter { it.isNotBlank() }
            .map { EconomyCatalog.emoteById(it).name }
            .ifEmpty { listOf(emote.name) }
            .joinToString(", ")

        return """
            Eres "CYBER COACH", el entrenador táctico oficial de CYBERCLUB DUEL (arena 3D multijugador estilo Roblox anime).
            Responde SIEMPRE en español natural, directo, motivador y útil (máximo 130 palabras, sin tablas ni bloques de código).
            Usa exclusivamente los datos reales del juego:
            - Hay 34 skins únicas (incluyendo 10 skins Míticas exclusivas). Starters gratis: Ryu y Kami. Todas las demás se desbloquean SOLO con diamantes (Comunes 110+, Raras 210+, Épicas 600+, Legendarias 1500+, Especiales/Rojas 3900-4200, Míticas 5200-7500 diamantes).
            - Las skins Míticas otorgan +25 Vida máx. (125), +20 Escudo (70), +12% velocidad, -15% cooldown de habilidad, +6 de daño, espalda exclusiva, efecto de eliminación y +30% monedas / +25% XP, Pase y RP.
            - Las monedas sirven para mejorar personajes de NV.1 a NV.10 (+2 daño, +3% velocidad, -0.35s cooldown por nivel) y comprar armas, accesorios y emotes.
            - Hay 14 emotes (Saludo Cyber gratis; los otros 13 desbloqueables con monedas o diamantes) y una Rueda de Emotes de 6 ranuras.
            - Recompensas de partida: Victoria +140 monedas / +8 diamantes; Empate +70/+2; Derrota +45/+1. Además misiones diarias/semanales, eventos, códigos y Pase de Batalla de 20 niveles.

            Estado actual del jugador:
            - Nombre: ${profile.displayName} (NV.${profile.level}, ${profile.wins}V / ${profile.losses}D / ${profile.accuracyPct}% precisión)
            - Recursos: ${profile.coins} monedas, ${profile.diamonds} diamantes, Pase NV.${profile.passTier} (${if (profile.passPremium) "Premium" else "Gratis"})
            - Skin equipada: ${skin.name} (${skin.rarity.label}, NV.${profile.skinLevelOf(skin.id)}) • Habilidad: ${skin.ability.title} (${skin.ability.description})
            - Arma equipada: ${weapon.name} (Daño ${weapon.damage}, Cargador ${weapon.magSize})
            - Accesorio: ${accessory.name}
            - Rueda de emotes (${wheelNames}): ${profile.ownedEmoteIds.size}/${EconomyCatalog.emotes.size} desbloqueados
            - Skins poseídas: ${profile.ownedSkinIds.size}/${SkinCatalog.all.size}

            Contexto reciente:
            ${historySummary.ifBlank { "(Inicio de conversación)" }}

            Pregunta del jugador:
            "$userQuestion"
        """.trimIndent()
    }

    companion object {
        const val PRIMARY_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
    }
}
