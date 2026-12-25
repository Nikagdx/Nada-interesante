package com.example.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.ArenaConfig
import com.example.game.ArenaObstacle
import com.example.game.CombatantState
import com.example.game.DuelPhase
import com.example.game.DuelRenderSnapshot
import com.example.game.EconomyCatalog
import com.example.game.SkinCatalog
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Upgraded OpenGL ES 2.0 3D renderer for CYBERCLUB.
 * Renders all 13 distinct anime fighter silhouettes, weapons, and accessories via Character3DRenderer,
 * surrounded by futuristic skyscrapers, glowing full moon, holographic cyber-vegetation planters,
 * and black/purple/electric blue/gold Blinn-Phong lighting.
 */
class CyberDuelRenderer(
    private val snapshotProvider: () -> DuelRenderSnapshot
) : GLSurfaceView.Renderer {

    private var litShader: ShaderProgram? = null
    private var floorShader: ShaderProgram? = null
    private var cubeMesh: MeshGeometry? = null
    private var floorMesh: MeshGeometry? = null
    private var ringMesh: MeshGeometry? = null
    private var diamondMesh: MeshGeometry? = null
    private val charRenderer = Character3DRenderer()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var camX = 0f
    private var camY = 5.4f
    private var camZ = 16.5f
    private var camYawDeg = 0f
    private var currentFov = 58f
    private var aspectRatio = 16f / 9f
    private var lastFrameNs = 0L

    private data class SkylineTower(val x: Float, val z: Float, val w: Float, val h: Float, val d: Float, val useGold: Boolean)
    private val skylineTowers = listOf(
        SkylineTower(-28f, -34f, 6.5f, 24f, 6f, false),
        SkylineTower(-17f, -38f, 5.2f, 31f, 5.2f, true),
        SkylineTower(-5f, -40f, 7.0f, 27f, 6.5f, false),
        SkylineTower(8f, -39f, 5.6f, 34f, 5.6f, false),
        SkylineTower(20f, -36f, 6.8f, 25f, 6f, true),
        SkylineTower(31f, -32f, 5.8f, 22f, 5.8f, false),
        SkylineTower(-34f, -12f, 6.0f, 23f, 6.5f, false),
        SkylineTower(-34f, 12f, 5.5f, 26f, 6.0f, true),
        SkylineTower(34f, -10f, 6.2f, 28f, 6.2f, false),
        SkylineTower(34f, 14f, 5.8f, 21f, 5.8f, false),
        SkylineTower(-22f, 36f, 7.0f, 26f, 6.0f, false),
        SkylineTower(0f, 39f, 8.0f, 30f, 6.5f, true),
        SkylineTower(22f, 36f, 6.5f, 23f, 6.0f, false)
    )

    private val cyberTreeSpots = listOf(
        Pair(-13.8f, -13.8f), Pair(13.8f, -13.8f),
        Pair(-13.8f, 13.8f), Pair(13.8f, 13.8f)
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0.025f, 0.015f, 0.075f, 1.0f)

        litShader = ShaderProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
        floorShader = ShaderProgram(FLOOR_VERTEX_SHADER, FLOOR_FRAGMENT_SHADER)
        cubeMesh = MeshGeometry.unitCube()
        floorMesh = MeshGeometry.floorPlane(ArenaConfig.ARENA_HALF_SIZE + 0.5f)
        ringMesh = MeshGeometry.ring(28, 0.72f, 1.0f)
        diamondMesh = MeshGeometry.octahedron()
        charRenderer.onContextLost()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, safeW, safeH)
        aspectRatio = safeW.toFloat() / safeH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.4f, 110f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        val snap = snapshotProvider()
        val (accentR, accentG, accentB) = themeRgb(snap.theme.accentHex)
        val (secR, secG, secB) = themeRgb(snap.theme.secondaryHex)

        val urgency = if (snap.phase == DuelPhase.ACTIVE && snap.timerSec < 12f) {
            ((12f - snap.timerSec) / 12f).coerceIn(0f, 1f) *
                (0.55f + 0.45f * sin(snap.pulseTimeSec * 8f))
        } else 0f

        GLES20.glClearColor(
            0.025f + urgency * 0.07f,
            0.015f,
            0.075f - urgency * 0.02f,
            1.0f
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        updateCamera(snap, dt)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawArenaFloor(snap, accentR, accentG, accentB, secR, secG, secB, urgency)
        drawPerimeterWalls(snap, accentR, accentG, accentB, secR, secG, secB)
        drawSkyline(accentR, accentG, accentB, secR, secG, secB, snap.pulseTimeSec)
        drawCyberTrees(accentR, accentG, accentB, secR, secG, secB, snap.pulseTimeSec)
        drawOverheadGantry(accentR, accentG, accentB, secR, secG, secB, snap.pulseTimeSec)

        for (obs in snap.obstacles) {
            drawObstacle(obs, accentR, accentG, accentB, secR, secG, secB, snap.pulseTimeSec)
        }

        drawCombatant(snap.opponent, snap.pulseTimeSec)
        drawCombatant(snap.local, snap.pulseTimeSec)
        drawProjectiles(snap)
        drawImpacts(snap, accentR, accentG, accentB, secR, secG, secB)
    }

    private fun updateCamera(snap: DuelRenderSnapshot, dt: Float) {
        val targetYaw = snap.local.yawDeg
        val yawDiff = shortestAngleDelta(camYawDeg, targetYaw)
        camYawDeg += yawDiff * (1f - kotlin.math.exp(-dt * 12f))

        val yawRad = camYawDeg * (PI / 180.0).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)

        val dashZoom = if (snap.local.dashTimer > 0f) 1.0f else 0f
        val targetFov = 58f + dashZoom * 9f + snap.local.recoilKick * 2.5f
        currentFov += (targetFov - currentFov) * (1f - kotlin.math.exp(-dt * 10f))
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspectRatio, 0.4f, 110f)

        val camDist = 6.0f + dashZoom * 0.7f
        val targetCamX = snap.local.posX - fwdX * camDist
        val targetCamZ = snap.local.posZ - fwdZ * camDist
        val targetCamY = 4.35f + snap.local.recoilKick * 0.2f

        val smooth = 1f - kotlin.math.exp(-dt * 11f)
        camX += (targetCamX - camX) * smooth
        camY += (targetCamY - camY) * smooth
        camZ += (targetCamZ - camZ) * smooth

        val bound = ArenaConfig.ARENA_HALF_SIZE - 0.8f
        val clampedX = camX.coerceIn(-bound, bound)
        val clampedZ = camZ.coerceIn(-bound, bound)

        val shakeAmp = snap.screenShake * 0.35f
        val shakeX = sin(snap.pulseTimeSec * 67f) * shakeAmp
        val shakeY = cos(snap.pulseTimeSec * 53f) * shakeAmp * 0.7f

        val lookX = snap.local.posX + fwdX * 7.0f + shakeX
        val lookY = 1.38f + snap.local.recoilKick * 0.35f + shakeY
        val lookZ = snap.local.posZ + fwdZ * 7.0f

        Matrix.setLookAtM(
            viewMatrix, 0,
            clampedX + shakeX, camY + shakeY, clampedZ,
            lookX, lookY, lookZ,
            0f, 1f, 0f
        )
    }

    private fun drawSkyline(
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float,
        time: Float
    ) {
        // Distant neon moon disk behind north horizon
        drawDiamond(2f, 22f, -52f, 6.5f, 0.78f, 0.62f, 1.0f, 0.90f)
        val pulse = 0.65f + 0.35f * sin(time * 1.8f)
        for (t in skylineTowers) {
            drawLitBox(t.x, t.h * 0.5f - 2f, t.z, t.w, t.h, t.d, 0.045f, 0.032f, 0.11f, 0f, 0f, 0f)
            val eR = if (t.useGold) 1.0f else if (t.x < 0f) sR else aR
            val eG = if (t.useGold) 0.82f else if (t.x < 0f) sG else aG
            val eB = if (t.useGold) 0.25f else if (t.x < 0f) sB else aB
            drawLitBox(t.x, t.h - 2.1f, t.z, t.w + 0.3f, 0.45f, t.d + 0.3f, eR, eG, eB, eR * pulse * 0.7f, eG * pulse * 0.7f, eB * pulse * 0.7f)
            drawLitBox(t.x, t.h * 0.55f, t.z, 0.35f, t.h * 0.65f, t.d + 0.2f, eR, eG, eB, eR * 0.4f, eG * 0.4f, eB * 0.4f)
        }
    }

    private fun drawCyberTrees(
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float,
        time: Float
    ) {
        val glow = 0.7f + 0.3f * sin(time * 2.5f)
        for ((tx, tz) in cyberTreeSpots) {
            // Planter base
            drawLitBox(tx, 0.22f, tz, 1.5f, 0.44f, 1.5f, 0.09f, 0.07f, 0.20f, sR * 0.25f, sG * 0.25f, sB * 0.25f)
            // Cyber trunk
            drawLitBox(tx, 1.15f, tz, 0.24f, 1.6f, 0.24f, 0.16f, 0.11f, 0.28f, 0f, 0f, 0f)
            // Layered holographic canopy
            drawDiamond(tx, 2.35f, tz, 0.92f, sR, sG, sB, 0.85f)
            drawDiamond(tx, 2.95f, tz, 0.62f, aR, aG, aB, 0.78f * glow)
        }
    }

    private fun drawArenaFloor(
        snap: DuelRenderSnapshot,
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float,
        urgency: Float
    ) {
        val shader = floorShader ?: return
        val mesh = floorMesh ?: return
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(shader.uniform("uAccentColor"), aR, aG, aB)
        GLES20.glUniform3f(shader.uniform("uSecondaryColor"), sR, sG, sB)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        GLES20.glUniform1f(shader.uniform("uTime"), snap.pulseTimeSec)
        GLES20.glUniform1f(shader.uniform("uUrgency"), urgency)

        bindAndDraw(shader, mesh, includeNormal = false)
    }

    private fun drawPerimeterWalls(
        snap: DuelRenderSnapshot,
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float
    ) {
        val s = ArenaConfig.ARENA_HALF_SIZE
        val h = ArenaConfig.WALL_HEIGHT
        val thickness = 0.7f
        val pulse = 0.6f + 0.4f * sin(snap.pulseTimeSec * 2.2f)

        drawLitBox(0f, h * 0.5f, -s - thickness * 0.5f, s * 2f + 1.4f, h, thickness, 0.06f, 0.045f, 0.14f, 0f, 0f, 0f)
        drawLitBox(0f, h * 0.5f, s + thickness * 0.5f, s * 2f + 1.4f, h, thickness, 0.06f, 0.045f, 0.14f, 0f, 0f, 0f)
        drawLitBox(-s - thickness * 0.5f, h * 0.5f, 0f, thickness, h, s * 2f, 0.06f, 0.045f, 0.14f, 0f, 0f, 0f)
        drawLitBox(s + thickness * 0.5f, h * 0.5f, 0f, thickness, h, s * 2f, 0.06f, 0.045f, 0.14f, 0f, 0f, 0f)

        // Glowing neon top strips (purple/electric blue + gold center accents)
        drawLitBox(0f, h * 0.88f, -s + 0.05f, s * 2f, 0.16f, 0.12f, sR, sG, sB, sR * pulse, sG * pulse, sB * pulse)
        drawLitBox(0f, h * 0.88f, s - 0.05f, s * 2f, 0.16f, 0.12f, aR, aG, aB, aR * pulse, aG * pulse, aB * pulse)
        drawLitBox(-s + 0.05f, h * 0.88f, 0f, 0.12f, 0.16f, s * 2f, 1.0f, 0.82f, 0.30f, 0.55f * pulse, 0.42f * pulse, 0.12f)
        drawLitBox(s - 0.05f, h * 0.88f, 0f, 0.12f, 0.16f, s * 2f, 1.0f, 0.82f, 0.30f, 0.55f * pulse, 0.42f * pulse, 0.12f)
    }

    private fun drawOverheadGantry(
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float,
        time: Float
    ) {
        val pulse = 0.65f + 0.35f * sin(time * 3.0f)
        drawLitBox(0f, 9.8f, -6f, 26f, 0.25f, 0.35f, sR, sG, sB, sR * pulse, sG * pulse, sB * pulse)
        drawLitBox(0f, 9.8f, 6f, 26f, 0.25f, 0.35f, aR, aG, aB, aR * pulse, aG * pulse, aB * pulse)
    }

    private fun drawObstacle(
        obs: ArenaObstacle,
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float,
        time: Float
    ) {
        val w = obs.halfWidth * 2f
        val d = obs.halfDepth * 2f
        val isCenter = obs.id == "center_core"
        val isNorth = obs.centerZ < 0f
        val eR = if (isCenter) 1.0f else if (isNorth) sR else aR
        val eG = if (isCenter) 0.82f else if (isNorth) sG else aG
        val eB = if (isCenter) 0.30f else if (isNorth) sB else aB
        val pulse = 0.55f + 0.45f * sin(time * 2.8f + obs.centerX)

        drawLitBox(obs.centerX, obs.height * 0.5f, obs.centerZ, w, obs.height, d, 0.08f, 0.06f, 0.18f, 0f, 0f, 0f)
        drawLitBox(obs.centerX, obs.height + 0.08f, obs.centerZ, w + 0.1f, 0.14f, d + 0.1f, eR, eG, eB, eR * 0.7f * pulse, eG * 0.7f * pulse, eB * 0.7f * pulse)
        drawLitBox(obs.centerX, 0.5f, obs.centerZ, w + 0.06f, 0.1f, d + 0.06f, eR, eG, eB, eR * 0.35f, eG * 0.35f, eB * 0.35f)
        if (isCenter) {
            drawDiamond(0f, obs.height + 1.05f + sin(time * 2.6f) * 0.18f, 0f, 0.55f, 1.0f, 0.83f, 0.28f, 0.92f)
        }
    }

    private fun drawCombatant(actor: CombatantState, time: Float) {
        if (!actor.isAlive && actor.hitFlash <= 0.02f) return
        val sh = litShader ?: return
        val cube = cubeMesh ?: return
        val diamond = diamondMesh ?: return
        val ring = ringMesh ?: return

        val skin = SkinCatalog.byId(actor.equippedSkinId)
        val weapon = EconomyCatalog.weaponById(actor.equippedWeaponId)
        val accessory = EconomyCatalog.accessoryById(actor.equippedAccessoryId)
        val (sR, sG, sB) = themeRgb(skin.secondaryHex)

        // Shield integrity ground ring
        if (actor.shield > 0) {
            val shieldPulse = 0.74f + 0.18f * sin(time * 5f)
            drawRing(
                actor.posX, 0.04f, actor.posZ,
                0.95f * shieldPulse,
                sR, sG, sB,
                0.55f * (actor.shield.toFloat() / actor.maxShield.coerceAtLeast(1))
            )
        }

        charRenderer.drawCharacter(
            shader = sh,
            cubeMesh = cube,
            diamondMesh = diamond,
            ringMesh = ring,
            vpMatrix = vpMatrix,
            camX = camX,
            camY = camY,
            camZ = camZ,
            worldX = actor.posX,
            worldY = 0f,
            worldZ = actor.posZ,
            yawDeg = actor.yawDeg,
            scale = 1.05f,
            skin = skin,
            weapon = weapon,
            accessory = accessory,
            animState = actor.animState,
            timeSec = time,
            hitFlash = actor.hitFlash,
            recoilKick = actor.recoilKick,
            muzzleFlash = actor.muzzleFlash,
            abilityActive = actor.abilityActiveTimer > 0f
        )
    }

    private fun drawProjectiles(snap: DuelRenderSnapshot) {
        for (proj in snap.projectiles) {
            val (r, g, b) = themeRgb(proj.accentHex)
            val yawDeg = (kotlin.math.atan2(proj.dirX, -proj.dirZ) * 180.0 / PI).toFloat()
            drawLitBoxRotated(proj.x, proj.y, proj.z, 0.18f, 0.18f, 1.25f, yawDeg, r, g, b, r, g, b)
            drawDiamond(proj.x, proj.y, proj.z, 0.25f, 1f, 1f, 1f, 0.95f)
        }
    }

    private fun drawImpacts(
        snap: DuelRenderSnapshot,
        aR: Float, aG: Float, aB: Float,
        sR: Float, sG: Float, sB: Float
    ) {
        for (fx in snap.impacts) {
            val p = fx.progress
            val alpha = (1f - p).coerceIn(0f, 1f)
            if (fx.isMythicKill) {
                drawRing(fx.x, 0.14f, fx.z, 0.45f + p * 3.1f, 1f, 0.56f, 0.12f, alpha * 0.96f)
                drawRing(fx.x, 0.85f + p * 0.8f, fx.z, 0.35f + p * 2.1f, 1f, 0.88f, 0.30f, alpha * 0.88f)
                drawDiamond(fx.x, fx.y + p * 1.1f, fx.z, (1f - p) * 0.95f, 1f, 0.72f, 0.20f, alpha)
            } else {
                val r = if (fx.isHitOnEnemy) 1f else aR * 0.5f + sR * 0.5f
                val g = if (fx.isHitOnEnemy) 0.82f else aG * 0.5f + sG * 0.5f
                val b = if (fx.isHitOnEnemy) 0.22f else aB * 0.5f + sB * 0.5f
                drawRing(fx.x, fx.y - 0.15f, fx.z, 0.25f + p * 1.45f, r, g, b, alpha * 0.9f)
                drawDiamond(fx.x, fx.y, fx.z, (1f - p) * 0.42f, 1f, 0.95f, 0.75f, alpha)
            }
        }
    }

    private fun drawLitBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        cR: Float, cG: Float, cB: Float,
        eR: Float, eG: Float, eB: Float
    ) = drawLitBoxRotated(x, y, z, sx, sy, sz, 0f, cR, cG, cB, eR, eG, eB)

    private fun drawLitBoxRotated(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float,
        cR: Float, cG: Float, cB: Float,
        eR: Float, eG: Float, eB: Float,
        alpha: Float = 1f
    ) {
        val shader = litShader ?: return
        val mesh = cubeMesh ?: return
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), cR, cG, cB, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), eR, eG, eB)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindAndDraw(shader, mesh, includeNormal = true)
    }

    private fun drawDiamond(x: Float, y: Float, z: Float, scale: Float, r: Float, g: Float, b: Float, alpha: Float) {
        val shader = litShader ?: return
        val mesh = diamondMesh ?: return
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), r, g, b, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), r, g, b)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindAndDraw(shader, mesh, includeNormal = true)
    }

    private fun drawRing(x: Float, y: Float, z: Float, radius: Float, r: Float, g: Float, b: Float, alpha: Float) {
        val shader = litShader ?: return
        val mesh = ringMesh ?: return
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, radius, 1f, radius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), r, g, b, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), r, g, b)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindAndDraw(shader, mesh, includeNormal = true)
    }

    private fun bindAndDraw(shader: ShaderProgram, mesh: MeshGeometry, includeNormal: Boolean) {
        val posLoc = shader.attrib("aPosition")
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, MeshGeometry.STRIDE_BYTES, mesh.buffer)

        val normLoc = if (includeNormal) shader.attrib("aNormal") else -1
        if (normLoc >= 0) {
            mesh.buffer.position(3)
            GLES20.glEnableVertexAttribArray(normLoc)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, MeshGeometry.STRIDE_BYTES, mesh.buffer)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        if (posLoc >= 0) GLES20.glDisableVertexAttribArray(posLoc)
        if (normLoc >= 0) GLES20.glDisableVertexAttribArray(normLoc)
    }

    private fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun themeRgb(argb: Long): Triple<Float, Float, Float> = Triple(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )

    companion object {
        private const val LIT_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val LIT_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uBaseColor;
            uniform vec3 uEmissiveColor;
            uniform vec3 uCamPos;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 Lkey = normalize(vec3(0.35, 0.92, 0.30));
                float diffKey = max(dot(N, Lkey), 0.0);
                vec3 Hkey = normalize(Lkey + V);
                float specKey = pow(max(dot(N, Hkey), 0.0), 28.0) * 0.45;
                vec3 Lcyan = normalize(vec3(-0.75, 0.35, 0.55));
                vec3 Lpurple = normalize(vec3(0.75, 0.30, -0.58));
                float rimCyan = max(dot(N, Lcyan), 0.0) * 0.44;
                float rimPurple = max(dot(N, Lpurple), 0.0) * 0.48;
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.5) * 0.25;

                vec3 ambient = uBaseColor.rgb * 0.52;
                vec3 lit = ambient
                    + uBaseColor.rgb * diffKey * 0.68
                    + vec3(0.95, 0.98, 1.0) * specKey
                    + vec3(0.10, 0.86, 1.0) * rimCyan * 0.78
                    + vec3(0.72, 0.34, 1.0) * rimPurple * 0.78
                    + vec3(1.0, 0.86, 0.38) * fresnel * 0.24
                    + uEmissiveColor;

                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 22.0) / 48.0, 0.0, 0.72);
                vec3 fogColor = vec3(0.028, 0.016, 0.085);
                gl_FragColor = vec4(mix(lit, fogColor, fog), uBaseColor.a);
            }
        """

        private const val FLOOR_VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            varying vec3 vWorldPos;
            void main() {
                vWorldPos = aPosition;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FLOOR_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uAccentColor;
            uniform vec3 uSecondaryColor;
            uniform vec3 uCamPos;
            uniform float uTime;
            uniform float uUrgency;
            varying vec3 vWorldPos;
            void main() {
                vec2 p = vWorldPos.xz;
                vec2 grid = abs(fract(p * 0.5 - 0.5) - 0.5) / 0.045;
                float line = 1.0 - min(min(grid.x, grid.y), 1.0);
                float sideMix = smoothstep(-10.0, 10.0, p.y);
                vec3 zoneColor = mix(uSecondaryColor, uAccentColor, sideMix);

                float r = length(p);
                float centerRing = smoothstep(0.14, 0.0, abs(r - 4.2)) * (0.65 + 0.35 * sin(uTime * 3.0));
                float wave = smoothstep(0.5, 0.0, abs(r - mod(uTime * 6.5, 22.0))) * 0.32;

                vec3 floorBase = vec3(0.028, 0.020, 0.088);
                vec3 color = floorBase + zoneColor * (line * 0.38 + centerRing * 0.65 + wave * 0.5);
                color = mix(color, vec3(1.0, 0.25, 0.35), uUrgency * line * 0.55);

                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 18.0) / 38.0, 0.0, 0.80);
                gl_FragColor = vec4(mix(color, vec3(0.028, 0.016, 0.085), fog), 1.0);
            }
        """
    }
}
