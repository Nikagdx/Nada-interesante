package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Copies a photo chosen via the zero-permission Android Photo Picker into internal app storage,
 * downscaled to a crisp 256px avatar JPEG so it always persists across app restarts and reloads fast.
 */
object AvatarStorage {
    private const val DIR_NAME = "avatars"
    private const val MAX_DIM_PX = 256

    suspend fun saveFromGalleryUri(
        context: Context,
        profileKey: String,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeKey = profileKey.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "player" }
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }

            // Decode bitmap safely with inSampleSize first to avoid OOM on huge gallery photos.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("No se pudo abrir la imagen seleccionada.")

            val maxSource = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxSource / (sampleSize * 2) >= MAX_DIM_PX) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("No se pudo leer la imagen.")

            val scaled = scaleToMax(decoded, MAX_DIM_PX)

            // Clean old avatar files for this user so storage stays tiny.
            dir.listFiles()?.forEach { old ->
                if (old.name.startsWith("avatar_${safeKey}_")) {
                    old.delete()
                }
            }

            val outFile = File(dir, "avatar_${safeKey}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()

            Uri.fromFile(outFile).toString()
        }
    }

    private fun scaleToMax(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val largest = max(w, h)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (w * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }
}
