package com.papershield.eyecare.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.Shader
import kotlin.random.Random

/**
 * Generates and caches a lightweight, tileable procedural paper grain texture
 * so PaperShield avoids regenerating the bitmap on the UI thread across re-attaches.
 */
object PaperTextureGenerator {

    @Volatile
    private var cachedShader: BitmapShader? = null

    fun createPaperShader(tileSize: Int = 192): BitmapShader {
        cachedShader?.let { return it }
        synchronized(this) {
            cachedShader?.let { return it }
            val bitmap = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(tileSize * tileSize)
            val rng = Random(42_2026)

            for (y in 0 until tileSize) {
                for (x in 0 until tileSize) {
                    val idx = y * tileSize + x
                    val grain = rng.nextInt(-22, 23)
                    val fiber = if (y % 4 == 0) rng.nextInt(-6, 7) else 0
                    val baseR = (232 + grain + fiber).coerceIn(190, 255)
                    val baseG = (222 + grain + fiber).coerceIn(180, 248)
                    val baseB = (202 + grain + fiber).coerceIn(160, 232)
                    val alpha = (110 + rng.nextInt(0, 75)).coerceIn(80, 200)
                    pixels[idx] = Color.argb(alpha, baseR, baseG, baseB)
                }
            }

            bitmap.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
            return BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
                cachedShader = it
            }
        }
    }
}
