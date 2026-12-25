package com.example.render

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.AccessoryDefinition
import com.example.game.AccessoryStyle
import com.example.game.CharacterAnimState
import com.example.game.EconomyCatalog
import com.example.game.EmoteStyle
import com.example.game.SilhouetteStyle
import com.example.game.SkinDefinition
import com.example.game.WeaponDefinition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Roblox-style R15 OpenGL ES 2.0 renderer for Cyberclub's 10 unique anime skins.
 * Combines iconic blocky R15 proportions, crisp procedural anime face & outfit decals,
 * non-occluding layered hair, signature 3D accessories (fox ears, horns, cat ears,
 * headphones, bow, katanas), and orbiting aura VFX.
 */
class Character3DRenderer {

    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rootMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val skinTextures = RobloxSkinTextures()

    fun onContextLost() {
        skinTextures.onContextLost()
    }

    fun drawCharacter(
        shader: ShaderProgram,
        cubeMesh: MeshGeometry,
        diamondMesh: MeshGeometry,
        ringMesh: MeshGeometry,
        vpMatrix: FloatArray,
        camX: Float,
        camY: Float,
        camZ: Float,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        yawDeg: Float,
        scale: Float,
        skin: SkinDefinition,
        weapon: WeaponDefinition = EconomyCatalog.weaponById("pulse_rifle"),
        accessory: AccessoryDefinition = EconomyCatalog.accessoryById("none"),
        animState: CharacterAnimState = CharacterAnimState.IDLE,
        timeSec: Float = 0f,
        hitFlash: Float = 0f,
        recoilKick: Float = 0f,
        muzzleFlash: Float = 0f,
        abilityActive: Boolean = false,
        activeEmote: EmoteStyle? = null
    ) {
        val (pR, pG, pB) = rgb(skin.primaryHex)
        val (sR, sG, sB) = rgb(skin.secondaryHex)
        val (aR, aG, aB) = rgb(skin.accentHex)
        val (hR, hG, hB) = rgb(skin.hairHex)
        val (skR, skG, skB) = rgb(skin.skinToneHex)
        val (wR, wG, wB) = rgb(weapon.accentHex)
        val (acR, acG, acB) = rgb(accessory.accentHex)

        val flash = hitFlash.coerceIn(0f, 1f)
        val auraBoost = if (abilityActive || activeEmote != null) 1.55f else 1.0f
        val pulse = 0.72f + 0.28f * sin(timeSec * 3.8f)

        val isCuteGirl = skin.silhouette == SilhouetteStyle.NEKO_GIRL ||
            skin.silhouette == SilhouetteStyle.SHADOW_GIRL ||
            skin.silhouette == SilhouetteStyle.HIKARI ||
            skin.silhouette == SilhouetteStyle.FROST_QUEEN ||
            skin.silhouette == SilhouetteStyle.SAKURA_WITCH ||
            skin.silhouette == SilhouetteStyle.BLOOD_VALKYRIE ||
            skin.silhouette == SilhouetteStyle.AURORA_DIVA

        // Animation parameters driven by activeEmote (highest priority) or animState
        val freq = when {
            activeEmote == EmoteStyle.BAILE_NEON -> 10.5f
            activeEmote == EmoteStyle.APLAUSO_VIP -> 11.0f
            activeEmote == EmoteStyle.RISA_HOLO -> 12.5f
            activeEmote == EmoteStyle.SALUDO -> 7.2f
            activeEmote == EmoteStyle.SALTO_ESTELAR -> 5.0f
            activeEmote == EmoteStyle.VICTORIA_PRO -> 4.6f
            activeEmote == EmoteStyle.FLEX_CYBER -> 4.0f
            activeEmote == EmoteStyle.CORONA_GG -> 3.0f
            activeEmote == EmoteStyle.CORAZON_CYBER -> 6.4f
            activeEmote == EmoteStyle.FUEGO_PRO -> 8.8f
            activeEmote == EmoteStyle.PAZ_NEON -> 4.4f
            activeEmote == EmoteStyle.DAB_HOLO -> 9.2f
            activeEmote == EmoteStyle.NINJA_POSE -> 3.6f
            activeEmote == EmoteStyle.MENTE_FRIA -> 2.8f
            animState == CharacterAnimState.IDLE -> 2.3f
            animState == CharacterAnimState.WALK -> 6.8f
            animState == CharacterAnimState.RUN -> 11.5f
            animState == CharacterAnimState.COMBAT -> 4.2f
            else -> 3.6f
        }
        val phase = timeSec * freq
        val emoteYawSpin = when (activeEmote) {
            EmoteStyle.SALTO_ESTELAR -> (timeSec * 280f) % 360f
            EmoteStyle.BAILE_NEON -> sin(phase * 0.5f) * 30f
            EmoteStyle.CORONA_GG -> sin(phase * 0.45f) * 16f
            EmoteStyle.NINJA_POSE -> -32f + sin(phase * 0.4f) * 6f
            EmoteStyle.DAB_HOLO -> 28f + sin(phase * 0.6f) * 8f
            EmoteStyle.FUEGO_PRO -> sin(phase * 0.55f) * 20f
            EmoteStyle.CORAZON_CYBER -> sin(phase * 0.5f) * 14f
            else -> 0f
        }
        val bobY = when (activeEmote) {
            EmoteStyle.SALTO_ESTELAR -> abs(sin(phase * 0.85f)) * 0.40f
            EmoteStyle.BAILE_NEON -> abs(sin(phase)) * 0.13f
            EmoteStyle.VICTORIA_PRO -> abs(sin(phase * 0.8f)) * 0.20f
            EmoteStyle.RISA_HOLO -> abs(sin(phase)) * 0.08f
            EmoteStyle.FLEX_CYBER -> 0.02f + sin(phase) * 0.025f
            EmoteStyle.CORONA_GG -> 0.05f + sin(phase) * 0.03f
            EmoteStyle.APLAUSO_VIP -> abs(sin(phase * 0.5f)) * 0.04f
            EmoteStyle.SALUDO -> sin(phase * 0.5f) * 0.025f
            EmoteStyle.CORAZON_CYBER -> abs(sin(phase * 0.6f)) * 0.08f
            EmoteStyle.FUEGO_PRO -> abs(sin(phase)) * 0.12f
            EmoteStyle.PAZ_NEON -> sin(phase * 0.6f) * 0.03f
            EmoteStyle.DAB_HOLO -> abs(sin(phase * 0.7f)) * 0.06f
            EmoteStyle.NINJA_POSE -> -0.05f + sin(phase * 0.5f) * 0.02f
            EmoteStyle.MENTE_FRIA -> 0.14f + sin(phase * 0.8f) * 0.05f
            null -> when (animState) {
                CharacterAnimState.IDLE -> sin(phase) * 0.025f
                CharacterAnimState.WALK -> abs(sin(phase)) * 0.055f
                CharacterAnimState.RUN -> abs(sin(phase)) * 0.11f
                CharacterAnimState.COMBAT -> sin(phase) * 0.03f
                CharacterAnimState.VICTORY -> abs(sin(phase * 0.7f)) * 0.065f
            }
        }
        val legSwing = when (activeEmote) {
            EmoteStyle.BAILE_NEON -> sin(phase) * 24f
            EmoteStyle.SALTO_ESTELAR -> sin(phase * 1.4f) * 28f
            EmoteStyle.VICTORIA_PRO -> 12f
            EmoteStyle.FLEX_CYBER -> 10f
            EmoteStyle.NINJA_POSE -> 28f
            EmoteStyle.FUEGO_PRO -> 16f
            EmoteStyle.MENTE_FRIA -> 20f
            null -> when (animState) {
                CharacterAnimState.IDLE -> 2f
                CharacterAnimState.WALK -> sin(phase) * 26f
                CharacterAnimState.RUN -> sin(phase) * 44f
                CharacterAnimState.COMBAT -> 14f
                CharacterAnimState.VICTORY -> 8f
            }
            else -> 4f
        }
        val torsoPitch = when (activeEmote) {
            EmoteStyle.RISA_HOLO -> -10f + sin(phase) * 6f
            EmoteStyle.FLEX_CYBER -> -5f
            EmoteStyle.VICTORIA_PRO -> -6f
            EmoteStyle.BAILE_NEON -> sin(phase) * 6f
            EmoteStyle.CORONA_GG -> -3f
            EmoteStyle.DAB_HOLO -> 14f
            EmoteStyle.NINJA_POSE -> 16f
            EmoteStyle.FUEGO_PRO -> -8f + sin(phase) * 5f
            EmoteStyle.MENTE_FRIA -> -2f
            null -> when (animState) {
                CharacterAnimState.RUN -> 10f
                CharacterAnimState.COMBAT -> 4f
                CharacterAnimState.VICTORY -> -4f
                else -> 0f
            }
            else -> 0f
        }
        val leftArmPitch = when (activeEmote) {
            EmoteStyle.SALUDO -> -150f + sin(phase) * 18f
            EmoteStyle.VICTORIA_PRO -> -156f + sin(phase) * 10f
            EmoteStyle.BAILE_NEON -> -118f + sin(phase) * 40f
            EmoteStyle.FLEX_CYBER -> -112f + sin(phase) * 8f
            EmoteStyle.CORONA_GG -> -132f + sin(phase) * 6f
            EmoteStyle.RISA_HOLO -> -56f + sin(phase) * 10f
            EmoteStyle.APLAUSO_VIP -> -86f + sin(phase) * 10f
            EmoteStyle.SALTO_ESTELAR -> -146f + sin(phase) * 22f
            EmoteStyle.CORAZON_CYBER -> -128f + sin(phase) * 6f
            EmoteStyle.FUEGO_PRO -> -138f + sin(phase) * 14f
            EmoteStyle.PAZ_NEON -> -118f + sin(phase) * 8f
            EmoteStyle.DAB_HOLO -> -108f
            EmoteStyle.NINJA_POSE -> -76f
            EmoteStyle.MENTE_FRIA -> -58f + sin(phase) * 4f
            null -> when (animState) {
                CharacterAnimState.WALK -> -sin(phase) * 22f
                CharacterAnimState.RUN -> -sin(phase) * 40f
                CharacterAnimState.COMBAT -> -48f
                CharacterAnimState.VICTORY -> -144f + sin(phase) * 8f
                CharacterAnimState.IDLE -> if (skin.silhouette == SilhouetteStyle.NEKO_GIRL) -28f else -4f + sin(phase) * 3f
            }
        }
        val rightArmPitch = when (activeEmote) {
            EmoteStyle.SALUDO -> -12f
            EmoteStyle.VICTORIA_PRO -> -152f - sin(phase) * 10f
            EmoteStyle.BAILE_NEON -> -118f - sin(phase) * 40f
            EmoteStyle.FLEX_CYBER -> -112f - sin(phase) * 8f
            EmoteStyle.CORONA_GG -> -132f - sin(phase) * 6f
            EmoteStyle.RISA_HOLO -> -56f - sin(phase) * 10f
            EmoteStyle.APLAUSO_VIP -> -86f - sin(phase) * 10f
            EmoteStyle.SALTO_ESTELAR -> -146f - sin(phase) * 22f
            EmoteStyle.CORAZON_CYBER -> -128f - sin(phase) * 6f
            EmoteStyle.FUEGO_PRO -> -138f - sin(phase) * 14f
            EmoteStyle.PAZ_NEON -> -16f
            EmoteStyle.DAB_HOLO -> -132f
            EmoteStyle.NINJA_POSE -> 34f
            EmoteStyle.MENTE_FRIA -> -58f - sin(phase) * 4f
            null -> when (animState) {
                CharacterAnimState.WALK -> sin(phase) * 18f
                CharacterAnimState.RUN -> -22f + sin(phase) * 22f
                CharacterAnimState.COMBAT -> -80f + recoilKick * 16f
                CharacterAnimState.VICTORY -> -28f + sin(phase) * 5f
                CharacterAnimState.IDLE -> -16f + cos(phase) * 3f
            }
        }
        val leftArmRoll = when (activeEmote) {
            EmoteStyle.SALUDO -> -36f + sin(phase) * 14f
            EmoteStyle.FLEX_CYBER -> -46f
            EmoteStyle.APLAUSO_VIP -> 18f + sin(phase) * 20f
            EmoteStyle.BAILE_NEON -> -28f + cos(phase) * 20f
            EmoteStyle.CORAZON_CYBER -> 34f
            EmoteStyle.DAB_HOLO -> 46f
            EmoteStyle.FUEGO_PRO -> -26f + sin(phase) * 10f
            EmoteStyle.MENTE_FRIA -> -38f
            else -> if (skin.silhouette == SilhouetteStyle.NEKO_GIRL && animState == CharacterAnimState.IDLE) -22f else -8f
        }
        val rightArmRoll = when (activeEmote) {
            EmoteStyle.FLEX_CYBER -> 46f
            EmoteStyle.APLAUSO_VIP -> -18f - sin(phase) * 20f
            EmoteStyle.BAILE_NEON -> 28f - cos(phase) * 20f
            EmoteStyle.CORAZON_CYBER -> -34f
            EmoteStyle.DAB_HOLO -> 58f
            EmoteStyle.FUEGO_PRO -> 26f - sin(phase) * 10f
            EmoteStyle.MENTE_FRIA -> 38f
            else -> 8f
        }

        // Iconic chunky Roblox R15 proportions
        val legW = if (isCuteGirl) 0.21f else 0.24f
        val legD = if (isCuteGirl) 0.22f else 0.25f
        val legLen = 0.62f
        val hipX = if (isCuteGirl) 0.125f else 0.145f

        val torsoW = if (isCuteGirl) 0.48f else 0.56f
        val torsoH = 0.56f
        val torsoD = if (isCuteGirl) 0.26f else 0.30f
        val torsoY = 0.90f

        val armW = if (isCuteGirl) 0.19f else 0.23f
        val armD = if (isCuteGirl) 0.19f else 0.23f
        val armLen = 0.54f
        val shoulderX = torsoW * 0.5f + armW * 0.5f + 0.02f

        val headW = if (isCuteGirl) 0.47f else 0.49f
        val headH = 0.45f
        val headD = 0.41f
        val headY = torsoY + torsoH * 0.5f + headH * 0.5f + 0.01f

        // Root matrix
        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, worldX, worldY + bobY * scale, worldZ)
        Matrix.rotateM(rootMatrix, 0, -(yawDeg + emoteYawSpin), 0f, 1f, 0f)
        Matrix.scaleM(rootMatrix, 0, scale, scale, scale)

        fun drawLocalBox(
            mesh: MeshGeometry,
            lx: Float, ly: Float, lz: Float,
            sx: Float, sy: Float, sz: Float,
            rx: Float, ry: Float, rz: Float,
            cR: Float, cG: Float, cB: Float,
            eR: Float = 0f, eG: Float = 0f, eB: Float = 0f,
            alpha: Float = 1f
        ) {
            shader.use()
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, lx, ly, lz)
            if (ry != 0f) Matrix.rotateM(tempMatrix, 0, ry, 0f, 1f, 0f)
            if (rx != 0f) Matrix.rotateM(tempMatrix, 0, rx, 1f, 0f, 0f)
            if (rz != 0f) Matrix.rotateM(tempMatrix, 0, rz, 0f, 0f, 1f)
            Matrix.scaleM(tempMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            val bR = (cR + flash * 0.85f).coerceAtMost(1f)
            val bG = (cG + flash * 0.45f).coerceAtMost(1f)
            val bB = (cB + flash * 0.35f).coerceAtMost(1f)
            val emR = (eR * auraBoost + flash * 0.65f).coerceAtMost(1.8f)
            val emG = (eG * auraBoost + flash * 0.22f).coerceAtMost(1.8f)
            val emB = (eB * auraBoost + flash * 0.22f).coerceAtMost(1.8f)

            GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
            GLES20.glUniform4f(shader.uniform("uBaseColor"), bR, bG, bB, alpha)
            GLES20.glUniform3f(shader.uniform("uEmissiveColor"), emR, emG, emB)
            GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
            val isRing = mesh === ringMesh
            if (isRing) GLES20.glDisable(GLES20.GL_CULL_FACE)
            bindMesh(shader, mesh)
            if (isRing) GLES20.glEnable(GLES20.GL_CULL_FACE)
        }

        fun buildDecalMvp(lx: Float, ly: Float, lz: Float, sx: Float, sy: Float, rx: Float = 0f): FloatArray {
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, lx, ly, lz)
            if (rx != 0f) Matrix.rotateM(tempMatrix, 0, rx, 1f, 0f, 0f)
            Matrix.scaleM(tempMatrix, 0, sx, sy, 1f)
            Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
            val out = FloatArray(16)
            Matrix.multiplyMM(out, 0, vpMatrix, 0, modelMatrix, 0)
            return out
        }

        // Helper for chunky R15 legs & arms
        fun drawR15Limb(
            pivotX: Float, pivotY: Float,
            rotX: Float, rotZ: Float,
            len: Float, w: Float, d: Float,
            topR: Float, topG: Float, topB: Float,
            botR: Float, botG: Float, botB: Float,
            trimR: Float, trimG: Float, trimB: Float,
            isLeg: Boolean,
            leftGloveOverride: Boolean = false
        ) {
            val radX = rotX * (PI / 180.0).toFloat()
            val radZ = rotZ * (PI / 180.0).toFloat()
            val midY = -len * 0.5f * cos(radX) * cos(radZ)
            val midZ = len * 0.5f * sin(radX)
            val midX = len * 0.5f * sin(radZ)
            val botY = -len * 0.78f * cos(radX) * cos(radZ)
            val botZ = len * 0.78f * sin(radX)
            val botX = len * 0.78f * sin(radZ)

            // Main blocky sleeve / pant
            drawLocalBox(cubeMesh, pivotX + midX, pivotY + midY, midZ, w, len, d, rotX, 0f, rotZ, topR, topG, topB)
            // Hand / shoe cuff block
            if (isLeg) {
                // Chunky Roblox sneaker/boot base + glowing sole strip
                drawLocalBox(cubeMesh, pivotX + botX, pivotY + botY, botZ - 0.028f, w * 1.07f, len * 0.34f, d * 1.24f, rotX, 0f, rotZ, botR, botG, botB)
                drawLocalBox(cubeMesh, pivotX + botX, pivotY + botY - len * 0.14f, botZ - 0.028f, w * 1.11f, 0.045f, d * 1.28f, rotX, 0f, rotZ, trimR, trimG, trimB, trimR * 0.55f, trimG * 0.55f, trimB * 0.55f)
            } else {
                // Hand / glove block
                val hR = if (leftGloveOverride) sR else botR
                val hG = if (leftGloveOverride) sG else botG
                val hB = if (leftGloveOverride) sB else botB
                val hER = if (leftGloveOverride) sR * 0.35f else 0f
                val hEG = if (leftGloveOverride) sG * 0.35f else 0f
                val hEB = if (leftGloveOverride) sB * 0.35f else 0f
                drawLocalBox(cubeMesh, pivotX + botX, pivotY + botY, botZ, w * 1.02f, len * 0.28f, d * 1.02f, rotX, 0f, rotZ, hR, hG, hB, hER, hEG, hEB)
                // Wrist cuff trim
                drawLocalBox(cubeMesh, pivotX + botX * 0.85f, pivotY + botY * 0.85f, botZ * 0.85f, w * 1.08f, 0.055f, d * 1.08f, rotX, 0f, rotZ, trimR, trimG, trimB, trimR * 0.38f, trimG * 0.38f, trimB * 0.38f)
            }
        }

        // 1. Legs & Boots
        val pantsColor = when (skin.silhouette) {
            SilhouetteStyle.NEKO_GIRL, SilhouetteStyle.HIKARI -> Triple(0.95f, 0.94f, 0.98f)
            SilhouetteStyle.ANGEL_DIVINE, SilhouetteStyle.GALAXY_MASTER -> Triple(0.92f, 0.94f, 0.99f)
            SilhouetteStyle.SHADOW_GIRL -> Triple(0.11f, 0.08f, 0.19f)
            SilhouetteStyle.KITSUNE, SilhouetteStyle.SOUL_REAPER -> Triple(0.09f, 0.09f, 0.13f)
            else -> Triple(0.10f, 0.10f, 0.15f)
        }
        val bootColor = when (skin.silhouette) {
            SilhouetteStyle.NEKO_GIRL, SilhouetteStyle.HIKARI -> Triple(0.96f, 0.96f, 1.0f)
            SilhouetteStyle.IZUMI, SilhouetteStyle.ANGEL_DIVINE, SilhouetteStyle.GALAXY_MASTER -> Triple(0.92f, 0.95f, 1.0f)
            else -> Triple(0.12f, 0.11f, 0.18f)
        }
        val showBareThighs = isCuteGirl
        val legTopR = if (showBareThighs) skR else pantsColor.first
        val legTopG = if (showBareThighs) skG else pantsColor.second
        val legTopB = if (showBareThighs) skB else pantsColor.third

        drawR15Limb(-hipX, legLen, legSwing, -1f, legLen, legW, legD, legTopR, legTopG, legTopB, bootColor.first, bootColor.second, bootColor.third, sR, sG, sB, isLeg = true)
        drawR15Limb(hipX, legLen, -legSwing, 1f, legLen, legW, legD, legTopR, legTopG, legTopB, bootColor.first, bootColor.second, bootColor.third, aR, aG, aB, isLeg = true)

        // Thigh-high boots/leg warmers for girl silhouettes
        if (isCuteGirl) {
            val sockR = if (skin.silhouette == SilhouetteStyle.SHADOW_GIRL) 0.10f else 0.96f
            val sockG = if (skin.silhouette == SilhouetteStyle.SHADOW_GIRL) 0.07f else 0.95f
            val sockB = if (skin.silhouette == SilhouetteStyle.SHADOW_GIRL) 0.18f else 0.99f
            drawLocalBox(cubeMesh, -hipX, 0.25f, 0f, legW * 1.08f, 0.34f, legD * 1.08f, legSwing, 0f, -1f, sockR, sockG, sockB)
            drawLocalBox(cubeMesh, hipX, 0.25f, 0f, legW * 1.08f, 0.34f, legD * 1.08f, -legSwing, 0f, 1f, sockR, sockG, sockB)
        }

        // 2. Torso Block + Crisp Procedural Front Outfit Decal
        drawLocalBox(cubeMesh, 0f, torsoY, 0f, torsoW, torsoH, torsoD, torsoPitch, 0f, 0f, pR, pG, pB)
        val torsoDecalMvp = buildDecalMvp(0f, torsoY, -torsoD * 0.5f - 0.004f, torsoW * 0.99f, torsoH * 0.99f, torsoPitch)
        skinTextures.drawTorsoDecal(torsoDecalMvp, skin, flash)

        // 3. Lower Outfit Layers (pleated skirts, flared kimono/haori tails, tactical belt flaps)
        when (skin.silhouette) {
            SilhouetteStyle.NEKO_GIRL, SilhouetteStyle.SHADOW_GIRL, SilhouetteStyle.HIKARI,
            SilhouetteStyle.FROST_QUEEN, SilhouetteStyle.SAKURA_WITCH -> {
                val skirtR = when (skin.silhouette) {
                    SilhouetteStyle.NEKO_GIRL -> 0.98f
                    SilhouetteStyle.HIKARI -> 0.94f
                    SilhouetteStyle.FROST_QUEEN -> 0.91f
                    else -> pR
                }
                val skirtG = when (skin.silhouette) {
                    SilhouetteStyle.NEKO_GIRL -> 0.93f
                    SilhouetteStyle.HIKARI -> 0.97f
                    SilhouetteStyle.FROST_QUEEN -> 0.96f
                    else -> pG
                }
                val skirtB = when (skin.silhouette) {
                    SilhouetteStyle.NEKO_GIRL -> 0.98f
                    SilhouetteStyle.HIKARI, SilhouetteStyle.FROST_QUEEN -> 1.0f
                    else -> pB
                }
                drawLocalBox(cubeMesh, 0f, 0.58f, 0f, torsoW * 1.12f, 0.22f, torsoD * 1.24f, 0f, 0f, 0f, skirtR, skirtG, skirtB)
                drawLocalBox(cubeMesh, 0f, 0.48f, 0f, torsoW * 1.18f, 0.045f, torsoD * 1.32f, 0f, 0f, 0f, sR, sG, sB, sR * 0.48f, sG * 0.48f, sB * 0.48f)
            }
            SilhouetteStyle.KITSUNE, SilhouetteStyle.SOUL_REAPER -> {
                // Wide kimono haori lower panels cleanly flaring out left & right
                val sway = sin(phase) * (if (animState == CharacterAnimState.RUN) 12f else 3f)
                drawLocalBox(cubeMesh, -0.22f, 0.46f, 0.03f, 0.24f, 0.42f, 0.28f, sway, 0f, -10f, pR, pG, pB)
                drawLocalBox(cubeMesh, 0.22f, 0.46f, 0.03f, 0.24f, 0.42f, 0.28f, sway, 0f, 10f, pR, pG, pB)
                drawLocalBox(cubeMesh, 0f, 0.62f, -0.155f, torsoW * 1.04f, 0.11f, 0.05f, 0f, 0f, 0f, sR, sG, sB, sR * 0.35f, sG * 0.35f, sB * 0.35f)
            }
            SilhouetteStyle.SENPAI_DARK, SilhouetteStyle.DEMON_KING -> {
                // Sleek crimson-lined coat tails flaring cleanly behind knees
                val sway = sin(phase) * 5f + (if (animState == CharacterAnimState.RUN) 18f else 6f)
                drawLocalBox(cubeMesh, -0.18f, 0.46f, 0.14f, 0.22f, 0.42f, 0.07f, sway, 0f, -8f, pR, pG, pB)
                drawLocalBox(cubeMesh, 0.18f, 0.46f, 0.14f, 0.22f, 0.42f, 0.07f, sway, 0f, 8f, pR, pG, pB)
                drawLocalBox(cubeMesh, -0.18f, 0.27f, 0.16f, 0.23f, 0.045f, 0.075f, sway, 0f, -8f, sR, sG, sB, sR * 0.7f, sG * 0.7f, sB * 0.7f)
                drawLocalBox(cubeMesh, 0.18f, 0.27f, 0.16f, 0.23f, 0.045f, 0.075f, sway, 0f, 8f, sR, sG, sB, sR * 0.7f, sG * 0.7f, sB * 0.7f)
            }
            SilhouetteStyle.RAYO_STORM -> {
                // Gold belt + hip chain accent
                drawLocalBox(cubeMesh, 0f, 0.62f, -0.155f, torsoW * 1.05f, 0.07f, 0.05f, 0f, 0f, 0f, sR, sG, sB, sR * 0.5f, sG * 0.5f, sB * 0.5f)
            }
            SilhouetteStyle.VOID_EMPEROR, SilhouetteStyle.KING_CHAOS, SilhouetteStyle.ANGEL_DIVINE,
            SilhouetteStyle.FROST_SPECTER, SilhouetteStyle.GALAXY_MASTER, SilhouetteStyle.DRAGON_TYRANT,
            SilhouetteStyle.NEON_PRINCE -> {
                // Mythic imperial coat tails with glowing edge trim
                val sway = sin(phase) * 5f + (if (animState == CharacterAnimState.RUN) 18f else 7f)
                drawLocalBox(cubeMesh, -0.20f, 0.45f, 0.14f, 0.23f, 0.46f, 0.07f, sway, 0f, -10f, pR, pG, pB)
                drawLocalBox(cubeMesh, 0.20f, 0.45f, 0.14f, 0.23f, 0.46f, 0.07f, sway, 0f, 10f, pR, pG, pB)
                drawLocalBox(cubeMesh, -0.20f, 0.24f, 0.16f, 0.24f, 0.05f, 0.08f, sway, 0f, -10f, sR, sG, sB, sR * 0.8f, sG * 0.8f, sB * 0.8f)
                drawLocalBox(cubeMesh, 0.20f, 0.24f, 0.16f, 0.24f, 0.05f, 0.08f, sway, 0f, 10f, sR, sG, sB, sR * 0.8f, sG * 0.8f, sB * 0.8f)
            }
            else -> Unit
        }

        // High jacket collar framing shoulders (strictly behind/sides, never covering face!)
        if (!isCuteGirl) {
            drawLocalBox(cubeMesh, 0f, torsoY + torsoH * 0.5f + 0.03f, 0.09f, torsoW * 0.94f, 0.11f, 0.16f, -8f, 0f, 0f, pR * 1.05f, pG * 1.05f, pB * 1.05f, sR * 0.22f, sG * 0.22f, sB * 0.22f)
        }

        // 4. Chunky R15 Arms + Sleeves
        val armSleeveR = if (skin.silhouette == SilhouetteStyle.DEMON_KING) skR else if (skin.silhouette == SilhouetteStyle.NEKO_GIRL || skin.silhouette == SilhouetteStyle.HIKARI || skin.silhouette == SilhouetteStyle.KITSUNE) pR else pR
        val armSleeveG = if (skin.silhouette == SilhouetteStyle.DEMON_KING) skG else pG
        val armSleeveB = if (skin.silhouette == SilhouetteStyle.DEMON_KING) skB else pB
        val armWFinal = if (skin.silhouette == SilhouetteStyle.KITSUNE || skin.silhouette == SilhouetteStyle.SOUL_REAPER) armW * 1.18f else armW
        drawR15Limb(-shoulderX, torsoY + 0.22f, leftArmPitch, leftArmRoll, armLen, armWFinal, armD, armSleeveR, armSleeveG, armSleeveB, skR, skG, skB, sR, sG, sB, isLeg = false)
        drawR15Limb(shoulderX, torsoY + 0.22f, rightArmPitch, rightArmRoll, armLen, armWFinal, armD, armSleeveR, armSleeveG, armSleeveB, skR, skG, skB, aR, aG, aB, isLeg = false, leftGloveOverride = skin.silhouette == SilhouetteStyle.SENPAI_DARK)

        // Subtle shoulder armor on armored skins
        if (skin.silhouette == SilhouetteStyle.DEMON_KING || skin.silhouette == SilhouetteStyle.CYBER_BOY || skin.silhouette == SilhouetteStyle.SENPAI_DARK) {
            drawLocalBox(cubeMesh, -shoulderX, torsoY + 0.24f, 0f, armW * 1.12f, 0.12f, armD * 1.15f, torsoPitch, 0f, 10f, pR, pG, pB, sR * 0.35f, sG * 0.35f, sB * 0.35f)
            drawLocalBox(cubeMesh, shoulderX, torsoY + 0.24f, 0f, armW * 1.12f, 0.12f, armD * 1.15f, torsoPitch, 0f, -10f, pR, pG, pB, sR * 0.35f, sG * 0.35f, sB * 0.35f)
        }

        // Equipped Weapon (held cleanly on right hand; kept compact in IDLE so silhouette stays iconic)
        val showWeaponProminent = animState == CharacterAnimState.COMBAT || animState == CharacterAnimState.RUN
        if (showWeaponProminent || activeEmote == null) {
            val wHandX = shoulderX + 0.08f
            val wHandY = if (showWeaponProminent) 1.06f else 0.78f
            val wHandZ = if (showWeaponProminent) -0.44f + recoilKick * 0.15f else -0.24f
            val wPitch = if (showWeaponProminent) 0f else -36f
            val wLength = when (weapon.id) {
                "neon_railgun" -> 0.92f
                "solar_cannon" -> 0.78f
                "plasma_smg" -> 0.50f
                else -> 0.68f
            } * if (showWeaponProminent) 1.0f else 0.72f
            val wThickness = if (weapon.id == "solar_cannon") 0.14f else 0.095f
            drawLocalBox(cubeMesh, wHandX, wHandY, wHandZ, wThickness, wThickness * 1.1f, wLength, wPitch, 0f, 0f, 0.13f, 0.15f, 0.24f)
            drawLocalBox(cubeMesh, wHandX, wHandY + 0.032f, wHandZ - 0.04f, wThickness * 0.62f, 0.04f, wLength * 0.92f, wPitch, 0f, 0f, wR, wG, wB, wR * 1.0f, wG * 1.0f, wB * 1.0f)
            if (muzzleFlash > 0.05f) {
                drawLocalBox(
                    diamondMesh,
                    wHandX, wHandY + 0.02f, wHandZ - wLength * 0.56f,
                    0.22f + muzzleFlash * 0.22f, 0.22f + muzzleFlash * 0.22f, 0.22f + muzzleFlash * 0.22f,
                    0f, timeSec * 180f, 0f,
                    1f, 0.95f, 0.65f, 1.3f, 1.0f, 0.5f, 0.95f
                )
            }
        }

        // 5. Head Cube + CRISP ANIME FACE DECAL (100% unobstructed!)
        drawLocalBox(cubeMesh, 0f, headY, 0f, headW, headH, headD, torsoPitch * 0.18f, 0f, 0f, skR, skG, skB)
        val faceDecalMvp = buildDecalMvp(0f, headY, -headD * 0.5f - 0.005f, headW * 0.99f, headH * 0.99f, torsoPitch * 0.18f)
        skinTextures.drawFaceDecal(faceDecalMvp, skin, flash)

        // 6. Layered Non-Occluding Roblox-Style Anime Hair (strictly ABOVE and framing sides/back!)
        val topHairY = headY + headH * 0.5f + 0.05f
        // Main top crown cap
        drawLocalBox(cubeMesh, 0f, topHairY, 0.02f, headW * 1.10f, 0.17f, headD * 1.12f, 0f, 0f, 0f, hR, hG, hB)
        // High forehead bangs sitting ABOVE the eyes (y >= headY + 0.15f)
        drawLocalBox(cubeMesh, -0.14f, headY + 0.20f, -headD * 0.52f, 0.14f, 0.12f, 0.09f, 8f, 0f, 14f, hR, hG, hB)
        drawLocalBox(cubeMesh, 0.0f, headY + 0.21f, -headD * 0.53f, 0.13f, 0.11f, 0.09f, 10f, 0f, -4f, hR, hG, hB)
        drawLocalBox(cubeMesh, 0.14f, headY + 0.20f, -headD * 0.52f, 0.14f, 0.12f, 0.09f, 8f, 0f, -14f, hR, hG, hB)
        // Spiky crown tufts
        drawLocalBox(cubeMesh, -0.16f, topHairY + 0.11f, -0.02f, 0.15f, 0.14f, 0.16f, -14f, 0f, 24f, hR, hG, hB)
        drawLocalBox(cubeMesh, 0.16f, topHairY + 0.11f, -0.02f, 0.15f, 0.14f, 0.16f, -14f, 0f, -24f, hR, hG, hB)
        drawLocalBox(cubeMesh, 0f, topHairY + 0.14f, 0.04f, 0.18f, 0.15f, 0.18f, -18f, 0f, 0f, hR, hG, hB)
        // Full back hair cap
        drawLocalBox(cubeMesh, 0f, headY + 0.02f, headD * 0.52f, headW * 1.12f, headH * 1.06f, 0.14f, 6f, 0f, 0f, hR, hG, hB)
        // Side hair framing cheeks (outside face bounds so eyes stay crystal clear)
        drawLocalBox(cubeMesh, -(headW * 0.53f), headY + 0.02f, -0.02f, 0.10f, headH * 0.92f, 0.24f, 0f, 0f, 6f, hR, hG, hB)
        drawLocalBox(cubeMesh, headW * 0.53f, headY + 0.02f, -0.02f, 0.10f, headH * 0.92f, 0.24f, 0f, 0f, -6f, hR, hG, hB)

        // Flowing long hair for female silhouettes
        if (isCuteGirl) {
            val hairSway = sin(phase * 0.7f) * 6f + (if (animState == CharacterAnimState.RUN) 20f else 5f)
            drawLocalBox(cubeMesh, 0f, headY - 0.36f, headD * 0.56f, headW * 1.18f, 0.74f, 0.12f, hairSway, 0f, 0f, hR, hG, hB)
            drawLocalBox(cubeMesh, -0.26f, headY - 0.22f, 0.02f, 0.11f, 0.48f, 0.16f, 4f, 0f, 8f, hR, hG, hB)
            drawLocalBox(cubeMesh, 0.26f, headY - 0.22f, 0.02f, 0.11f, 0.48f, 0.16f, 4f, 0f, -8f, hR, hG, hB)
        }

        // 7. Signature 3D Accessories & Clean Depth-Masked Orbiting Aura Effects per Skin
        GLES20.glDepthMask(false)
        when (skin.silhouette) {
            SilhouetteStyle.SENPAI_DARK -> {
                for (i in 0..3) {
                    val ang = timeSec * 2.2f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 0.78f + sin(timeSec * 3.4f + i) * 0.24f + i * 0.08f, sin(ang) * 0.34f, 0.065f, 0.14f, 0.065f, 0f, ang * 57f, 16f, sR, sG, sB, sR * 1.25f, sG * 0.38f, sB * 0.28f, 0.88f)
                }
            }
            SilhouetteStyle.NEKO_GIRL -> {
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.16f, -0.02f, 0.11f, 0.17f, 0.07f, 0f, 0f, 16f, 0.98f, 0.95f, 1.0f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.16f, -0.02f, 0.11f, 0.17f, 0.07f, 0f, 0f, -16f, 0.98f, 0.95f, 1.0f)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.15f, -0.055f, 0.06f, 0.10f, 0.04f, 0f, 0f, 16f, sR, sG, sB, sR * 1.1f, sG * 0.6f, sB * 0.9f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.15f, -0.055f, 0.06f, 0.10f, 0.04f, 0f, 0f, -16f, sR, sG, sB, sR * 1.1f, sG * 0.6f, sB * 0.9f)
                GLES20.glDepthMask(false)
                for (i in 0..2) {
                    val ang = timeSec * 1.5f + i * 2.1f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 1.15f + sin(timeSec * 2.8f + i) * 0.20f, sin(ang) * 0.25f, 0.075f, 0.075f, 0.05f, 0f, timeSec * 70f, 0f, sR, sG, sB, sR * 1.3f, sG * 0.8f, sB * 1.2f, 0.90f)
                }
            }
            SilhouetteStyle.IZUMI -> {
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -(headW * 0.58f), headY + 0.01f, 0f, 0.08f, 0.18f, 0.16f, 0f, 0f, 0f, sR, sG, sB, sR * 0.95f, sG * 0.95f, sB * 1.2f)
                drawLocalBox(cubeMesh, headW * 0.58f, headY + 0.01f, 0f, 0.08f, 0.18f, 0.16f, 0f, 0f, 0f, sR, sG, sB, sR * 0.95f, sG * 0.95f, sB * 1.2f)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.08f, 0f, headW * 1.20f, 0.055f, 0.09f, 0f, 0f, 0f, sR, sG, sB, sR * 0.7f, sG * 0.85f, sB * 1.1f)
                GLES20.glDepthMask(false)
                // Clean slim horizontal energy aura ring + 3 floating electric orbs
                drawLocalBox(ringMesh, 0f, 0.62f, 0f, 0.66f, 1f, 0.66f, 6f, timeSec * 68f, 0f, aR, aG, aB, aR * 1.15f, aG * 1.15f, aB * 1.25f, 0.55f)
                for (i in 0..2) {
                    val ang = timeSec * 2.1f + i * 2.094f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 1.05f + sin(timeSec * 3.0f + i) * 0.18f, sin(ang) * 0.30f, 0.06f, 0.10f, 0.06f, 0f, ang * 57f, 0f, aR, aG, aB, aR * 1.2f, aG * 1.2f, aB * 1.4f, 0.85f)
                }
            }
            SilhouetteStyle.KITSUNE -> {
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.22f, -0.01f, 0.12f, 0.26f, 0.08f, -6f, 0f, 14f, 0.98f, 0.97f, 0.99f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.22f, -0.01f, 0.12f, 0.26f, 0.08f, -6f, 0f, -14f, 0.98f, 0.97f, 0.99f)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.20f, -0.045f, 0.06f, 0.17f, 0.04f, -6f, 0f, 14f, sR, sG, sB, sR * 1.1f, sG * 0.3f, sB * 0.3f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.20f, -0.045f, 0.06f, 0.17f, 0.04f, -6f, 0f, -14f, sR, sG, sB, sR * 1.1f, sG * 0.3f, sB * 0.3f)
                drawLocalBox(cubeMesh, 0.04f, 1.12f, 0.20f, 0.06f, 1.18f, 0.04f, 0f, 0f, -34f, 0.16f, 0.10f, 0.12f, sR * 0.65f, sG * 0.2f, sB * 0.2f)
                GLES20.glDepthMask(false)
                for (i in 0..2) {
                    val ang = timeSec * 1.7f + i * 2.094f
                    drawLocalBox(diamondMesh, cos(ang) * 0.58f, 1.05f + sin(timeSec * 2.8f + i) * 0.22f, sin(ang) * 0.35f, 0.07f, 0.095f, 0.03f, 20f, timeSec * 100f, 28f, sR, sG, sB, sR * 1.2f, sG * 0.35f, sB * 0.25f, 0.88f)
                }
            }
            SilhouetteStyle.CYBER_BOY -> {
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -0.04f, 1.10f, 0.20f, 0.06f, 1.16f, 0.04f, 0f, 0f, 34f, 0.16f, 0.12f, 0.28f, sR * 0.8f, sG * 0.4f, sB * 1.1f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.64f, 0f, 0.68f, 1f, 0.68f, -8f, -timeSec * 62f, 0f, sR, sG, sB, sR * 1.2f, sG * 0.7f, sB * 1.4f, 0.52f)
            }
            SilhouetteStyle.SHADOW_GIRL -> {
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -0.17f, topHairY + 0.18f, -0.01f, 0.065f, 0.24f, 0.065f, -10f, 0f, 24f, aR, aG, aB, aR * 1.2f, aG * 0.5f, aB * 1.3f)
                drawLocalBox(cubeMesh, 0.17f, topHairY + 0.18f, -0.01f, 0.065f, 0.24f, 0.065f, -10f, 0f, -24f, aR, aG, aB, aR * 1.2f, aG * 0.5f, aB * 1.3f)
                GLES20.glDepthMask(false)
                for (i in 0..2) {
                    val ang = timeSec * 1.9f + i * 2.094f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 1.0f + sin(timeSec * 3.0f + i) * 0.18f, sin(ang) * 0.30f, 0.065f, 0.13f, 0.065f, 0f, ang * 57f, 0f, sR, sG, sB, sR * 1.2f, sG * 0.5f, sB * 1.4f, 0.85f)
                }
            }
            SilhouetteStyle.DEMON_KING -> {
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -0.18f, topHairY + 0.20f, -0.01f, 0.08f, 0.30f, 0.08f, -12f, 0f, 22f, sR, sG, sB, sR * 1.25f, sG * 0.4f, sB * 0.25f)
                drawLocalBox(cubeMesh, 0.18f, topHairY + 0.20f, -0.01f, 0.08f, 0.30f, 0.08f, -12f, 0f, -22f, sR, sG, sB, sR * 1.25f, sG * 0.4f, sB * 0.25f)
                GLES20.glDepthMask(false)
                drawLocalBox(diamondMesh, -0.50f, 1.22f + sin(timeSec * 3.0f) * 0.07f, 0.18f, 0.11f, 0.24f, 0.09f, 0f, timeSec * 85f, 16f, sR, sG, sB, sR * 1.3f, sG * 0.4f, sB * 0.2f, 0.86f)
                drawLocalBox(diamondMesh, 0.50f, 1.22f - sin(timeSec * 3.0f) * 0.07f, 0.18f, 0.11f, 0.24f, 0.09f, 0f, -timeSec * 85f, -16f, aR, aG, aB, aR * 1.3f, aG * 0.6f, aB * 0.25f, 0.86f)
            }
            SilhouetteStyle.HIKARI -> {
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.16f, -0.01f, 0.14f, 0.16f, 0.06f, 0f, 0f, 26f, sR, sG, sB, sR * 0.85f, sG * 1.1f, sB * 1.3f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.16f, -0.01f, 0.14f, 0.16f, 0.06f, 0f, 0f, -26f, sR, sG, sB, sR * 0.85f, sG * 1.1f, sB * 1.3f)
                GLES20.glDepthMask(false)
                for (i in 0..2) {
                    val ang = timeSec * 1.8f + i * 2.1f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 1.26f + sin(timeSec * 3.2f + i) * 0.14f, sin(ang) * 0.26f, 0.085f, 0.065f, 0.03f, 0f, timeSec * 75f, sin(timeSec * 7f) * 20f, aR, aG, aB, aR * 1.2f, aG * 1.3f, aB * 1.4f, 0.88f)
                }
            }
            SilhouetteStyle.SOUL_REAPER -> {
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0.02f, 1.14f, 0.20f, 0.06f, 1.22f, 0.04f, 0f, 0f, -34f, 0.10f, 0.10f, 0.16f, sR * 0.7f, sG * 0.4f, sB * 1.0f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.58f, 0f, 0.74f, 1f, 0.74f, 8f, timeSec * 78f, 0f, 0.34f, 0.18f, 0.62f, 0.46f, 0.22f, 0.85f, 0.55f)
            }
            SilhouetteStyle.RAYO_STORM -> {
                for (i in 0..3) {
                    val ang = timeSec * 2.6f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.54f, 0.86f + sin(timeSec * 5.0f + i) * 0.22f + i * 0.07f, sin(ang) * 0.30f, 0.055f, 0.20f, 0.045f, 0f, 0f, 22f - i * 14f, sR, sG, sB, sR * 1.4f, sG * 1.15f, sB * 0.25f, 0.90f)
                }
            }
            SilhouetteStyle.FROST_QUEEN -> {
                // Crystalline ice crown + orbiting glacial shards
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.22f, -0.06f, 0.09f, 0.22f, 0.06f, 0f, 0f, 0f, sR, sG, sB, aR * 1.2f, aG * 1.3f, aB * 1.4f)
                drawLocalBox(diamondMesh, -0.15f, topHairY + 0.16f, -0.04f, 0.07f, 0.15f, 0.05f, 0f, 0f, 18f, aR, aG, aB, sR * 1.1f, sG * 1.2f, sB * 1.4f)
                drawLocalBox(diamondMesh, 0.15f, topHairY + 0.16f, -0.04f, 0.07f, 0.15f, 0.05f, 0f, 0f, -18f, aR, aG, aB, sR * 1.1f, sG * 1.2f, sB * 1.4f)
                GLES20.glDepthMask(false)
                for (i in 0..3) {
                    val ang = timeSec * 1.4f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.60f, 1.02f + sin(timeSec * 2.5f + i) * 0.18f, sin(ang) * 0.34f, 0.07f, 0.16f, 0.05f, 0f, ang * 57f, 10f, aR, aG, aB, sR * 1.1f, sG * 1.25f, sB * 1.4f, 0.85f)
                }
            }
            SilhouetteStyle.GOLDEN_PHARAOH -> {
                // Royal Egyptian sun-disc crown + golden collar ring
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.10f, 0f, headW * 1.18f, 0.09f, headD * 1.16f, 0f, 0f, 0f, sR, sG, sB, sR * 0.9f, sG * 0.72f, sB * 0.18f)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.28f, -0.02f, 0.14f, 0.14f, 0.07f, 0f, timeSec * 55f, 0f, aR, aG, aB, 1.3f, 1.05f, 0.25f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.62f, 0f, 0.72f, 1f, 0.72f, 0f, timeSec * 50f, 0f, sR, sG, sB, 1.2f, 0.92f, 0.22f, 0.60f)
            }
            SilhouetteStyle.CYBER_NINJA -> {
                // Twin dorsal emerald plasma katanas + headband tails
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -0.06f, 1.14f, 0.20f, 0.055f, 1.16f, 0.04f, 0f, 0f, -36f, 0.12f, 0.16f, 0.22f, sR * 0.95f, sG * 1.2f, sB * 0.6f)
                drawLocalBox(cubeMesh, 0.06f, 1.14f, 0.20f, 0.055f, 1.16f, 0.04f, 0f, 0f, 36f, 0.12f, 0.16f, 0.22f, sR * 0.95f, sG * 1.2f, sB * 0.6f)
                drawLocalBox(cubeMesh, 0f, headY + 0.15f, headD * 0.56f, 0.28f, 0.07f, 0.22f, -20f + sin(phase) * 8f, 0f, 0f, sR, sG, sB, sR * 0.8f, sG * 1.0f, sB * 0.5f)
            }
            SilhouetteStyle.SAKURA_WITCH -> {
                // Oversized cute tilted witch hat + orbiting pink sakura petals
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.09f, 0f, headW * 1.48f, 0.06f, headD * 1.42f, -6f, 0f, 6f, pR, pG, pB, sR * 0.35f, sG * 0.18f, sB * 0.28f)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.30f, 0.02f, 0.22f, 0.30f, 0.22f, -10f, 0f, 10f, pR, pG, pB, sR * 0.25f, sG * 0.15f, sB * 0.22f)
                GLES20.glDepthMask(false)
                for (i in 0..3) {
                    val ang = timeSec * 1.6f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.60f, 1.10f + sin(timeSec * 2.8f + i) * 0.20f, sin(ang) * 0.32f, 0.07f, 0.07f, 0.03f, 20f, timeSec * 80f, 18f, sR, sG, sB, sR * 1.2f, sG * 0.8f, sB * 1.1f, 0.90f)
                }
            }
            SilhouetteStyle.MECHA_TITAN -> {
                // Angular cobalt/orange robot antenna ears + floating thruster diamonds
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -(headW * 0.58f), headY + 0.12f, 0f, 0.07f, 0.32f, 0.09f, -10f, 0f, 8f, sR, sG, sB, sR * 0.9f, sG * 0.5f, sB * 0.15f)
                drawLocalBox(cubeMesh, headW * 0.58f, headY + 0.12f, 0f, 0.07f, 0.32f, 0.09f, -10f, 0f, -8f, sR, sG, sB, sR * 0.9f, sG * 0.5f, sB * 0.15f)
                drawLocalBox(cubeMesh, -0.18f, 1.02f, 0.22f, 0.16f, 0.34f, 0.14f, 8f, 0f, -10f, pR, pG, pB, aR * 0.5f, aG * 0.8f, aB * 1.0f)
                drawLocalBox(cubeMesh, 0.18f, 1.02f, 0.22f, 0.16f, 0.34f, 0.14f, 8f, 0f, 10f, pR, pG, pB, aR * 0.5f, aG * 0.8f, aB * 1.0f)
                GLES20.glDepthMask(false)
                drawLocalBox(diamondMesh, -0.18f, 0.78f, 0.26f, 0.08f, 0.16f + pulse * 0.04f, 0.08f, 0f, 0f, 0f, sR, sG, sB, 1.3f, 0.65f, 0.18f, 0.85f)
                drawLocalBox(diamondMesh, 0.18f, 0.78f, 0.26f, 0.08f, 0.16f + pulse * 0.04f, 0.08f, 0f, 0f, 0f, sR, sG, sB, 1.3f, 0.65f, 0.18f, 0.85f)
            }
            SilhouetteStyle.TOXIC_PUNK -> {
                // Bold neon-green punk mohawk spikes + orbiting radioactive emerald sparks
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.20f, -0.06f, 0.10f, 0.22f, 0.14f, 14f, 0f, 0f, sR, sG, sB, sR * 0.8f, sG * 1.2f, sB * 0.2f)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.24f, 0.06f, 0.10f, 0.22f, 0.14f, -12f, 0f, 0f, sR, sG, sB, sR * 0.8f, sG * 1.2f, sB * 0.2f)
                GLES20.glDepthMask(false)
                for (i in 0..2) {
                    val ang = timeSec * 2.4f + i * 2.094f
                    drawLocalBox(diamondMesh, cos(ang) * 0.56f, 0.96f + sin(timeSec * 4.0f + i) * 0.22f, sin(ang) * 0.30f, 0.07f, 0.13f, 0.07f, 0f, ang * 57f, 0f, sR, sG, sB, sR * 1.1f, sG * 1.3f, sB * 0.25f, 0.88f)
                }
            }
            SilhouetteStyle.RYU -> {
                // Iconic starter warrior headband + flowing crimson tail ribbons
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, headY + 0.14f, 0f, headW * 1.08f, 0.08f, headD * 1.08f, 0f, 0f, 0f, aR, aG, aB, aR * 0.6f, aG * 0.2f, aB * 0.2f)
                drawLocalBox(cubeMesh, -0.08f, headY + 0.12f, headD * 0.56f, 0.09f, 0.06f, 0.28f, -18f + sin(phase) * 7f, -14f, 0f, aR, aG, aB, aR * 0.4f, aG * 0.15f, aB * 0.15f)
                drawLocalBox(cubeMesh, 0.08f, headY + 0.12f, headD * 0.56f, 0.09f, 0.06f, 0.24f, -14f - sin(phase) * 7f, 14f, 0f, aR, aG, aB, aR * 0.4f, aG * 0.15f, aB * 0.15f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.56f, 0f, 0.60f, 1f, 0.60f, 0f, timeSec * 48f, 0f, sR, sG, sB, sR * 0.9f, sG * 1.0f, sB * 1.2f, 0.35f)
            }
            SilhouetteStyle.KAMI -> {
                // Clean tactical starter scarf + soft teal cyber-clip
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, torsoY + torsoH * 0.48f, 0f, torsoW * 1.08f, 0.11f, torsoD * 1.18f, 0f, 0f, 0f, sR, sG, sB, sR * 0.35f, sG * 0.65f, sB * 0.65f)
                drawLocalBox(cubeMesh, 0.12f, torsoY + 0.18f, torsoD * 0.58f, 0.12f, 0.34f, 0.06f, 10f + sin(phase) * 4f, 0f, 8f, sR, sG, sB, sR * 0.3f, sG * 0.6f, sB * 0.6f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.56f, 0f, 0.60f, 1f, 0.60f, 0f, -timeSec * 48f, 0f, aR, aG, aB, aR * 0.8f, aG * 1.1f, aB * 1.1f, 0.35f)
            }
            SilhouetteStyle.CRIMSON_EMPEROR -> {
                // Ultra-rare red spiked blood crown + dual orbiting ruby sigils + crimson royal ring
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.10f, 0f, headW * 1.14f, 0.08f, headD * 1.14f, 0f, 0f, 0f, sR, sG, sB, sR * 1.2f, sG * 0.18f, sB * 0.25f)
                for (i in -1..1) {
                    drawLocalBox(diamondMesh, i * 0.15f, topHairY + if (i == 0) 0.28f else 0.22f, -0.05f, 0.07f, if (i == 0) 0.24f else 0.17f, 0.06f, 0f, 0f, i * -14f, aR, aG, aB, 1.4f, 0.22f, 0.34f)
                }
                drawLocalBox(cubeMesh, 0f, torsoY + 0.04f, torsoD * 0.60f, torsoW * 1.14f, 0.82f, 0.05f, 8f + sin(phase) * 3f, 0f, 0f, 0.22f, 0.04f, 0.08f, sR * 0.55f, 0.05f, 0.10f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.66f, 0f, 0.78f, 1f, 0.78f, 8f, timeSec * 82f, 0f, sR, sG, sB, 1.4f, 0.18f, 0.30f, 0.68f)
                for (i in 0..3) {
                    val ang = timeSec * 2.2f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.64f, 1.12f + sin(timeSec * 3.2f + i) * 0.22f, sin(ang) * 0.34f, 0.08f, 0.16f, 0.06f, 0f, ang * 57f, 12f, sR, sG, sB, 1.45f, 0.25f, 0.38f, 0.90f)
                }
            }
            SilhouetteStyle.BLOOD_VALKYRIE -> {
                // Ultra-rare crimson valkyrie wings + ruby halo crown
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.38f, torsoY + 0.20f, torsoD * 0.62f, 0.34f, 0.58f, 0.05f, 12f, 18f, 26f + sin(phase) * 6f, sR, sG, sB, 1.25f, 0.20f, 0.30f)
                drawLocalBox(diamondMesh, 0.38f, torsoY + 0.20f, torsoD * 0.62f, 0.34f, 0.58f, 0.05f, 12f, -18f, -26f - sin(phase) * 6f, sR, sG, sB, 1.25f, 0.20f, 0.30f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, topHairY + 0.26f + sin(timeSec * 2.6f) * 0.03f, 0f, 0.34f, 1f, 0.34f, 8f, timeSec * 76f, 0f, aR, aG, aB, 1.4f, 0.28f, 0.38f, 0.90f)
                for (i in 0..3) {
                    val ang = timeSec * 2.0f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.62f, 1.06f + sin(timeSec * 3.0f + i) * 0.18f, sin(ang) * 0.32f, 0.07f, 0.14f, 0.05f, 0f, ang * 57f, 0f, sR, sG, sB, 1.35f, 0.25f, 0.42f, 0.88f)
                }
            }
            SilhouetteStyle.AURORA_DIVA -> {
                // Prismatic idol twintails + floating star crystals
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, -(headW * 0.60f), headY - 0.14f, 0.08f, 0.15f, 0.58f, 0.15f, 8f, 0f, -12f - sin(phase) * 4f, aR, aG, aB, sR * 0.45f, sG * 0.55f, sB * 0.95f)
                drawLocalBox(cubeMesh, headW * 0.60f, headY - 0.14f, 0.08f, 0.15f, 0.58f, 0.15f, 8f, 0f, 12f + sin(phase) * 4f, aR, aG, aB, sR * 0.45f, sG * 0.55f, sB * 0.95f)
                drawLocalBox(diamondMesh, -0.18f, topHairY + 0.16f, -0.02f, 0.11f, 0.11f, 0.06f, 0f, 0f, 20f, aR, aG, aB, 0.9f, 1.1f, 1.4f)
                drawLocalBox(diamondMesh, 0.18f, topHairY + 0.16f, -0.02f, 0.11f, 0.11f, 0.06f, 0f, 0f, -20f, sR, sG, sB, 0.9f, 0.7f, 1.4f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.62f, 0f, 0.70f, 1f, 0.70f, -6f, timeSec * 64f, 0f, aR, aG, aB, 0.7f, 1.1f, 1.4f, 0.58f)
            }
            SilhouetteStyle.OBSIDIAN_KNIGHT -> {
                // Dark royal knight helm crest + golden shoulder pauldrons
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, 0f, topHairY + 0.20f, 0.02f, 0.08f, 0.26f, 0.34f, -10f, 0f, 0f, sR, sG, sB, 1.2f, 0.92f, 0.22f)
                drawLocalBox(cubeMesh, -(torsoW * 0.62f), torsoY + 0.24f, 0f, 0.22f, 0.18f, 0.28f, 0f, 0f, 12f, pR, pG, pB, sR * 0.4f, sG * 0.32f, 0.08f)
                drawLocalBox(cubeMesh, torsoW * 0.62f, torsoY + 0.24f, 0f, 0.22f, 0.18f, 0.28f, 0f, 0f, -12f, pR, pG, pB, sR * 0.4f, sG * 0.32f, 0.08f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.60f, 0f, 0.72f, 1f, 0.72f, 0f, -timeSec * 52f, 0f, sR, sG, sB, 1.2f, 0.95f, 0.28f, 0.54f)
            }
            SilhouetteStyle.NEON_SKATER -> {
                // Sleek cyan goggles on forehead + urban blue aura
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, headY + 0.18f, -headD * 0.48f, headW * 0.94f, 0.13f, 0.10f, 0f, 0f, 0f, sR, sG, sB, aR * 0.7f, aG * 1.1f, aB * 1.3f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.58f, 0f, 0.64f, 1f, 0.64f, 6f, timeSec * 60f, 0f, aR, aG, aB, 0.5f, 1.0f, 1.3f, 0.48f)
            }
            SilhouetteStyle.AZURE_SCOUT -> {
                // Sporty sky-blue visor cap
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.06f, 0f, headW * 1.08f, 0.12f, headD * 1.08f, 0f, 0f, 0f, sR, sG, sB, sR * 0.3f, sG * 0.6f, sB * 0.9f)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.02f, -headD * 0.64f, headW * 0.96f, 0.05f, 0.24f, 6f, 0f, 0f, aR, aG, aB, aR * 0.2f, aG * 0.4f, aB * 0.7f)
            }
            SilhouetteStyle.VOID_EMPEROR -> {
                // Mythic violet energy wings + double imperial purple aura rings + floating void orbs
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.42f, torsoY + 0.22f, torsoD * 0.62f, 0.40f, 0.62f, 0.05f, 10f, 20f, 28f + sin(phase) * 5f, sR, sG, sB, 1.15f, 0.45f, 1.45f)
                drawLocalBox(diamondMesh, 0.42f, torsoY + 0.22f, torsoD * 0.62f, 0.40f, 0.62f, 0.05f, 10f, -20f, -28f - sin(phase) * 5f, sR, sG, sB, 1.15f, 0.45f, 1.45f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.66f, 0f, 0.80f, 1f, 0.80f, 8f, timeSec * 88f, 0f, sR, sG, sB, 1.1f, 0.45f, 1.45f, 0.66f)
                for (i in 0..3) {
                    val ang = timeSec * 2.4f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.66f, 1.12f + sin(timeSec * 3.4f + i) * 0.22f, sin(ang) * 0.34f, 0.08f, 0.17f, 0.06f, 0f, ang * 57f, 14f, aR, aG, aB, 1.2f, 0.55f, 1.45f, 0.90f)
                }
            }
            SilhouetteStyle.DEMON_SAMURAI -> {
                // Fiery red devil horns + dorsal flame katana + crimson demon wings + flame aura
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.17f, topHairY + 0.22f, -0.02f, 0.08f, 0.30f, 0.08f, -10f, 0f, 20f, sR, sG, sB, 1.4f, 0.25f, 0.25f)
                drawLocalBox(diamondMesh, 0.17f, topHairY + 0.22f, -0.02f, 0.08f, 0.30f, 0.08f, -10f, 0f, -20f, sR, sG, sB, 1.4f, 0.25f, 0.25f)
                drawLocalBox(cubeMesh, 0.04f, 1.12f, 0.22f, 0.07f, 1.26f, 0.04f, 0f, 0f, -34f, 0.14f, 0.05f, 0.08f, 1.4f, 0.22f, 0.18f)
                drawLocalBox(diamondMesh, -0.40f, torsoY + 0.20f, torsoD * 0.64f, 0.36f, 0.58f, 0.05f, 10f, 20f, 24f + sin(phase) * 5f, sR, sG, sB, 1.35f, 0.28f, 0.22f)
                drawLocalBox(diamondMesh, 0.40f, torsoY + 0.20f, torsoD * 0.64f, 0.36f, 0.58f, 0.05f, 10f, -20f, -24f - sin(phase) * 5f, sR, sG, sB, 1.35f, 0.28f, 0.22f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.62f, 0f, 0.78f, 1f, 0.78f, 6f, -timeSec * 82f, 0f, sR, sG, sB, 1.45f, 0.30f, 0.20f, 0.68f)
            }
            SilhouetteStyle.ANGEL_DIVINE -> {
                // Radiant golden seraph wings + floating sacred halo crown + sunlit shimmer
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.46f, torsoY + 0.24f, torsoD * 0.64f, 0.46f, 0.72f, 0.05f, 8f, 18f, 26f + sin(phase) * 4f, sR, sG, sB, 1.4f, 1.15f, 0.45f)
                drawLocalBox(diamondMesh, 0.46f, torsoY + 0.24f, torsoD * 0.64f, 0.46f, 0.72f, 0.05f, 8f, -18f, -26f - sin(phase) * 4f, sR, sG, sB, 1.4f, 1.15f, 0.45f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, topHairY + 0.28f + sin(timeSec * 2.4f) * 0.03f, 0f, 0.38f, 1f, 0.38f, 6f, timeSec * 72f, 0f, sR, sG, sB, 1.5f, 1.25f, 0.50f, 0.94f)
                drawLocalBox(ringMesh, 0f, 0.64f, 0f, 0.80f, 1f, 0.80f, 0f, timeSec * 65f, 0f, sR, sG, sB, 1.4f, 1.12f, 0.42f, 0.64f)
            }
            SilhouetteStyle.FROST_SPECTER -> {
                // Ice crystal back wings + glacial shards
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.40f, torsoY + 0.20f, torsoD * 0.62f, 0.38f, 0.60f, 0.05f, 10f, 18f, 26f + sin(phase) * 5f, sR, sG, sB, 0.35f, 1.15f, 1.5f)
                drawLocalBox(diamondMesh, 0.40f, torsoY + 0.20f, torsoD * 0.62f, 0.38f, 0.60f, 0.05f, 10f, -18f, -26f - sin(phase) * 5f, sR, sG, sB, 0.35f, 1.15f, 1.5f)
                GLES20.glDepthMask(false)
                for (i in 0..3) {
                    val ang = timeSec * 2.0f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.64f, 1.06f + sin(timeSec * 3.0f + i) * 0.20f, sin(ang) * 0.32f, 0.07f, 0.17f, 0.05f, 0f, ang * 57f, 10f, aR, aG, aB, 0.45f, 1.25f, 1.5f, 0.88f)
                }
            }
            SilhouetteStyle.KING_CHAOS -> {
                // Sovereign spiked golden crown + royal fur collar + dual golden lightning wings
                GLES20.glDepthMask(true)
                drawLocalBox(cubeMesh, 0f, topHairY + 0.12f, 0f, headW * 1.16f, 0.09f, headD * 1.16f, 0f, 0f, 0f, sR, sG, sB, 1.4f, 1.08f, 0.30f)
                for (i in -1..1) {
                    drawLocalBox(diamondMesh, i * 0.16f, topHairY + if (i == 0) 0.30f else 0.24f, -0.05f, 0.075f, if (i == 0) 0.26f else 0.18f, 0.06f, 0f, 0f, i * -12f, aR, aG, aB, 1.5f, 1.22f, 0.42f)
                }
                drawLocalBox(cubeMesh, 0f, torsoY + torsoH * 0.49f, 0.02f, torsoW * 1.24f, 0.14f, torsoD * 1.30f, 0f, 0f, 0f, 0.94f, 0.95f, 0.98f, 0.30f, 0.26f, 0.12f)
                drawLocalBox(diamondMesh, -0.46f, torsoY + 0.24f, torsoD * 0.64f, 0.44f, 0.68f, 0.05f, 10f, 20f, 28f + sin(phase) * 5f, sR, sG, sB, 1.45f, 1.12f, 0.30f)
                drawLocalBox(diamondMesh, 0.46f, torsoY + 0.24f, torsoD * 0.64f, 0.44f, 0.68f, 0.05f, 10f, -20f, -28f - sin(phase) * 5f, sR, sG, sB, 1.45f, 1.12f, 0.30f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.68f, 0f, 0.84f, 1f, 0.84f, 6f, timeSec * 86f, 0f, sR, sG, sB, 1.5f, 1.18f, 0.34f, 0.72f)
            }
            SilhouetteStyle.SHADOW_REAPER -> {
                // Dark glowing purple reaper horns + dorsal shadow scythe + violet vortex
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.18f, topHairY + 0.22f, -0.01f, 0.08f, 0.30f, 0.08f, -12f, 0f, 22f, sR, sG, sB, 1.1f, 0.4f, 1.45f)
                drawLocalBox(diamondMesh, 0.18f, topHairY + 0.22f, -0.01f, 0.08f, 0.30f, 0.08f, -12f, 0f, -22f, sR, sG, sB, 1.1f, 0.4f, 1.45f)
                drawLocalBox(cubeMesh, 0.02f, 1.14f, 0.22f, 0.065f, 1.28f, 0.045f, 0f, 0f, -34f, 0.12f, 0.08f, 0.18f, 1.0f, 0.45f, 1.4f)
                drawLocalBox(diamondMesh, 0.32f, 1.52f, 0.22f, 0.30f, 0.12f, 0.04f, 0f, 0f, -18f, aR, aG, aB, 1.25f, 0.5f, 1.45f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.62f, 0f, 0.78f, 1f, 0.78f, -8f, timeSec * 82f, 0f, sR, sG, sB, 1.1f, 0.42f, 1.45f, 0.64f)
            }
            SilhouetteStyle.CRIMSON_NINJA -> {
                // Scarlet shinobi horns + flowing crimson scarf + glowing back katana
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.16f, topHairY + 0.18f, -0.02f, 0.07f, 0.24f, 0.07f, -10f, 0f, 20f, sR, sG, sB, 1.35f, 0.2f, 0.3f)
                drawLocalBox(diamondMesh, 0.16f, topHairY + 0.18f, -0.02f, 0.07f, 0.24f, 0.07f, -10f, 0f, -20f, sR, sG, sB, 1.35f, 0.2f, 0.3f)
                drawLocalBox(cubeMesh, 0f, torsoY + torsoH * 0.48f, 0f, torsoW * 1.10f, 0.12f, torsoD * 1.20f, 0f, 0f, 0f, sR, sG, sB, 0.9f, 0.15f, 0.22f)
                drawLocalBox(cubeMesh, -0.04f, 1.14f, 0.22f, 0.065f, 1.24f, 0.04f, 0f, 0f, 36f, 0.16f, 0.06f, 0.08f, 1.4f, 0.22f, 0.28f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.60f, 0f, 0.74f, 1f, 0.74f, 6f, -timeSec * 84f, 0f, sR, sG, sB, 1.4f, 0.24f, 0.30f, 0.62f)
            }
            SilhouetteStyle.GALAXY_MASTER -> {
                // Celestial cyan halo ring + cosmic energy orb satellites
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, topHairY + 0.26f + sin(timeSec * 2.5f) * 0.03f, 0f, 0.38f, 1f, 0.38f, 8f, -timeSec * 78f, 0f, aR, aG, aB, 0.4f, 1.2f, 1.5f, 0.92f)
                drawLocalBox(ringMesh, 0f, 0.64f, 0f, 0.78f, 1f, 0.78f, -6f, timeSec * 68f, 0f, sR, sG, sB, 0.35f, 1.1f, 1.5f, 0.62f)
                for (i in 0..3) {
                    val ang = timeSec * 2.1f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.64f, 1.10f + sin(timeSec * 3.0f + i) * 0.20f, sin(ang) * 0.32f, 0.075f, 0.15f, 0.06f, 0f, ang * 57f, 0f, aR, aG, aB, 0.5f, 1.25f, 1.5f, 0.90f)
                }
            }
            SilhouetteStyle.DRAGON_TYRANT -> {
                // Emerald dragon horns + spiky dragon wings + toxic emerald aura
                GLES20.glDepthMask(true)
                drawLocalBox(diamondMesh, -0.18f, topHairY + 0.24f, -0.02f, 0.085f, 0.32f, 0.085f, -12f, 0f, 20f, sR, sG, sB, 0.4f, 1.45f, 0.35f)
                drawLocalBox(diamondMesh, 0.18f, topHairY + 0.24f, -0.02f, 0.085f, 0.32f, 0.085f, -12f, 0f, -20f, sR, sG, sB, 0.4f, 1.45f, 0.35f)
                drawLocalBox(diamondMesh, -0.44f, torsoY + 0.22f, torsoD * 0.64f, 0.42f, 0.64f, 0.05f, 10f, 20f, 26f + sin(phase) * 5f, sR, sG, sB, 0.4f, 1.4f, 0.35f)
                drawLocalBox(diamondMesh, 0.44f, torsoY + 0.22f, torsoD * 0.64f, 0.42f, 0.64f, 0.05f, 10f, -20f, -26f - sin(phase) * 5f, sR, sG, sB, 0.4f, 1.4f, 0.35f)
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.64f, 0f, 0.78f, 1f, 0.78f, 6f, timeSec * 82f, 0f, sR, sG, sB, 0.45f, 1.45f, 0.38f, 0.66f)
            }
            SilhouetteStyle.NEON_PRINCE -> {
                // Orbiting neon violet/magenta spheres & cyber ring
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 0.64f, 0f, 0.76f, 1f, 0.76f, -8f, timeSec * 78f, 0f, sR, sG, sB, 1.2f, 0.5f, 1.5f, 0.64f)
                for (i in 0..3) {
                    val ang = timeSec * 2.5f + i * 1.57f
                    drawLocalBox(diamondMesh, cos(ang) * 0.62f, 1.16f + sin(timeSec * 3.5f + i) * 0.22f, sin(ang) * 0.32f, 0.09f, 0.09f, 0.09f, 0f, ang * 57f, 0f, aR, aG, aB, 1.4f, 0.55f, 1.45f, 0.92f)
                }
            }
        }
        GLES20.glDepthMask(true)

        // 8. Equipped Wearable Accessory
        when (accessory.style) {
            AccessoryStyle.HOLO_CROWN -> {
                GLES20.glDepthMask(false)
                val fy = topHairY + 0.30f + sin(timeSec * 3f) * 0.03f
                drawLocalBox(ringMesh, 0f, fy, 0f, 0.30f, 1f, 0.30f, 0f, timeSec * 90f, 0f, acR, acG, acB, acR * 1.4f, acG * 1.1f, acB * 0.4f, 0.92f)
                GLES20.glDepthMask(true)
            }
            AccessoryStyle.VOID_HALO -> {
                GLES20.glDepthMask(false)
                drawLocalBox(ringMesh, 0f, 1.38f, 0.32f, 0.46f, 1f, 0.46f, 88f, 0f, timeSec * 65f, acR, acG, acB, acR * 1.3f, acG * 0.8f, acB * 1.4f, 0.88f)
                GLES20.glDepthMask(true)
            }
            AccessoryStyle.CYBER_WINGS -> {
                val flap = sin(timeSec * 3.2f) * 10f
                drawLocalBox(cubeMesh, -0.52f, 1.18f, 0.26f, 0.56f, 0.20f, 0.04f, 8f, -22f - flap, 24f, acR, acG, acB, acR * 1.2f, acG * 1.1f, acB * 1.4f, 0.88f)
                drawLocalBox(cubeMesh, 0.52f, 1.18f, 0.26f, 0.56f, 0.20f, 0.04f, 8f, 22f + flap, -24f, acR, acG, acB, acR * 1.2f, acG * 1.1f, acB * 1.4f, 0.88f)
            }
            AccessoryStyle.DUAL_BLADES -> {
                drawLocalBox(cubeMesh, -0.14f, 1.18f, 0.28f, 0.06f, 1.10f, 0.03f, 0f, 0f, -28f, acR, acG, acB, acR * 1.1f, acG * 0.5f, acB * 0.9f)
                drawLocalBox(cubeMesh, 0.14f, 1.18f, 0.28f, 0.06f, 1.10f, 0.03f, 0f, 0f, 28f, acR, acG, acB, acR * 1.1f, acG * 0.5f, acB * 0.9f)
            }
            AccessoryStyle.NONE -> Unit
        }

        // Victory / Emote FX rings (clean depthMask off)
        GLES20.glDepthMask(false)
        if (activeEmote == EmoteStyle.CORONA_GG) {
            drawLocalBox(ringMesh, 0f, topHairY + 0.32f + sin(timeSec * 4f) * 0.03f, 0f, 0.34f, 1f, 0.34f, 0f, timeSec * 120f, 0f, 1f, 0.84f, 0.28f, 1.4f, 1.15f, 0.35f, 0.96f)
        }
        if (animState == CharacterAnimState.VICTORY || abilityActive || activeEmote != null) {
            val (rR, rG, rB) = when {
                abilityActive -> Triple(sR, sG, sB)
                activeEmote == EmoteStyle.BAILE_NEON || activeEmote == EmoteStyle.DAB_HOLO -> Triple(0.71f, 0.30f, 1.0f)
                activeEmote == EmoteStyle.SALUDO || activeEmote == EmoteStyle.SALTO_ESTELAR || activeEmote == EmoteStyle.PAZ_NEON -> Triple(0f, 0.88f, 1f)
                activeEmote == EmoteStyle.APLAUSO_VIP -> Triple(0.22f, 1f, 0.72f)
                activeEmote == EmoteStyle.RISA_HOLO || activeEmote == EmoteStyle.CORAZON_CYBER -> Triple(1f, 0.40f, 0.80f)
                activeEmote == EmoteStyle.FUEGO_PRO -> Triple(1f, 0.30f, 0.18f)
                activeEmote == EmoteStyle.NINJA_POSE -> Triple(0.50f, 0.55f, 1f)
                activeEmote == EmoteStyle.MENTE_FRIA -> Triple(0.40f, 0.91f, 0.98f)
                else -> Triple(1f, 0.84f, 0.30f)
            }
            drawLocalBox(ringMesh, 0f, 0.035f, 0f, 0.98f + pulse * 0.16f, 1f, 0.98f + pulse * 0.16f, 0f, timeSec * 110f, 0f, rR, rG, rB, rR * 1.25f, rG * 1.25f, rB * 1.25f, 0.82f)
        }
        GLES20.glDepthMask(true)
    }

    private fun bindMesh(shader: ShaderProgram, mesh: MeshGeometry) {
        val posLoc = shader.attrib("aPosition")
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, MeshGeometry.STRIDE_BYTES, mesh.buffer)
        val normLoc = shader.attrib("aNormal")
        if (normLoc >= 0) {
            mesh.buffer.position(3)
            GLES20.glEnableVertexAttribArray(normLoc)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, MeshGeometry.STRIDE_BYTES, mesh.buffer)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        if (posLoc >= 0) GLES20.glDisableVertexAttribArray(posLoc)
        if (normLoc >= 0) GLES20.glDisableVertexAttribArray(normLoc)
    }

    private fun rgb(argb: Long): Triple<Float, Float, Float> = Triple(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )
}
