package com.example.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.SilhouetteStyle
import com.example.game.SkinDefinition
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Procedural OpenGL ES 2.0 Roblox-style R15 anime face & torso outfit decal generator.
 * Renders crisp 256x256 Bitmaps onto front-facing textured quads (cached per skin ID)
 * so every character displays expressive anime eyes, blush/wink/mask/visor, and tailored
 * jackets/kimonos/crop-tops with zero external texture dependencies.
 */
class RobloxSkinTextures {

    private var shader: ShaderProgram? = null
    private val quadBuffer: FloatBuffer
    private val faceCache = HashMap<String, Int>()
    private val torsoCache = HashMap<String, Int>()
    private val heartTexId by lazy { uploadBitmap(drawHeartSpriteBitmap()) }
    private var created = false

    init {
        // Front-facing (-Z) unit quad centered at origin; UVs map left-to-right as seen from front.
        // Vertices: x, y, z, u, v
        val verts = floatArrayOf(
             0.5f,  0.5f, 0f, 0f, 0f,
             0.5f, -0.5f, 0f, 0f, 1f,
            -0.5f, -0.5f, 0f, 1f, 1f,
             0.5f,  0.5f, 0f, 0f, 0f,
            -0.5f, -0.5f, 0f, 1f, 1f,
            -0.5f,  0.5f, 0f, 1f, 0f
        )
        quadBuffer = ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(verts)
                position(0)
            }
    }

    fun ensureInitialized() {
        if (!created) {
            shader = ShaderProgram(TEX_VERT_SHADER, TEX_FRAG_SHADER)
            faceCache.clear()
            torsoCache.clear()
            created = true
        }
    }

    fun onContextLost() {
        created = false
        shader = null
        faceCache.clear()
        torsoCache.clear()
    }

    fun drawFaceDecal(
        mvpMatrix: FloatArray,
        skin: SkinDefinition,
        hitFlash: Float,
        alpha: Float = 1f
    ) {
        ensureInitialized()
        val texId = faceCache.getOrPut(skin.id) { uploadBitmap(buildFaceBitmap(skin)) }
        drawTexturedQuad(mvpMatrix, texId, hitFlash, alpha)
    }

    fun drawTorsoDecal(
        mvpMatrix: FloatArray,
        skin: SkinDefinition,
        hitFlash: Float,
        alpha: Float = 1f
    ) {
        ensureInitialized()
        val texId = torsoCache.getOrPut(skin.id) { uploadBitmap(buildTorsoBitmap(skin)) }
        drawTexturedQuad(mvpMatrix, texId, hitFlash, alpha)
    }

    private fun drawTexturedQuad(
        mvpMatrix: FloatArray,
        texId: Int,
        hitFlash: Float,
        alpha: Float
    ) {
        val sh = shader ?: return
        if (sh.programId == 0 || texId == 0) return
        sh.use()
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(sh.uniform("uTexture"), 0)
        GLES20.glUniformMatrix4fv(sh.uniform("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(sh.uniform("uHitFlash"), hitFlash.coerceIn(0f, 1f))
        GLES20.glUniform1f(sh.uniform("uAlpha"), alpha)

        val posLoc = sh.attrib("aPosition")
        val uvLoc = sh.attrib("aTexCoord")
        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 20, quadBuffer)
        quadBuffer.position(3)
        GLES20.glEnableVertexAttribArray(uvLoc)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 20, quadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(uvLoc)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun uploadBitmap(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        if (id == 0) {
            bitmap.recycle()
            return 0
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return id
    }

    private fun drawHeartSpriteBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 255, 102, 184)
        }
        val path = Path().apply {
            moveTo(32f, 54f)
            cubicTo(8f, 36f, 6f, 16f, 20f, 14f)
            cubicTo(27f, 13f, 31f, 20f, 32f, 22f)
            cubicTo(33f, 20f, 37f, 13f, 44f, 14f)
            cubicTo(58f, 16f, 56f, 36f, 32f, 54f)
            close()
        }
        c.drawPath(path, p)
        return bmp
    }

    private fun buildFaceBitmap(skin: SkinDefinition): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val skinColor = skin.skinToneHex.toInt()
        val secondary = skin.secondaryHex.toInt()
        val accent = skin.accentHex.toInt()
        val hairColor = skin.hairHex.toInt()

        // Smooth peach anime skin base with subtle soft shading
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, s.toFloat(),
                darken(skinColor, 0.94f),
                skinColor,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), bgPaint)

        // Subtle rosy anime blush cheeks
        val blushColor = when (skin.silhouette) {
            SilhouetteStyle.NEKO_GIRL, SilhouetteStyle.HIKARI -> Color.argb(120, 255, 118, 168)
            SilhouetteStyle.SHADOW_GIRL, SilhouetteStyle.KITSUNE -> Color.argb(72, 255, 110, 140)
            else -> Color.argb(40, 255, 120, 120)
        }
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (bx in floatArrayOf(58f, 198f)) {
            blushPaint.shader = RadialGradient(bx, 174f, 28f, blushColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(bx, 174f, 28f, blushPaint)
        }

        // Cute hairline shadow strip along very top edge
        val topShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, 64f, Color.argb(95, Color.red(hairColor), Color.green(hairColor), Color.blue(hairColor)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, s.toFloat(), 64f, topShadow)

        // Eyes / Visors per character
        when (skin.silhouette) {
            SilhouetteStyle.CYBER_BOY -> {
                // Sleek glowing purple cyber visor across eyes
                drawVisor(c, Color.argb(245, 24, 14, 46), Color.argb(255, 178, 84, 255), Color.argb(255, 232, 190, 255), yTop = 104f, height = 58f)
                drawSmallMouth(c, 128f, 206f, smirk = true)
            }
            SilhouetteStyle.RAYO_STORM -> {
                // Sharp dark cyber sunglasses/visor with golden lightning glint
                drawVisor(c, Color.argb(245, 20, 20, 26), Color.argb(255, 255, 202, 40), Color.argb(255, 255, 244, 150), yTop = 102f, height = 56f, angular = true)
                drawSmallMouth(c, 128f, 204f, smirk = true)
            }
            SilhouetteStyle.NEKO_GIRL -> {
                // Left eye open sparkling pink, Right eye adorable wink!
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 58f, irisTop = Color.argb(255, 214, 72, 154), irisBot = Color.argb(255, 255, 184, 224), lashColor = Color.argb(255, 42, 24, 48))
                drawWinkEye(c, cx = 178f, cy = 140f, color = Color.argb(255, 48, 24, 52))
                drawEyebrow(c, 50f, 94f, 102f, 92f, Color.argb(255, 185, 172, 198))
                drawEyebrow(c, 154f, 94f, 206f, 98f, Color.argb(255, 185, 172, 198))
                drawSmallMouth(c, 128f, 198f, happy = true)
            }
            SilhouetteStyle.KITSUNE -> {
                // Fierce white/red fox spirit eyes + signature crimson cheek markings
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 50f, h = 52f, irisTop = Color.argb(255, 168, 12, 32), irisBot = Color.argb(255, 255, 92, 92), lashColor = Color.argb(255, 36, 14, 18))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 50f, h = 52f, irisTop = Color.argb(255, 168, 12, 32), irisBot = Color.argb(255, 255, 92, 92), lashColor = Color.argb(255, 36, 14, 18))
                drawEyebrow(c, 48f, 96f, 106f, 102f, Color.argb(255, 186, 36, 48))
                drawEyebrow(c, 208f, 96f, 150f, 102f, Color.argb(255, 186, 36, 48))
                // Crimson kitsune cheek/eye markings
                val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(235, 217, 30, 54)
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                    style = Paint.Style.STROKE
                }
                c.drawLine(34f, 146f, 54f, 162f, markPaint)
                c.drawLine(222f, 146f, 202f, 162f, markPaint)
                c.drawLine(40f, 166f, 58f, 178f, markPaint)
                c.drawLine(216f, 166f, 198f, 178f, markPaint)
                drawSmallMouth(c, 128f, 202f, smirk = true)
            }
            SilhouetteStyle.SENPAI_DARK, SilhouetteStyle.DEMON_KING -> {
                // Intense glowing crimson eyes + dark tactical ninja mask covering lower face
                val isDemon = skin.silhouette == SilhouetteStyle.DEMON_KING
                drawAnimeEye(c, cx = 78f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 175, 10, 26), irisBot = Color.argb(255, 255, 62, 68), lashColor = Color.argb(255, 20, 8, 12), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 175, 10, 26), irisBot = Color.argb(255, 255, 62, 68), lashColor = Color.argb(255, 20, 8, 12), glowing = true)
                val browCol = if (isDemon) Color.argb(255, 215, 218, 232) else Color.argb(255, 22, 18, 28)
                drawEyebrow(c, 46f, 84f, 108f, 94f, browCol)
                drawEyebrow(c, 210f, 84f, 148f, 94f, browCol)
                drawTacticalMask(c, s, if (isDemon) secondary else Color.argb(255, 230, 28, 61))
            }
            SilhouetteStyle.SHADOW_GIRL -> {
                // Bright gothic violet anime eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 58f, irisTop = Color.argb(255, 98, 22, 198), irisBot = Color.argb(255, 218, 120, 255), lashColor = Color.argb(255, 22, 14, 38), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 58f, irisTop = Color.argb(255, 98, 22, 198), irisBot = Color.argb(255, 218, 120, 255), lashColor = Color.argb(255, 22, 14, 38), glowing = true)
                drawEyebrow(c, 48f, 94f, 104f, 98f, Color.argb(255, 36, 22, 56))
                drawEyebrow(c, 208f, 94f, 152f, 98f, Color.argb(255, 36, 22, 56))
                drawSmallMouth(c, 128f, 202f)
            }
            SilhouetteStyle.HIKARI -> {
                // Sparkling sky-blue idol anime eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 22, 102, 225), irisBot = Color.argb(255, 118, 230, 255), lashColor = Color.argb(255, 34, 42, 68))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 22, 102, 225), irisBot = Color.argb(255, 118, 230, 255), lashColor = Color.argb(255, 34, 42, 68))
                drawEyebrow(c, 50f, 92f, 104f, 90f, Color.argb(255, 178, 138, 74))
                drawEyebrow(c, 206f, 92f, 152f, 90f, Color.argb(255, 178, 138, 74))
                drawSmallMouth(c, 128f, 198f, happy = true)
            }
            SilhouetteStyle.SOUL_REAPER -> {
                // Calm piercing steel-violet anime eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 48f, h = 44f, irisTop = Color.argb(255, 24, 30, 62), irisBot = Color.argb(255, 126, 98, 210), lashColor = Color.argb(255, 16, 18, 28))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 48f, h = 44f, irisTop = Color.argb(255, 24, 30, 62), irisBot = Color.argb(255, 126, 98, 210), lashColor = Color.argb(255, 16, 18, 28))
                drawEyebrow(c, 48f, 100f, 106f, 104f, Color.argb(255, 20, 22, 32))
                drawEyebrow(c, 208f, 100f, 150f, 104f, Color.argb(255, 20, 22, 32))
                drawSmallMouth(c, 128f, 202f)
            }
            SilhouetteStyle.FROST_QUEEN -> {
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 58f, irisTop = Color.argb(255, 18, 128, 225), irisBot = Color.argb(255, 168, 244, 255), lashColor = Color.argb(255, 36, 56, 86), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 58f, irisTop = Color.argb(255, 18, 128, 225), irisBot = Color.argb(255, 168, 244, 255), lashColor = Color.argb(255, 36, 56, 86), glowing = true)
                drawEyebrow(c, 50f, 94f, 104f, 92f, Color.argb(255, 148, 186, 224))
                drawEyebrow(c, 206f, 94f, 152f, 92f, Color.argb(255, 148, 186, 224))
                drawSmallMouth(c, 128f, 202f)
            }
            SilhouetteStyle.GOLDEN_PHARAOH -> {
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 50f, irisTop = Color.argb(255, 180, 102, 10), irisBot = Color.argb(255, 255, 232, 92), lashColor = Color.argb(255, 22, 14, 18), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 50f, irisTop = Color.argb(255, 180, 102, 10), irisBot = Color.argb(255, 255, 232, 92), lashColor = Color.argb(255, 22, 14, 18), glowing = true)
                drawEyebrow(c, 48f, 94f, 108f, 100f, Color.argb(255, 22, 18, 26))
                drawEyebrow(c, 208f, 94f, 148f, 100f, Color.argb(255, 22, 18, 26))
                val gem = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(255, 255, 208, 40) }
                c.drawCircle(128f, 82f, 10f, gem)
                drawSmallMouth(c, 128f, 204f, smirk = true)
            }
            SilhouetteStyle.CYBER_NINJA -> {
                drawVisor(c, Color.argb(245, 12, 22, 20), Color.argb(255, 38, 255, 139), Color.argb(255, 180, 255, 212), yTop = 98f, height = 50f, angular = true)
                drawTacticalMask(c, s, Color.argb(255, 38, 255, 139))
            }
            SilhouetteStyle.SAKURA_WITCH -> {
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 198, 42, 132), irisBot = Color.argb(255, 255, 188, 224), lashColor = Color.argb(255, 48, 18, 44))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 198, 42, 132), irisBot = Color.argb(255, 255, 188, 224), lashColor = Color.argb(255, 48, 18, 44))
                drawEyebrow(c, 50f, 92f, 104f, 90f, Color.argb(255, 196, 118, 162))
                drawEyebrow(c, 206f, 92f, 152f, 90f, Color.argb(255, 196, 118, 162))
                drawSmallMouth(c, 128f, 198f, happy = true)
            }
            SilhouetteStyle.MECHA_TITAN -> {
                c.drawColor(Color.argb(255, 32, 48, 86))
                drawVisor(c, Color.argb(255, 12, 22, 40), Color.argb(255, 255, 109, 31), Color.argb(255, 92, 225, 255), yTop = 94f, height = 62f)
                val grill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(255, 16, 24, 44); strokeWidth = 8f }
                c.drawLine(76f, 194f, 180f, 194f, grill)
                c.drawLine(88f, 218f, 168f, 218f, grill)
            }
            SilhouetteStyle.TOXIC_PUNK -> {
                drawAnimeEye(c, cx = 78f, cy = 122f, w = 50f, h = 48f, irisTop = Color.argb(255, 42, 168, 16), irisBot = Color.argb(255, 152, 255, 62), lashColor = Color.argb(255, 16, 26, 18), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 122f, w = 50f, h = 48f, irisTop = Color.argb(255, 42, 168, 16), irisBot = Color.argb(255, 152, 255, 62), lashColor = Color.argb(255, 16, 26, 18), glowing = true)
                drawEyebrow(c, 48f, 86f, 108f, 94f, Color.argb(255, 114, 255, 30))
                drawEyebrow(c, 208f, 86f, 148f, 94f, Color.argb(255, 114, 255, 30))
                drawTacticalMask(c, s, Color.argb(255, 140, 255, 26))
            }
            SilhouetteStyle.IZUMI -> {
                // Crisp electric-blue anime eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 54f, irisTop = Color.argb(255, 12, 88, 214), irisBot = Color.argb(255, 84, 228, 255), lashColor = Color.argb(255, 18, 24, 38))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 54f, irisTop = Color.argb(255, 12, 88, 214), irisBot = Color.argb(255, 84, 228, 255), lashColor = Color.argb(255, 18, 24, 38))
                drawEyebrow(c, 48f, 94f, 106f, 98f, Color.argb(255, 22, 26, 38))
                drawEyebrow(c, 208f, 94f, 150f, 98f, Color.argb(255, 22, 26, 38))
                drawSmallMouth(c, 128f, 200f, smirk = true)
            }
            SilhouetteStyle.RYU -> {
                // Determined cobalt-blue starter hero eyes + bold smirk
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 52f, irisTop = Color.argb(255, 20, 62, 168), irisBot = Color.argb(255, 92, 178, 255), lashColor = Color.argb(255, 18, 20, 28))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 52f, irisTop = Color.argb(255, 20, 62, 168), irisBot = Color.argb(255, 92, 178, 255), lashColor = Color.argb(255, 18, 20, 28))
                drawEyebrow(c, 46f, 92f, 108f, 100f, Color.argb(255, 24, 22, 32))
                drawEyebrow(c, 210f, 92f, 148f, 100f, Color.argb(255, 24, 22, 32))
                drawSmallMouth(c, 128f, 198f, smirk = true)
            }
            SilhouetteStyle.KAMI -> {
                // Calm turquoise anime eyes + gentle smile
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 56f, irisTop = Color.argb(255, 14, 134, 128), irisBot = Color.argb(255, 124, 247, 235), lashColor = Color.argb(255, 28, 38, 52))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 56f, irisTop = Color.argb(255, 14, 134, 128), irisBot = Color.argb(255, 124, 247, 235), lashColor = Color.argb(255, 28, 38, 52))
                drawEyebrow(c, 50f, 96f, 106f, 94f, Color.argb(255, 40, 54, 74))
                drawEyebrow(c, 206f, 96f, 150f, 94f, Color.argb(255, 40, 54, 74))
                drawSmallMouth(c, 128f, 200f, happy = true)
            }
            SilhouetteStyle.CRIMSON_EMPEROR -> {
                // Fierce glowing scarlet imperial eyes + regal smirk
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 52f, h = 48f, irisTop = Color.argb(255, 148, 8, 28), irisBot = Color.argb(255, 255, 62, 92), lashColor = Color.argb(255, 22, 8, 14), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 52f, h = 48f, irisTop = Color.argb(255, 148, 8, 28), irisBot = Color.argb(255, 255, 62, 92), lashColor = Color.argb(255, 22, 8, 14), glowing = true)
                drawEyebrow(c, 46f, 90f, 108f, 102f, Color.argb(255, 28, 10, 18))
                drawEyebrow(c, 210f, 90f, 148f, 102f, Color.argb(255, 28, 10, 18))
                drawSmallMouth(c, 128f, 202f, smirk = true)
            }
            SilhouetteStyle.BLOOD_VALKYRIE -> {
                // Radiant ruby seraph eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 184, 16, 48), irisBot = Color.argb(255, 255, 148, 168), lashColor = Color.argb(255, 42, 12, 22), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 54f, h = 60f, irisTop = Color.argb(255, 184, 16, 48), irisBot = Color.argb(255, 255, 148, 168), lashColor = Color.argb(255, 42, 12, 22), glowing = true)
                drawEyebrow(c, 48f, 92f, 106f, 96f, Color.argb(255, 198, 142, 152))
                drawEyebrow(c, 208f, 92f, 150f, 96f, Color.argb(255, 198, 142, 152))
                drawSmallMouth(c, 128f, 200f)
            }
            SilhouetteStyle.AURORA_DIVA -> {
                // Prismatic violet-cyan sparkling idol eyes
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 54f, h = 62f, irisTop = Color.argb(255, 102, 74, 245), irisBot = Color.argb(255, 92, 242, 255), lashColor = Color.argb(255, 28, 26, 62), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 54f, h = 62f, irisTop = Color.argb(255, 102, 74, 245), irisBot = Color.argb(255, 92, 242, 255), lashColor = Color.argb(255, 28, 26, 62), glowing = true)
                drawEyebrow(c, 50f, 90f, 104f, 88f, Color.argb(255, 124, 152, 212))
                drawEyebrow(c, 206f, 90f, 152f, 88f, Color.argb(255, 124, 152, 212))
                drawSmallMouth(c, 128f, 198f, happy = true)
            }
            SilhouetteStyle.OBSIDIAN_KNIGHT -> {
                // Full dark titanium helm visor with glowing amber slit
                c.drawColor(Color.argb(255, 22, 25, 34))
                drawVisor(c, Color.argb(255, 10, 12, 18), Color.argb(255, 255, 183, 3), Color.argb(255, 255, 232, 130), yTop = 104f, height = 46f)
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(255, 42, 48, 62); strokeWidth = 10f }
                c.drawLine(128f, 160f, 128f, 236f, bar)
            }
            SilhouetteStyle.NEON_SKATER -> {
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 50f, h = 50f, irisTop = Color.argb(255, 10, 96, 188), irisBot = Color.argb(255, 88, 228, 255), lashColor = Color.argb(255, 18, 28, 48))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 50f, h = 50f, irisTop = Color.argb(255, 10, 96, 188), irisBot = Color.argb(255, 88, 228, 255), lashColor = Color.argb(255, 18, 28, 48))
                drawEyebrow(c, 48f, 94f, 108f, 96f, Color.argb(255, 24, 48, 86))
                drawEyebrow(c, 208f, 94f, 148f, 96f, Color.argb(255, 24, 48, 86))
                drawSmallMouth(c, 128f, 198f, smirk = true)
            }
            SilhouetteStyle.AZURE_SCOUT -> {
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 50f, h = 54f, irisTop = Color.argb(255, 34, 108, 178), irisBot = Color.argb(255, 142, 214, 255), lashColor = Color.argb(255, 38, 28, 22))
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 50f, h = 54f, irisTop = Color.argb(255, 34, 108, 178), irisBot = Color.argb(255, 142, 214, 255), lashColor = Color.argb(255, 38, 28, 22))
                drawEyebrow(c, 50f, 94f, 104f, 92f, Color.argb(255, 62, 45, 36))
                drawEyebrow(c, 206f, 94f, 152f, 92f, Color.argb(255, 62, 45, 36))
                drawSmallMouth(c, 128f, 198f, happy = true)
            }
            SilhouetteStyle.VOID_EMPEROR, SilhouetteStyle.NEON_PRINCE -> {
                // Masked cosmic purple emperor / neon prince with glowing violet eyes
                drawAnimeEye(c, cx = 78f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 104, 22, 210), irisBot = Color.argb(255, 224, 130, 255), lashColor = Color.argb(255, 20, 12, 34), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 104, 22, 210), irisBot = Color.argb(255, 224, 130, 255), lashColor = Color.argb(255, 20, 12, 34), glowing = true)
                drawEyebrow(c, 46f, 84f, 108f, 94f, secondary)
                drawEyebrow(c, 210f, 84f, 148f, 94f, secondary)
                drawTacticalMask(c, s, accent)
            }
            SilhouetteStyle.DEMON_SAMURAI, SilhouetteStyle.CRIMSON_NINJA -> {
                val masked = skin.silhouette == SilhouetteStyle.CRIMSON_NINJA
                drawAnimeEye(c, cx = 78f, cy = if (masked) 122f else 132f, w = 52f, h = 48f, irisTop = Color.argb(255, 178, 8, 22), irisBot = Color.argb(255, 255, 76, 84), lashColor = Color.argb(255, 22, 8, 12), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = if (masked) 122f else 132f, w = 52f, h = 48f, irisTop = Color.argb(255, 178, 8, 22), irisBot = Color.argb(255, 255, 76, 84), lashColor = Color.argb(255, 22, 8, 12), glowing = true)
                drawEyebrow(c, 46f, 84f, 108f, 94f, secondary)
                drawEyebrow(c, 210f, 84f, 148f, 94f, secondary)
                if (masked) {
                    drawTacticalMask(c, s, secondary)
                } else {
                    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = secondary; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND }
                    c.drawLine(38f, 152f, 58f, 166f, mark)
                    c.drawLine(218f, 152f, 198f, 166f, mark)
                    drawSmallMouth(c, 128f, 202f, smirk = true)
                }
            }
            SilhouetteStyle.ANGEL_DIVINE, SilhouetteStyle.KING_CHAOS -> {
                val isAngel = skin.silhouette == SilhouetteStyle.ANGEL_DIVINE
                drawAnimeEye(c, cx = 78f, cy = 136f, w = 54f, h = 54f, irisTop = Color.argb(255, 196, 124, 14), irisBot = Color.argb(255, 255, 234, 118), lashColor = Color.argb(255, 26, 20, 14), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 136f, w = 54f, h = 54f, irisTop = Color.argb(255, 196, 124, 14), irisBot = Color.argb(255, 255, 234, 118), lashColor = Color.argb(255, 26, 20, 14), glowing = true)
                val browCol = if (isAngel) Color.argb(255, 218, 184, 96) else Color.argb(255, 28, 24, 34)
                drawEyebrow(c, 48f, 90f, 106f, 96f, browCol)
                drawEyebrow(c, 208f, 90f, 150f, 96f, browCol)
                drawSmallMouth(c, 128f, 200f, smirk = !isAngel)
            }
            SilhouetteStyle.FROST_SPECTER, SilhouetteStyle.GALAXY_MASTER -> {
                drawAnimeEye(c, cx = 78f, cy = 122f, w = 52f, h = 50f, irisTop = Color.argb(255, 12, 118, 232), irisBot = Color.argb(255, 140, 242, 255), lashColor = Color.argb(255, 16, 26, 44), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 122f, w = 52f, h = 50f, irisTop = Color.argb(255, 12, 118, 232), irisBot = Color.argb(255, 140, 242, 255), lashColor = Color.argb(255, 16, 26, 44), glowing = true)
                drawEyebrow(c, 48f, 86f, 106f, 94f, secondary)
                drawEyebrow(c, 208f, 86f, 150f, 94f, secondary)
                drawTacticalMask(c, s, accent)
            }
            SilhouetteStyle.SHADOW_REAPER -> {
                drawAnimeEye(c, cx = 78f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 110, 20, 215), irisBot = Color.argb(255, 214, 124, 255), lashColor = Color.argb(255, 18, 12, 28), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 122f, w = 52f, h = 48f, irisTop = Color.argb(255, 110, 20, 215), irisBot = Color.argb(255, 214, 124, 255), lashColor = Color.argb(255, 18, 12, 28), glowing = true)
                drawEyebrow(c, 46f, 84f, 108f, 94f, Color.argb(255, 180, 96, 255))
                drawEyebrow(c, 210f, 84f, 148f, 94f, Color.argb(255, 180, 96, 255))
                drawTacticalMask(c, s, secondary)
            }
            SilhouetteStyle.DRAGON_TYRANT -> {
                drawAnimeEye(c, cx = 78f, cy = 124f, w = 52f, h = 48f, irisTop = Color.argb(255, 28, 158, 18), irisBot = Color.argb(255, 168, 255, 86), lashColor = Color.argb(255, 14, 24, 16), glowing = true)
                drawAnimeEye(c, cx = 178f, cy = 124f, w = 52f, h = 48f, irisTop = Color.argb(255, 28, 158, 18), irisBot = Color.argb(255, 168, 255, 86), lashColor = Color.argb(255, 14, 24, 16), glowing = true)
                drawEyebrow(c, 46f, 84f, 108f, 94f, secondary)
                drawEyebrow(c, 210f, 84f, 148f, 94f, secondary)
                drawTacticalMask(c, s, secondary)
            }
        }

        // Tiny subtle anime nose shadow dot
        if (skin.silhouette != SilhouetteStyle.SENPAI_DARK && skin.silhouette != SilhouetteStyle.DEMON_KING) {
            val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darken(skinColor, 0.78f)
                strokeWidth = 4f
                strokeCap = Paint.Cap.ROUND
            }
            c.drawLine(128f, 174f, 126f, 182f, nosePaint)
        }

        // Frame sides softly with hair sideburns on lower corners for natural transition
        val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, Color.red(hairColor), Color.green(hairColor), Color.blue(hairColor)) }
        val leftBurn = Path().apply { moveTo(0f, 0f); lineTo(24f, 0f); lineTo(12f, 120f); lineTo(0f, 170f); close() }
        val rightBurn = Path().apply { moveTo(s.toFloat(), 0f); lineTo(s - 24f, 0f); lineTo(s - 12f, 120f); lineTo(s.toFloat(), 170f); close() }
        c.drawPath(leftBurn, sidePaint)
        c.drawPath(rightBurn, sidePaint)

        // Subtle rim glow accent for eyes on legendary skins
        val _unused = accent
        return bmp
    }

    private fun drawAnimeEye(
        c: Canvas,
        cx: Float, cy: Float,
        w: Float, h: Float,
        irisTop: Int, irisBot: Int,
        lashColor: Int,
        glowing: Boolean = false
    ) {
        val rect = RectF(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)
        // Sclera white
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawRoundRect(rect, 18f, 20f, white)

        // Soft upper eye shadow
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 20, 20, 48)
        }
        c.drawRoundRect(RectF(rect.left, rect.top, rect.right, rect.top + h * 0.28f), 12f, 12f, shade)

        // Gradient anime iris
        val irisRect = RectF(cx - w * 0.34f, cy - h * 0.38f, cx + w * 0.34f, cy + h * 0.44f)
        val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, irisRect.top, 0f, irisRect.bottom, irisTop, irisBot, Shader.TileMode.CLAMP)
        }
        c.drawOval(irisRect, irisPaint)

        // Pupil
        val pupil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (glowing) Color.argb(235, 255, 225, 225) else Color.argb(245, 16, 12, 26)
        }
        c.drawOval(RectF(cx - w * 0.14f, cy - h * 0.16f, cx + w * 0.14f, cy + h * 0.20f), pupil)

        // Sparkling anime catchlights
        val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawCircle(cx - w * 0.16f, cy - h * 0.20f, 8.5f, hl)
        c.drawCircle(cx + w * 0.16f, cy + h * 0.18f, 4.5f, hl)

        // Crisp dark upper eyelash arch
        val lash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lashColor
            strokeWidth = 10f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val arch = Path().apply {
            moveTo(rect.left - 4f, cy - h * 0.24f)
            quadTo(cx, rect.top - 10f, rect.right + 4f, cy - h * 0.20f)
        }
        c.drawPath(arch, lash)
    }

    private fun drawWinkEye(c: Canvas, cx: Float, cy: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = 10f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path().apply {
            moveTo(cx - 26f, cy + 4f)
            quadTo(cx, cy - 22f, cx + 26f, cy + 4f)
        }
        c.drawPath(path, p)
    }

    private fun drawEyebrow(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(x0, y0, x1, y1, p)
    }

    private fun drawSmallMouth(c: Canvas, cx: Float, cy: Float, happy: Boolean = false, smirk: Boolean = false) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 118, 56, 62)
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val path = Path().apply {
            if (happy) {
                moveTo(cx - 18f, cy - 4f)
                quadTo(cx, cy + 16f, cx + 18f, cy - 4f)
            } else if (smirk) {
                moveTo(cx - 16f, cy + 4f)
                quadTo(cx + 2f, cy + 8f, cx + 18f, cy - 4f)
            } else {
                moveTo(cx - 13f, cy)
                quadTo(cx, cy + 6f, cx + 13f, cy)
            }
        }
        c.drawPath(path, p)
    }

    private fun drawTacticalMask(c: Canvas, s: Int, accentColor: Int) {
        val maskPath = Path().apply {
            moveTo(0f, 162f)
            lineTo(s * 0.5f, 152f)
            lineTo(s.toFloat(), 162f)
            lineTo(s.toFloat(), s.toFloat())
            lineTo(0f, s.toFloat())
            close()
        }
        val mPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 152f, 0f, s.toFloat(), Color.argb(255, 24, 22, 32), Color.argb(255, 10, 9, 14), Shader.TileMode.CLAMP)
        }
        c.drawPath(maskPath, mPaint)
        // Diagonal glowing seam accents on mask
        val trim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(0f, 166f, 128f, 156f, trim)
        c.drawLine(256f, 166f, 128f, 156f, trim)
        trim.strokeWidth = 4f
        c.drawLine(72f, 208f, 112f, 222f, trim)
        c.drawLine(184f, 208f, 144f, 222f, trim)
    }

    private fun drawVisor(
        c: Canvas,
        bgColor: Int,
        borderColor: Int,
        glintColor: Int,
        yTop: Float,
        height: Float,
        angular: Boolean = false
    ) {
        val path = Path().apply {
            if (angular) {
                moveTo(14f, yTop)
                lineTo(242f, yTop)
                lineTo(234f, yTop + height)
                lineTo(152f, yTop + height - 8f)
                lineTo(128f, yTop + height - 22f)
                lineTo(104f, yTop + height - 8f)
                lineTo(22f, yTop + height)
                close()
            } else {
                addRoundRect(RectF(12f, yTop, 244f, yTop + height), 18f, 18f, Path.Direction.CW)
            }
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        c.drawPath(path, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 8f
            style = Paint.Style.STROKE
        }
        c.drawPath(path, stroke)
        // Diagonal glowing highlight bar
        val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = glintColor
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(38f, yTop + height * 0.62f, 108f, yTop + height * 0.28f, glint)
        c.drawLine(148f, yTop + height * 0.62f, 214f, yTop + height * 0.28f, glint)
    }

    private fun buildTorsoBitmap(skin: SkinDefinition): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pCol = skin.primaryHex.toInt()
        val sCol = skin.secondaryHex.toInt()
        val aCol = skin.accentHex.toInt()
        val skCol = skin.skinToneHex.toInt()

        // Base outfit fill
        c.drawColor(pCol)

        val trim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sCol
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        when (skin.silhouette) {
            SilhouetteStyle.SENPAI_DARK -> {
                // Dark tactical jacket with crimson V-lapels, chest emblem & silver belt chain
                fill.color = Color.argb(255, 16, 14, 22)
                c.drawRect(88f, 0f, 168f, 256f, fill)
                fill.color = sCol
                val crest = Path().apply { moveTo(128f, 52f); lineTo(154f, 82f); lineTo(128f, 118f); lineTo(102f, 82f); close() }
                c.drawPath(crest, fill)
                trim.color = sCol
                c.drawLine(82f, 0f, 92f, 232f, trim)
                c.drawLine(174f, 0f, 164f, 232f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 18, 18, 24), Color.argb(255, 220, 224, 234))
            }
            SilhouetteStyle.NEKO_GIRL -> {
                // Bare midriff skin + black/pink crop top + pink trim & belt
                fill.color = skCol
                c.drawRect(0f, 128f, 256f, 228f, fill)
                fill.color = Color.argb(255, 28, 20, 36)
                c.drawRect(0f, 28f, 256f, 128f, fill)
                fill.color = Color.WHITE
                c.drawRect(0f, 0f, 256f, 34f, fill)
                fill.color = sCol
                c.drawRect(0f, 116f, 256f, 134f, fill)
                c.drawCircle(128f, 78f, 16f, fill)
                drawBeltWithBuckle(c, s, Color.argb(255, 255, 166, 214), Color.WHITE)
            }
            SilhouetteStyle.IZUMI -> {
                // Crisp white/electric-blue tech jacket over dark shirt
                fill.color = Color.argb(255, 18, 22, 34)
                c.drawRect(88f, 0f, 168f, 256f, fill)
                fill.color = sCol
                c.drawRect(118f, 0f, 138f, 220f, fill)
                trim.color = aCol
                c.drawLine(84f, 0f, 84f, 220f, trim)
                c.drawLine(172f, 0f, 172f, 220f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 18, 20, 30), aCol)
            }
            SilhouetteStyle.KITSUNE -> {
                // Traditional white kimono with crimson cross-collar & braided red rope tie
                fill.color = Color.argb(255, 18, 16, 22)
                val neck = Path().apply { moveTo(74f, 0f); lineTo(182f, 0f); lineTo(128f, 84f); close() }
                c.drawPath(neck, fill)
                trim.color = sCol
                trim.strokeWidth = 14f
                c.drawLine(72f, 0f, 168f, 178f, trim)
                c.drawLine(184f, 0f, 108f, 148f, trim)
                // Red braided obi sash & bow knot
                fill.color = sCol
                c.drawRect(0f, 176f, 256f, 228f, fill)
                fill.color = Color.WHITE
                c.drawCircle(128f, 202f, 18f, fill)
                fill.color = sCol
                c.drawCircle(128f, 202f, 9f, fill)
            }
            SilhouetteStyle.CYBER_BOY -> {
                // Black/violet armored tech jacket with glowing purple zipper & straps
                fill.color = Color.argb(255, 18, 14, 34)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                c.drawLine(128f, 0f, 128f, 210f, trim)
                c.drawLine(36f, 44f, 96f, 118f, trim)
                c.drawLine(220f, 44f, 160f, 118f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 24, 18, 42), aCol)
            }
            SilhouetteStyle.SHADOW_GIRL -> {
                // Gothic black/purple crop corset + bare midriff + purple trim
                fill.color = skCol
                c.drawRect(0f, 0f, 256f, 52f, fill)
                c.drawRect(0f, 148f, 256f, 218f, fill)
                fill.color = Color.argb(255, 20, 14, 34)
                c.drawRect(0f, 48f, 256f, 152f, fill)
                // Purple choker ribbon
                fill.color = sCol
                c.drawRect(52f, 16f, 204f, 34f, fill)
                c.drawRect(0f, 140f, 256f, 156f, fill)
                drawBeltWithBuckle(c, s, Color.argb(255, 20, 14, 32), aCol)
            }
            SilhouetteStyle.DEMON_KING -> {
                // Armored black/crimson open vest + red flame chest mark + silver belt
                fill.color = Color.argb(255, 14, 10, 14)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val flame = Path().apply { moveTo(128f, 46f); lineTo(156f, 92f); lineTo(128f, 152f); lineTo(100f, 92f); close() }
                c.drawPath(flame, fill)
                trim.color = aCol
                c.drawLine(64f, 0f, 86f, 200f, trim)
                c.drawLine(192f, 0f, 170f, 200f, trim)
                drawBeltWithBuckle(c, s, sCol, Color.argb(255, 224, 226, 236))
            }
            SilhouetteStyle.HIKARI -> {
                // White/blue idol bodice with shoulder straps & sapphire bow
                fill.color = skCol
                c.drawRect(0f, 0f, 256f, 52f, fill)
                c.drawRect(0f, 158f, 256f, 218f, fill)
                fill.color = Color.WHITE
                c.drawRect(0f, 52f, 256f, 162f, fill)
                fill.color = sCol
                c.drawRect(44f, 0f, 66f, 62f, fill)
                c.drawRect(190f, 0f, 212f, 62f, fill)
                c.drawRect(0f, 146f, 256f, 166f, fill)
                c.drawCircle(128f, 88f, 18f, fill)
                drawBeltWithBuckle(c, s, sCol, aCol)
            }
            SilhouetteStyle.SOUL_REAPER -> {
                // Black kimono haori with crisp white crossed inner collar
                fill.color = Color.argb(255, 16, 16, 24)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = Color.WHITE
                trim.strokeWidth = 18f
                c.drawLine(68f, 0f, 172f, 184f, trim)
                c.drawLine(188f, 0f, 108f, 146f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 22, 20, 32), Color.argb(255, 210, 216, 232))
            }
            SilhouetteStyle.FROST_QUEEN -> {
                fill.color = Color.argb(255, 232, 245, 255)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val crystal = Path().apply { moveTo(128f, 44f); lineTo(160f, 96f); lineTo(128f, 148f); lineTo(96f, 96f); close() }
                c.drawPath(crystal, fill)
                fill.color = Color.WHITE
                val inner = Path().apply { moveTo(128f, 68f); lineTo(144f, 96f); lineTo(128f, 124f); lineTo(112f, 96f); close() }
                c.drawPath(inner, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.GOLDEN_PHARAOH -> {
                fill.color = Color.argb(255, 20, 16, 26)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val collar = Path().apply { moveTo(24f, 0f); lineTo(232f, 0f); lineTo(192f, 92f); lineTo(128f, 118f); lineTo(64f, 92f); close() }
                c.drawPath(collar, fill)
                fill.color = Color.argb(255, 0, 212, 255)
                c.drawCircle(128f, 74f, 18f, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.CYBER_NINJA -> {
                fill.color = Color.argb(255, 16, 20, 32)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 14f
                c.drawLine(24f, 0f, 224f, 216f, trim)
                c.drawLine(232f, 0f, 32f, 216f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 18, 22, 30), sCol)
            }
            SilhouetteStyle.SAKURA_WITCH -> {
                fill.color = skCol
                c.drawRect(0f, 0f, 256f, 44f, fill)
                fill.color = Color.argb(255, 44, 23, 52)
                c.drawRect(0f, 42f, 256f, 256f, fill)
                fill.color = sCol
                c.drawCircle(128f, 84f, 22f, fill)
                c.drawRect(0f, 188f, 256f, 212f, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.MECHA_TITAN -> {
                fill.color = Color.argb(255, 28, 44, 77)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 10f
                c.drawRect(RectF(28f, 24f, 228f, 198f), trim)
                fill.color = aCol
                c.drawCircle(128f, 108f, 34f, fill)
                fill.color = Color.WHITE
                c.drawCircle(128f, 108f, 16f, fill)
                drawBeltWithBuckle(c, s, sCol, aCol)
            }
            SilhouetteStyle.TOXIC_PUNK -> {
                fill.color = Color.argb(255, 18, 22, 20)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 14f
                c.drawLine(82f, 52f, 174f, 148f, trim)
                c.drawLine(174f, 52f, 82f, 148f, trim)
                drawBeltWithBuckle(c, s, sCol, Color.argb(255, 18, 22, 20))
            }
            SilhouetteStyle.RAYO_STORM -> {
                // Black/gold lightning jacket with vivid yellow tie & lightning bolts
                fill.color = Color.argb(255, 18, 18, 24)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val tie = Path().apply { moveTo(116f, 24f); lineTo(140f, 24f); lineTo(148f, 164f); lineTo(128f, 198f); lineTo(108f, 164f); close() }
                c.drawPath(tie, fill)
                trim.color = aCol
                trim.strokeWidth = 9f
                // Left/right lightning stripes
                c.drawLine(28f, 44f, 68f, 118f, trim)
                c.drawLine(68f, 118f, 42f, 148f, trim)
                c.drawLine(228f, 44f, 188f, 118f, trim)
                c.drawLine(188f, 118f, 214f, 148f, trim)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.RYU -> {
                fill.color = Color.argb(255, 31, 39, 58)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = Color.argb(255, 242, 246, 252)
                c.drawRect(88f, 0f, 168f, 210f, fill)
                fill.color = aCol
                c.drawRect(118f, 0f, 138f, 210f, fill)
                trim.color = sCol
                trim.strokeWidth = 10f
                c.drawLine(86f, 0f, 86f, 210f, trim)
                c.drawLine(170f, 0f, 170f, 210f, trim)
                drawBeltWithBuckle(c, s, Color.argb(255, 22, 24, 34), aCol)
            }
            SilhouetteStyle.KAMI -> {
                fill.color = Color.argb(255, 236, 242, 250)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                c.drawRect(0f, 0f, 256f, 44f, fill)
                val diamond = Path().apply { moveTo(128f, 68f); lineTo(156f, 108f); lineTo(128f, 148f); lineTo(100f, 108f); close() }
                c.drawPath(diamond, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.CRIMSON_EMPEROR -> {
                fill.color = Color.argb(255, 24, 8, 14)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val crest = Path().apply { moveTo(128f, 28f); lineTo(176f, 92f); lineTo(128f, 176f); lineTo(80f, 92f); close() }
                c.drawPath(crest, fill)
                trim.color = aCol
                trim.strokeWidth = 10f
                c.drawLine(36f, 0f, 96f, 210f, trim)
                c.drawLine(220f, 0f, 160f, 210f, trim)
                drawBeltWithBuckle(c, s, sCol, Color.argb(255, 255, 214, 102))
            }
            SilhouetteStyle.BLOOD_VALKYRIE -> {
                fill.color = Color.argb(255, 38, 10, 20)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                c.drawRect(44f, 42f, 212f, 118f, fill)
                fill.color = Color.argb(255, 255, 218, 226)
                c.drawCircle(128f, 80f, 20f, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.AURORA_DIVA -> {
                fill.color = Color.argb(255, 25, 24, 56)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = aCol
                trim.strokeWidth = 12f
                c.drawLine(0f, 52f, 256f, 128f, trim)
                trim.color = sCol
                c.drawLine(0f, 102f, 256f, 178f, trim)
                fill.color = Color.WHITE
                c.drawCircle(128f, 106f, 18f, fill)
                drawBeltWithBuckle(c, s, aCol, sCol)
            }
            SilhouetteStyle.OBSIDIAN_KNIGHT -> {
                fill.color = Color.argb(255, 22, 25, 34)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 14f
                c.drawLine(128f, 20f, 128f, 200f, trim)
                c.drawLine(46f, 86f, 210f, 86f, trim)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.NEON_SKATER -> {
                fill.color = Color.argb(255, 20, 36, 66)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                c.drawRect(98f, 0f, 158f, 210f, fill)
                trim.color = aCol
                trim.strokeWidth = 9f
                c.drawRect(RectF(28f, 44f, 86f, 158f), trim)
                c.drawRect(RectF(170f, 44f, 228f, 158f), trim)
                drawBeltWithBuckle(c, s, aCol, Color.WHITE)
            }
            SilhouetteStyle.AZURE_SCOUT -> {
                fill.color = Color.argb(255, 40, 72, 107)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                c.drawRect(0f, 78f, 256f, 132f, fill)
                fill.color = Color.WHITE
                c.drawRect(114f, 0f, 142f, 210f, fill)
                drawBeltWithBuckle(c, s, aCol, Color.WHITE)
            }
            SilhouetteStyle.VOID_EMPEROR, SilhouetteStyle.NEON_PRINCE -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 10f
                c.drawLine(46f, 0f, 128f, 146f, trim)
                c.drawLine(210f, 0f, 128f, 146f, trim)
                fill.color = aCol
                val core = Path().apply { moveTo(128f, 44f); lineTo(156f, 88f); lineTo(128f, 132f); lineTo(100f, 88f); close() }
                c.drawPath(core, fill)
                drawBeltWithBuckle(c, s, sCol, Color.argb(255, 224, 228, 240))
            }
            SilhouetteStyle.DEMON_SAMURAI, SilhouetteStyle.CRIMSON_NINJA -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 12f
                c.drawLine(44f, 0f, 200f, 198f, trim)
                c.drawLine(212f, 0f, 56f, 198f, trim)
                fill.color = aCol
                c.drawCircle(128f, 84f, 18f, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.ANGEL_DIVINE -> {
                fill.color = Color.argb(255, 248, 246, 252)
                c.drawRect(0f, 0f, 256f, 256f, fill)
                fill.color = sCol
                val chest = Path().apply { moveTo(36f, 0f); lineTo(220f, 0f); lineTo(164f, 126f); lineTo(92f, 126f); close() }
                c.drawPath(chest, fill)
                fill.color = Color.WHITE
                val gem = Path().apply { moveTo(128f, 34f); lineTo(150f, 70f); lineTo(128f, 106f); lineTo(106f, 70f); close() }
                c.drawPath(gem, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.FROST_SPECTER, SilhouetteStyle.GALAXY_MASTER -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 11f
                c.drawLine(82f, 0f, 82f, 210f, trim)
                c.drawLine(174f, 0f, 174f, 210f, trim)
                fill.color = aCol
                val star = Path().apply { moveTo(128f, 40f); lineTo(156f, 88f); lineTo(128f, 136f); lineTo(100f, 88f); close() }
                c.drawPath(star, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.KING_CHAOS -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                // Royal white fur collar at top
                fill.color = Color.argb(255, 240, 242, 248)
                c.drawRect(0f, 0f, 256f, 46f, fill)
                trim.color = sCol
                trim.strokeWidth = 12f
                c.drawLine(46f, 42f, 128f, 152f, trim)
                c.drawLine(210f, 42f, 128f, 152f, trim)
                fill.color = aCol
                c.drawCircle(128f, 92f, 18f, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
            SilhouetteStyle.SHADOW_REAPER -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 10f
                c.drawLine(30f, 24f, 226f, 198f, trim)
                c.drawLine(226f, 24f, 30f, 198f, trim)
                fill.color = aCol
                val sigil = Path().apply { moveTo(128f, 48f); lineTo(152f, 94f); lineTo(128f, 140f); lineTo(104f, 94f); close() }
                c.drawPath(sigil, fill)
                drawBeltWithBuckle(c, s, sCol, aCol)
            }
            SilhouetteStyle.DRAGON_TYRANT -> {
                fill.color = pCol
                c.drawRect(0f, 0f, 256f, 256f, fill)
                trim.color = sCol
                trim.strokeWidth = 11f
                c.drawLine(34f, 20f, 128f, 134f, trim)
                c.drawLine(222f, 20f, 128f, 134f, trim)
                fill.color = aCol
                val scale = Path().apply { moveTo(128f, 44f); lineTo(156f, 94f); lineTo(128f, 144f); lineTo(100f, 94f); close() }
                c.drawPath(scale, fill)
                drawBeltWithBuckle(c, s, sCol, Color.WHITE)
            }
        }
        return bmp
    }

    private fun drawBeltWithBuckle(c: Canvas, s: Int, beltColor: Int, buckleColor: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = beltColor }
        c.drawRect(0f, 210f, s.toFloat(), 242f, p)
        p.color = buckleColor
        c.drawRoundRect(RectF(104f, 206f, 152f, 246f), 8f, 8f, p)
    }

    private fun darken(color: Int, factor: Float): Int = Color.argb(
        Color.alpha(color),
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    )

    companion object {
        private const val TEX_VERT_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val TEX_FRAG_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform float uHitFlash;
            uniform float uAlpha;
            varying vec2 vUv;
            void main() {
                vec4 tex = texture2D(uTexture, vUv);
                vec3 col = mix(tex.rgb, vec3(1.0, 0.85, 0.82), uHitFlash * 0.72);
                gl_FragColor = vec4(col, tex.a * uAlpha);
            }
        """
    }
}
