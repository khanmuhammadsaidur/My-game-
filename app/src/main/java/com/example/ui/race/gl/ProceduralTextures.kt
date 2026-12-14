package com.example.ui.race.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates high-resolution procedural PBR textures (asphalt albedo, asphalt normal map,
 * animated ocean wave normal map, and soft radial particle/flare sprite) on GPU initialization.
 */
class ProceduralTextureSet {
    val asphaltAlbedoTex: Int
    val asphaltNormalTex: Int
    val waterNormalTex: Int
    val softSpriteTex: Int

    init {
        asphaltAlbedoTex = createAsphaltAlbedoTexture()
        asphaltNormalTex = createAsphaltNormalTexture()
        waterNormalTex = createWaterNormalTexture()
        softSpriteTex = createSoftSpriteTexture()
    }

    private fun uploadBitmapTexture(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR_MIPMAP_LINEAR
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bitmap.recycle()
        return texId
    }

    private fun hash2(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0x7fffffff) / 2147483647f
    }

    private fun createAsphaltAlbedoTexture(): Int {
        val w = 512
        val h = 512
        val pixels = IntArray(w * h)

        for (y in 0 until h) {
            val v = y.toFloat() / h
            for (x in 0 until w) {
                val u = x.toFloat() / w

                // Multi-scale aggregate stone texture
                val fine = hash2(x, y)
                val med = hash2(x / 2, y / 2)
                val patchNoise = sin(u * 6.283f * 2f) * cos(v * 6.283f * 3f) * 0.5f + 0.5f

                var luma = 58f + fine * 20f + med * 12f
                // Subtle darker asphalt repair patch band
                if (patchNoise > 0.72f && v in 0.25f..0.72f) {
                    luma *= 0.86f
                }

                // 4-lane worn tire polishing tracks
                val laneCenters = floatArrayOf(0.15f, 0.383f, 0.616f, 0.85f)
                for (lc in laneCenters) {
                    val dLeft = abs(u - (lc - 0.042f))
                    val dRight = abs(u - (lc + 0.042f))
                    val dMin = minOf(dLeft, dRight)
                    if (dMin < 0.028f) {
                        val wear = 1f - dMin / 0.028f
                        luma -= wear * 11f
                    }
                }

                // Crisp weathered shoulder lines (u ~ 0.035 and 0.965)
                var r = luma
                var g = luma + 1f
                var b = luma + 3f

                val edgeLeft = abs(u - 0.032f)
                val edgeRight = abs(u - 0.968f)
                if (edgeLeft < 0.011f || edgeRight < 0.011f) {
                    val paintWear = 0.82f + fine * 0.18f
                    r = 228f * paintWear
                    g = 232f * paintWear
                    b = 236f * paintWear
                }

                // Dashed lane dividers at u = 0.27, 0.50, 0.73 (center double dashed / crisp white)
                val isDashV = (v % 0.50f) < 0.23f
                if (isDashV) {
                    for (divU in floatArrayOf(0.268f, 0.50f, 0.732f)) {
                        if (abs(u - divU) < 0.0085f) {
                            val paintWear = 0.80f + fine * 0.20f
                            r = 236f * paintWear
                            g = 240f * paintWear
                            b = 244f * paintWear
                        }
                    }
                }

                val ri = r.toInt().coerceIn(0, 255)
                val gi = g.toInt().coerceIn(0, 255)
                val bi = b.toInt().coerceIn(0, 255)
                pixels[y * w + x] = Color.rgb(ri, gi, bi)
            }
        }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return uploadBitmapTexture(bmp, repeat = true)
    }

    private fun createAsphaltNormalTexture(): Int {
        val w = 256
        val h = 256
        val heightMap = FloatArray(w * h)
        for (y in 0 until h) {
            val v = y.toFloat() / h
            for (x in 0 until w) {
                val u = x.toFloat() / w
                val grit = hash2(x, y) * 0.65f + hash2(x / 2, y / 2) * 0.35f
                val longitudinalRut = sin(u * 8f * PI.toFloat()) * 0.15f
                val crack = if (abs(sin(v * 6.283f * 2f + u * 3f)) < 0.03f) -0.35f else 0f
                heightMap[y * w + x] = grit + longitudinalRut + crack
            }
        }

        val pixels = IntArray(w * h)
        val strength = 2.6f
        for (y in 0 until h) {
            val yUp = (y - 1 + h) % h
            val yDn = (y + 1) % h
            for (x in 0 until w) {
                val xLt = (x - 1 + w) % w
                val xRt = (x + 1) % w
                val dx = (heightMap[y * w + xRt] - heightMap[y * w + xLt]) * strength
                val dy = (heightMap[yDn * w + x] - heightMap[yUp * w + x]) * strength
                val nx = -dx
                val ny = -dy
                val nz = 1.0f
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                val r = ((nx / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val g = ((ny / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val b = ((nz / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                pixels[y * w + x] = Color.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return uploadBitmapTexture(bmp, repeat = true)
    }

    private fun createWaterNormalTexture(): Int {
        val w = 256
        val h = 256
        val waveH = FloatArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() / h) * 2f * PI.toFloat()
            for (x in 0 until w) {
                val u = (x.toFloat() / w) * 2f * PI.toFloat()
                val hVal =
                    sin(u * 2f + v * 3f) * 0.45f +
                    cos(u * 5f - v * 2f) * 0.30f +
                    sin(u * 7f + v * 6f) * 0.16f +
                    cos(u * 11f - v * 9f) * 0.09f
                waveH[y * w + x] = hVal
            }
        }

        val pixels = IntArray(w * h)
        val strength = 1.85f
        for (y in 0 until h) {
            val yUp = (y - 1 + h) % h
            val yDn = (y + 1) % h
            for (x in 0 until w) {
                val xLt = (x - 1 + w) % w
                val xRt = (x + 1) % w
                val dx = (waveH[y * w + xRt] - waveH[y * w + xLt]) * strength
                val dy = (waveH[yDn * w + x] - waveH[yUp * w + x]) * strength
                val nx = -dx
                val ny = -dy
                val nz = 1.0f
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                val r = ((nx / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val g = ((ny / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val b = ((nz / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                pixels[y * w + x] = Color.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return uploadBitmapTexture(bmp, repeat = true)
    }

    private fun createSoftSpriteTexture(): Int {
        val s = 128
        val pixels = IntArray(s * s)
        for (y in 0 until s) {
            val dy = (y + 0.5f) / s * 2f - 1f
            for (x in 0 until s) {
                val dx = (x + 0.5f) / s * 2f - 1f
                val r2 = dx * dx + dy * dy
                val alpha = (exp((-r2 * 4.2f).toDouble()) * (1f - r2).coerceAtLeast(0f)).toFloat()
                val ai = (alpha * 255f).toInt().coerceIn(0, 255)
                pixels[y * s + x] = Color.argb(ai, 255, 255, 255)
            }
        }
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        return uploadBitmapTexture(bmp, repeat = false)
    }

    fun release() {
        GLES30.glDeleteTextures(
            4,
            intArrayOf(asphaltAlbedoTex, asphaltNormalTex, waterNormalTex, softSpriteTex),
            0
        )
    }
}
