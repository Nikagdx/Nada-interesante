package com.example.render

import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.AccessoryDefinition
import com.example.game.CharacterAnimState
import com.example.game.EconomyCatalog
import com.example.game.EmoteStyle
import com.example.game.SkinDefinition
import com.example.game.WeaponDefinition
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive 360-degree 3D Roblox-style anime character turntable for Lobby & Characters screens.
 * Uses an OPAQUE EGL surface with an animated cyberpunk stage backdrop rendered directly in GL
 * so moving characters, particles, and emotes NEVER leave ghost/duplicate pixel trails on Android
 * GPUs or software emulators.
 */
@Composable
fun CharacterShowcaseView(
    skin: SkinDefinition,
    weapon: WeaponDefinition = EconomyCatalog.weaponById("pulse_rifle"),
    accessory: AccessoryDefinition = EconomyCatalog.accessoryById("none"),
    animState: CharacterAnimState = CharacterAnimState.IDLE,
    activeEmote: EmoteStyle? = null,
    autoRotate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var dragYawOffset by remember { mutableFloatStateOf(14f) }
    val currentSkin by rememberUpdatedState(skin)
    val currentWeapon by rememberUpdatedState(weapon)
    val currentAccessory by rememberUpdatedState(accessory)
    val currentAnim by rememberUpdatedState(animState)
    val currentEmote by rememberUpdatedState(activeEmote)
    val currentAutoRotate by rememberUpdatedState(autoRotate)

    val renderer = remember {
        CharacterShowcaseRenderer(
            skinProvider = { currentSkin },
            weaponProvider = { currentWeapon },
            accessoryProvider = { currentAccessory },
            animProvider = { currentAnim },
            emoteProvider = { currentEmote },
            yawOffsetProvider = { dragYawOffset },
            autoRotateProvider = { currentAutoRotate }
        )
    }

    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.OPAQUE)
            setZOrderMediaOverlay(true)
            preserveEGLContextOnPause = false
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            glView.onResume()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { _, dragAmount ->
                dragYawOffset = (dragYawOffset + dragAmount * 0.65f) % 360f
            }
        }
    ) {
        AndroidView(
            factory = { glView },
            update = { it.requestRender() },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private class CharacterShowcaseRenderer(
    private val skinProvider: () -> SkinDefinition,
    private val weaponProvider: () -> WeaponDefinition,
    private val accessoryProvider: () -> AccessoryDefinition,
    private val animProvider: () -> CharacterAnimState,
    private val emoteProvider: () -> EmoteStyle?,
    private val yawOffsetProvider: () -> Float,
    private val autoRotateProvider: () -> Boolean
) : GLSurfaceView.Renderer {

    private var shader: ShaderProgram? = null
    private var bgShader: ShaderProgram? = null
    private var cubeMesh: MeshGeometry? = null
    private var diamondMesh: MeshGeometry? = null
    private var ringMesh: MeshGeometry? = null
    private var bgQuad: FloatBuffer? = null
    private val charRenderer = Character3DRenderer()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var timeSec = 0f
    private var lastFrameNs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        shader = ShaderProgram(SHOWCASE_VERTEX_SHADER, SHOWCASE_FRAGMENT_SHADER)
        bgShader = ShaderProgram(BG_VERTEX_SHADER, BG_FRAGMENT_SHADER)
        cubeMesh = MeshGeometry.unitCube()
        diamondMesh = MeshGeometry.octahedron()
        ringMesh = MeshGeometry.ring(48, 0.90f, 1.0f)

        val quadVerts = floatArrayOf(
            -1f, -1f,  1f, -1f,  1f,  1f,
            -1f, -1f,  1f,  1f, -1f,  1f
        )
        bgQuad = ByteBuffer.allocateDirect(quadVerts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadVerts)
                position(0)
            }

        charRenderer.onContextLost()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, safeW, safeH)
        Matrix.perspectiveM(projMatrix, 0, 36f, safeW.toFloat() / safeH.toFloat(), 0.5f, 30f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        timeSec += dt

        // Hard opaque clear every single frame: prevents any ghost trails or duplication
        GLES20.glColorMask(true, true, true, true)
        GLES20.glDepthMask(true)
        GLES20.glClearColor(0.032f, 0.022f, 0.082f, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val skin = skinProvider()
        val (sR, sG, sB) = rgb(skin.secondaryHex)
        val (aR, aG, aB) = rgb(skin.accentHex)

        // 1. Crisp opaque animated cyber-stage backdrop (no depth write)
        drawStageBackdrop(sR, sG, sB, aR, aG, aB)

        val sh = shader ?: return
        val cube = cubeMesh ?: return
        val diamond = diamondMesh ?: return
        val ring = ringMesh ?: return

        val camX = 0f
        val camY = 1.46f
        val camZ = 4.90f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 0.94f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val weapon = weaponProvider()
        val accessory = accessoryProvider()
        val anim = animProvider()
        val emote = emoteProvider()
        val autoSpin = if (autoRotateProvider() && emote == null) sin(timeSec * 0.45f) * 18f else 0f
        val displayYaw = 180f + yawOffsetProvider() + autoSpin

        // 2. Clean obsidian cyber podium base (opaque, solid depth)
        drawPedestalDisc(
            sh, cube,
            0f, -0.075f, 0f,
            1.48f, 0.09f, 1.18f,
            0.055f, 0.045f, 0.115f,
            sR * 0.10f, sG * 0.08f, sB * 0.16f,
            alpha = 1.0f,
            camX = camX, camY = camY, camZ = camZ
        )
        drawPedestalDisc(
            sh, cube,
            0f, -0.14f, 0f,
            1.72f, 0.05f, 1.38f,
            0.032f, 0.028f, 0.075f,
            aR * 0.06f, aG * 0.06f, aB * 0.12f,
            alpha = 1.0f,
            camX = camX, camY = camY, camZ = camZ
        )

        // 3. Thin glowing holographic rings on the stage floor (depth write off for clean blending)
        val pulse = 0.80f + 0.20f * sin(timeSec * 2.6f)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        drawPedestalRing(sh, ring, 0f, 0.008f, 0f, 0.82f, sR, sG, sB, 0.90f * pulse, camX, camY, camZ)
        drawPedestalRing(sh, ring, 0f, 0.015f, 0f, 1.04f, aR, aG, aB, 0.45f, camX, camY, camZ)
        drawPedestalRing(sh, ring, 0f, 0.020f, 0f, 1.24f, sR, sG, sB, 0.20f, camX, camY, camZ)
        // Subtle vertical halo frame behind the character tinted to skin palette
        drawTiltedHaloRing(sh, ring, 0f, 1.02f, -0.62f, 0.94f, sR, sG, sB, 0.28f * pulse, timeSec * 14f, camX, camY, camZ)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)

        // 4. Roblox-style R15 character (opaque solid parts + crisp anime decals + clean aura)
        charRenderer.drawCharacter(
            shader = sh,
            cubeMesh = cube,
            diamondMesh = diamond,
            ringMesh = ring,
            vpMatrix = vpMatrix,
            camX = camX,
            camY = camY,
            camZ = camZ,
            worldX = 0f,
            worldY = 0.0f,
            worldZ = 0f,
            yawDeg = displayYaw,
            scale = 1.0f,
            skin = skin,
            weapon = weapon,
            accessory = accessory,
            animState = anim,
            timeSec = timeSec,
            activeEmote = emote
        )

        // 5. Crisp gentle floating aura sparkles (drawn last, depthWrite off, cleanly cleared next frame!)
        GLES20.glDepthMask(false)
        for (i in 0..5) {
            val cycle = (timeSec * 0.26f + i * 0.166f) % 1f
            val ang = i * 1.047f + timeSec * 0.42f
            val radius = 0.72f + (i % 2) * 0.20f
            val px = cos(ang) * radius
            val pz = sin(ang) * radius * 0.55f
            val py = 0.16f + cycle * 1.85f
            val fade = sin(cycle * Math.PI).toFloat().coerceIn(0f, 1f)
            val sz = 0.022f + 0.018f * fade
            drawPedestalDisc(
                sh, diamond,
                px, py, pz,
                sz, sz * 1.4f, sz,
                aR, aG, aB,
                aR * 1.3f, aG * 1.3f, aB * 1.3f,
                alpha = fade * 0.78f,
                camX = camX, camY = camY, camZ = camZ
            )
        }
        GLES20.glDepthMask(true)
    }

    private fun drawStageBackdrop(
        sR: Float, sG: Float, sB: Float,
        aR: Float, aG: Float, aB: Float
    ) {
        val sh = bgShader ?: return
        val buf = bgQuad ?: return
        if (sh.programId == 0) return

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        sh.use()
        GLES20.glUniform3f(sh.uniform("uSecondaryColor"), sR, sG, sB)
        GLES20.glUniform3f(sh.uniform("uAccentColor"), aR, aG, aB)
        GLES20.glUniform1f(sh.uniform("uTime"), timeSec)

        val posLoc = sh.attrib("aPosition")
        buf.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 8, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(posLoc)

        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun drawTiltedHaloRing(
        shader: ShaderProgram,
        mesh: MeshGeometry,
        x: Float, y: Float, z: Float,
        radius: Float,
        r: Float, g: Float, b: Float,
        alpha: Float,
        spinDeg: Float,
        camX: Float, camY: Float, camZ: Float
    ) {
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, radius, 1f, radius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), r, g, b, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), r * 1.1f, g * 1.1f, b * 1.1f)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindMesh(shader, mesh)
    }

    private fun drawPedestalRing(
        shader: ShaderProgram,
        mesh: MeshGeometry,
        x: Float, y: Float, z: Float,
        radius: Float,
        r: Float, g: Float, b: Float,
        alpha: Float,
        camX: Float, camY: Float, camZ: Float
    ) {
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, radius, 1f, radius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), r, g, b, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), r * 1.05f, g * 1.05f, b * 1.05f)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindMesh(shader, mesh)
    }

    private fun drawPedestalDisc(
        shader: ShaderProgram,
        mesh: MeshGeometry,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        eR: Float, eG: Float, eB: Float,
        alpha: Float,
        camX: Float, camY: Float, camZ: Float
    ) {
        shader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uniform("uBaseColor"), r, g, b, alpha)
        GLES20.glUniform3f(shader.uniform("uEmissiveColor"), eR, eG, eB)
        GLES20.glUniform3f(shader.uniform("uCamPos"), camX, camY, camZ)
        bindMesh(shader, mesh)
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

    companion object {
        private const val BG_VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vUv;
            void main() {
                vUv = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        private const val BG_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uSecondaryColor;
            uniform vec3 uAccentColor;
            uniform float uTime;
            varying vec2 vUv;
            void main() {
                vec2 p = vUv - vec2(0.5, 0.44);
                float dist = length(p * vec2(1.0, 1.25));
                vec3 topCol = vec3(0.032, 0.020, 0.092);
                vec3 midCol = vec3(0.068, 0.038, 0.165);
                vec3 botCol = vec3(0.020, 0.014, 0.058);
                vec3 base = mix(botCol, midCol, smoothstep(0.0, 0.42, vUv.y));
                base = mix(base, topCol, smoothstep(0.42, 1.0, vUv.y));

                // Soft glowing spotlight aura directly behind the character
                float spot = exp(-dist * dist * 5.2);
                float pulse = 0.85 + 0.15 * sin(uTime * 1.9);
                vec3 col = base + uSecondaryColor * spot * 0.24 * pulse + uAccentColor * exp(-dist * dist * 16.0) * 0.12;

                // Subtle horizon glow + perspective cyber grid lines
                float horizon = smoothstep(0.06, 0.0, abs(vUv.y - 0.24));
                col += mix(uSecondaryColor, uAccentColor, vUv.x) * horizon * 0.22;
                if (vUv.y < 0.24) {
                    float depth = 0.24 / max(0.24 - vUv.y, 0.012);
                    float gx = abs(fract((vUv.x - 0.5) * depth * 0.9 - 0.5) - 0.5);
                    float gy = abs(fract(depth * 0.45 - uTime * 0.35) - 0.5);
                    float gline = smoothstep(0.06, 0.0, min(gx, gy));
                    col += uSecondaryColor * gline * 0.18 * (1.0 - vUv.y / 0.24);
                }

                // Crisp subtle star specks in upper sky
                vec2 cell = floor(vUv * vec2(26.0, 18.0));
                vec2 f = fract(vUv * vec2(26.0, 18.0)) - 0.5;
                float rnd = fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
                if (vUv.y > 0.36 && rnd > 0.92) {
                    float tw = 0.5 + 0.5 * sin(uTime * 2.5 + rnd * 40.0);
                    float star = smoothstep(0.14, 0.0, length(f)) * tw;
                    col += mix(vec3(0.9), uAccentColor, 0.4) * star * 0.55;
                }

                // Subtle vignette frame edge
                float vig = smoothstep(0.88, 0.22, length(vUv - 0.5));
                col *= (0.72 + 0.28 * vig);
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val SHOWCASE_VERTEX_SHADER = """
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

        private const val SHOWCASE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uBaseColor;
            uniform vec3 uEmissiveColor;
            uniform vec3 uCamPos;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 Lkey = normalize(vec3(0.32, 0.72, 0.85));
                float diff = max(dot(N, Lkey), 0.0);
                vec3 H = normalize(Lkey + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.38;
                vec3 Lpurple = normalize(vec3(-0.85, 0.35, -0.35));
                vec3 Lcyan = normalize(vec3(0.85, 0.30, -0.45));
                float rimP = max(dot(N, Lpurple), 0.0) * 0.38;
                float rimC = max(dot(N, Lcyan), 0.0) * 0.36;
                float fres = pow(1.0 - max(dot(N, V), 0.0), 2.4) * 0.22;
                vec3 col = uBaseColor.rgb * (0.58 + diff * 0.62)
                    + vec3(0.97, 0.98, 1.0) * spec
                    + vec3(0.68, 0.34, 1.0) * rimP
                    + vec3(0.10, 0.88, 1.0) * rimC
                    + vec3(1.0, 0.86, 0.42) * fres * 0.24
                    + uEmissiveColor;
                gl_FragColor = vec4(col, uBaseColor.a);
            }
        """
    }
}
