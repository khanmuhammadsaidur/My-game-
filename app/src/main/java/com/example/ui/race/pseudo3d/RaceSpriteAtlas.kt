package com.example.ui.race.pseudo3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.GraphicsQuality
import com.example.model.TrackId
import com.example.ui.race.TrafficKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ScenerySpriteKind {
    PALM_TREE,
    BUSH,
    COASTAL_ROCK,
    HIGHWAY_SIGN,
    PINE_TREE,
    STREET_LAMP
}

data class EnvironmentLayerSet(
    val skyBitmap: Bitmap,
    val mountainBitmap: Bitmap,
    val coastOrMidBitmap: Bitmap,
    val asphaltTexture: Bitmap
)

/**
 * Preloads and caches high-resolution photorealistic layered backgrounds, tileable asphalt
 * textures, multi-pose player car sprites, traffic vehicles, and roadside props so racing and
 * showroom previews run at 60 FPS with zero per-frame bitmap allocations.
 */
object RaceSpriteAtlas {
    private val envCache = HashMap<String, EnvironmentLayerSet>()
    private val trafficCache = HashMap<String, Bitmap>()
    private val propCache = HashMap<String, Bitmap>()

    @Synchronized
    fun getEnvironment(
        context: Context,
        trackId: TrackId,
        quality: GraphicsQuality
    ): EnvironmentLayerSet {
        val key = "${trackId.name}_${quality.name}"
        return envCache.getOrPut(key) {
            buildEnvironmentSet(context, trackId, quality)
        }
    }

    @Synchronized
    fun getTrafficSprite(
        kind: TrafficKind,
        argbColor: Int,
        quality: GraphicsQuality
    ): Bitmap {
        // Bucket color slightly to keep cache compact while preserving visual diversity
        val quantized = (argbColor and 0xFFF8F8F8.toInt())
        val key = "${kind.name}_${quantized}_${quality.name}"
        return trafficCache.getOrPut(key) {
            val scale = when (quality) {
                GraphicsQuality.LOW -> 0.60f
                GraphicsQuality.MEDIUM -> 0.80f
                GraphicsQuality.HIGH -> 1.0f
            }
            val w = (300 * scale).toInt()
            val h = (210 * scale).toInt()
            renderTrafficBitmap(w, h, kind, argbColor)
        }
    }

    @Synchronized
    fun getScenerySprite(
        kind: ScenerySpriteKind,
        quality: GraphicsQuality
    ): Bitmap {
        val key = "${kind.name}_${quality.name}"
        return propCache.getOrPut(key) {
            val scale = when (quality) {
                GraphicsQuality.LOW -> 0.60f
                GraphicsQuality.MEDIUM -> 0.80f
                GraphicsQuality.HIGH -> 1.0f
            }
            when (kind) {
                ScenerySpriteKind.PALM_TREE -> renderPalmTreeBitmap((260 * scale).toInt(), (360 * scale).toInt())
                ScenerySpriteKind.BUSH -> renderBushBitmap((180 * scale).toInt(), (130 * scale).toInt())
                ScenerySpriteKind.COASTAL_ROCK -> renderRockBitmap((180 * scale).toInt(), (130 * scale).toInt())
                ScenerySpriteKind.HIGHWAY_SIGN -> renderHighwaySignBitmap((170 * scale).toInt(), (240 * scale).toInt())
                ScenerySpriteKind.PINE_TREE -> renderPineTreeBitmap((210 * scale).toInt(), (340 * scale).toInt())
                ScenerySpriteKind.STREET_LAMP -> renderStreetLampBitmap((160 * scale).toInt(), (340 * scale).toInt())
            }
        }
    }

    /**
     * Pre-warms track environment, traffic & roadside props so mid-race frame pacing stays locked.
     */
    fun prewarmTrackEnvironmentAndProps(
        context: Context,
        trackId: TrackId,
        quality: GraphicsQuality
    ) {
        getEnvironment(context, trackId, quality)
        val propKinds = when (trackId) {
            TrackId.COASTAL_HIGHWAY -> listOf(
                ScenerySpriteKind.PALM_TREE,
                ScenerySpriteKind.BUSH,
                ScenerySpriteKind.COASTAL_ROCK,
                ScenerySpriteKind.HIGHWAY_SIGN
            )
            TrackId.MOUNTAIN_ROAD -> listOf(
                ScenerySpriteKind.PINE_TREE,
                ScenerySpriteKind.COASTAL_ROCK,
                ScenerySpriteKind.BUSH,
                ScenerySpriteKind.HIGHWAY_SIGN
            )
            TrackId.CITY_EXPRESSWAY -> listOf(
                ScenerySpriteKind.STREET_LAMP,
                ScenerySpriteKind.HIGHWAY_SIGN,
                ScenerySpriteKind.BUSH
            )
        }
        propKinds.forEach { getScenerySprite(it, quality) }
        val sampleColors = listOf(
            0xFFE2E8F0.toInt(),
            0xFF2563EB.toInt(),
            0xFFB91C1C.toInt(),
            0xFF475569.toInt(),
            0xFFFACC15.toInt(),
            0xFF1F2937.toInt()
        )
        TrafficKind.entries.forEachIndexed { idx, kind ->
            getTrafficSprite(kind, sampleColors[idx % sampleColors.size], quality)
        }
    }

    private fun buildEnvironmentSet(
        context: Context,
        trackId: TrackId,
        quality: GraphicsQuality
    ): EnvironmentLayerSet {
        val layerW = when (quality) {
            GraphicsQuality.LOW -> 768
            GraphicsQuality.MEDIUM -> 1024
            GraphicsQuality.HIGH -> 1280
        }
        val skyH = (layerW * 0.34f).toInt()
        val midH = (layerW * 0.24f).toInt()
        val asphaltSize = when (quality) {
            GraphicsQuality.LOW -> 256
            GraphicsQuality.MEDIUM -> 384
            GraphicsQuality.HIGH -> 512
        }

        val skyBmp = renderSkyLayer(layerW, skyH, trackId)
        val mtnBmp = renderMountainLayer(layerW, midH, trackId)
        val coastBmp = renderCoastOrMidgroundLayer(context, layerW, midH, trackId)
        val asphaltBmp = renderAsphaltTexture(asphaltSize, trackId)
        return EnvironmentLayerSet(skyBmp, mtnBmp, coastBmp, asphaltBmp)
    }

    private fun renderSkyLayer(
        width: Int,
        height: Int,
        trackId: TrackId
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val (topCol, midCol, botCol) = when (trackId) {
            TrackId.COASTAL_HIGHWAY -> Triple(0xFF4A78A6.toInt(), 0xFFAEC7DC.toInt(), 0xFFFCE6C3.toInt())
            TrackId.MOUNTAIN_ROAD -> Triple(0xFF314761.toInt(), 0xFFC77D44.toInt(), 0xFFFBD285.toInt())
            TrackId.CITY_EXPRESSWAY -> Triple(0xFF1D2430.toInt(), 0xFF3E4C61.toInt(), 0xFF7D8FA3.toInt())
        }
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(topCol, midCol, botCol),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // Warm golden-hour sun bloom & wispy backlit clouds
        val sunX = width * if (trackId == TrackId.CITY_EXPRESSWAY) 0.72f else 0.78f
        val sunY = height * 0.56f
        paint.shader = RadialGradient(
            sunX, sunY, width * 0.32f,
            intArrayOf(
                if (trackId == TrackId.CITY_EXPRESSWAY) 0x55DCE6F2 else 0xEEFFF7E2.toInt(),
                if (trackId == TrackId.CITY_EXPRESSWAY) 0x229DB0C4 else 0x77FDBA74,
                AndroidColor.TRANSPARENT
            ),
            floatArrayOf(0f, 0.34f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(sunX, sunY, width * 0.32f, paint)
        paint.shader = null

        val rng = Random(trackId.ordinal * 91 + 7)
        for (i in 0 until 14) {
            val cx = rng.nextFloat() * width
            val cy = height * (0.14f + rng.nextFloat() * 0.48f)
            val rx = width * (0.08f + rng.nextFloat() * 0.14f)
            val ry = height * (0.04f + rng.nextFloat() * 0.06f)
            paint.color = when (trackId) {
                TrackId.COASTAL_HIGHWAY -> 0x45FFF8EB
                TrackId.MOUNTAIN_ROAD -> 0x44FDE3BA
                TrackId.CITY_EXPRESSWAY -> 0x359BAAC0
            }
            canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), paint)
        }
        return bmp
    }

    private fun renderMountainLayer(width: Int, height: Int, trackId: TrackId): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()

        // Tileable distant hazy ridge (loops cleanly because start y == end y)
        fun drawRidge(amp: Float, phase: Float, baseFrac: Float, topColor: Int, botColor: Int) {
            val path = Path()
            val steps = 72
            path.moveTo(0f, h)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val angle = t * 2f * PI.toFloat()
                val ridge = sin(angle * 2f + phase) * 0.55f +
                    cos(angle * 3f + phase * 1.4f) * 0.30f +
                    sin(angle * 5f + 0.8f) * 0.15f
                val y = h * baseFrac - (ridge * 0.5f + 0.5f) * amp
                path.lineTo(t * w, y)
            }
            path.lineTo(w, h)
            path.close()
            paint.shader = LinearGradient(0f, h * (baseFrac - 0.55f), 0f, h, topColor, botColor, Shader.TileMode.CLAMP)
            canvas.drawPath(path, paint)
            paint.shader = null
        }

        when (trackId) {
            TrackId.COASTAL_HIGHWAY -> {
                drawRidge(h * 0.52f, 0.3f, 0.82f, 0xFF7B90A6.toInt(), 0xFFA2B5C7.toInt())
                drawRidge(h * 0.44f, 1.9f, 0.90f, 0xFF6B7763.toInt(), 0xFF8C8E79.toInt())
            }
            TrackId.MOUNTAIN_ROAD -> {
                drawRidge(h * 0.68f, 0.4f, 0.82f, 0xFF47576C.toInt(), 0xFF847A75.toInt())
                drawRidge(h * 0.50f, 2.2f, 0.92f, 0xFF2B4132.toInt(), 0xFF4C5B44.toInt())
            }
            TrackId.CITY_EXPRESSWAY -> {
                drawRidge(h * 0.38f, 0.8f, 0.88f, 0xFF283242.toInt(), 0xFF3E4B5E.toInt())
                // Distant city skyline towers
                val rng = Random(404)
                val bCount = 26
                val bw = w / bCount
                for (i in 0 until bCount) {
                    val bh = h * (0.25f + rng.nextFloat() * 0.52f)
                    paint.color = if (i % 2 == 0) 0xFF1F2735.toInt() else 0xFF2B3547.toInt()
                    canvas.drawRect(i * bw, h - bh, (i + 1) * bw - 2f, h, paint)
                    // Subtle warm office windows
                    paint.color = 0x55FDE68A
                    var wy = h - bh + 8f
                    while (wy < h - 10f) {
                        var wx = i * bw + 4f
                        while (wx < (i + 1) * bw - 6f) {
                            if (rng.nextFloat() < 0.35f) {
                                canvas.drawRect(wx, wy, wx + 3f, wy + 4f, paint)
                            }
                            wx += 7f
                        }
                        wy += 9f
                    }
                }
            }
        }
        return bmp
    }

    private fun renderCoastOrMidgroundLayer(
        context: Context,
        width: Int,
        height: Int,
        trackId: TrackId
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()

        when (trackId) {
            TrackId.COASTAL_HIGHWAY -> {
                // Right/Open Ocean band + Sunlit Golden-Lit Rocky Coastal Headlands on Left
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(0xFF5690BC.toInt(), 0xFF296FA3.toInt(), 0xFF1D5A8B.toInt()),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, h * 0.25f, w, h, paint)
                paint.shader = null

                // Shimmering golden-hour sun reflection path on the sea
                paint.shader = RadialGradient(
                    w * 0.78f, h * 0.32f, w * 0.26f,
                    intArrayOf(0xAAFFF5D6.toInt(), 0x44FDE0A6, AndroidColor.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(RectF(w * 0.50f, h * 0.18f, w * 1.05f, h * 0.96f), paint)
                paint.shader = null

                // Crisp ocean wave glints
                val rng = Random(77)
                for (i in 0 until 85) {
                    val wx = rng.nextFloat() * w
                    val wy = h * (0.30f + rng.nextFloat() * 0.65f)
                    val len = 10f + rng.nextFloat() * 34f
                    paint.color = if (i % 4 == 0) 0x88FFF6DB.toInt() else 0x55CBE7F8
                    paint.strokeWidth = 1.6f
                    canvas.drawLine(wx, wy, wx + len, wy, paint)
                }

                // Sunlit rocky cliff promontories descending into the water
                val cliffPath = Path().apply {
                    moveTo(0f, h * 0.10f)
                    lineTo(w * 0.16f, h * 0.04f)
                    lineTo(w * 0.31f, h * 0.38f)
                    lineTo(w * 0.46f, h * 0.55f)
                    lineTo(w * 0.56f, h * 0.76f)
                    lineTo(w * 0.56f, h)
                    lineTo(0f, h)
                    close()
                }
                paint.shader = LinearGradient(
                    0f, 0f, w * 0.56f, h,
                    intArrayOf(0xFF9C7B4C.toInt(), 0xFF6B593B.toInt(), 0xFF3E4532.toInt()),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(cliffPath, paint)
                paint.shader = null

                // Warm sunlit foliage & golden rock facets on cliff
                paint.color = 0x99D4A662.toInt()
                val sunFacet = Path().apply {
                    moveTo(w * 0.04f, h * 0.14f)
                    lineTo(w * 0.16f, h * 0.06f)
                    lineTo(w * 0.25f, h * 0.42f)
                    lineTo(w * 0.12f, h * 0.62f)
                    close()
                }
                canvas.drawPath(sunFacet, paint)
            }
            TrackId.MOUNTAIN_ROAD -> {
                paint.shader = LinearGradient(
                    0f, h * 0.2f, 0f, h,
                    0xFF354A33.toInt(),
                    0xFF1F2D21.toInt(),
                    Shader.TileMode.CLAMP
                )
                val ridge = Path().apply {
                    moveTo(0f, h * 0.45f)
                    lineTo(w * 0.28f, h * 0.20f)
                    lineTo(w * 0.52f, h * 0.42f)
                    lineTo(w * 0.78f, h * 0.18f)
                    lineTo(w, h * 0.44f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                canvas.drawPath(ridge, paint)
                paint.shader = null
            }
            TrackId.CITY_EXPRESSWAY -> {
                paint.shader = LinearGradient(
                    0f, h * 0.3f, 0f, h,
                    0xFF1E2634.toInt(),
                    0xFF131822.toInt(),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, h * 0.45f, w, h, paint)
                paint.shader = null
            }
        }
        return bmp
    }

    private fun renderAsphaltTexture(size: Int, trackId: TrackId): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val baseColor = when (trackId) {
            TrackId.COASTAL_HIGHWAY -> 0xFF34383F.toInt()
            TrackId.MOUNTAIN_ROAD -> 0xFF2F3339.toInt()
            TrackId.CITY_EXPRESSWAY -> 0xFF252A33.toInt()
        }
        canvas.drawColor(baseColor)

        // Subtle longitudinal tire-polish wear bands
        paint.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(0x18FFFFFF, 0x26000000, 0x10FFFFFF, 0x24000000, 0x16FFFFFF),
            floatArrayOf(0f, 0.24f, 0.50f, 0.76f, 1f),
            Shader.TileMode.REPEAT
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        // Fine realistic asphalt mineral aggregate & micro-speckle
        val rng = Random(trackId.ordinal * 313 + 17)
        val count = size * size / 6
        for (i in 0 until count) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val bright = rng.nextBoolean()
            paint.color = if (bright) 0x1CFFFFFF else 0x22000000
            val r = 0.8f + rng.nextFloat() * 1.4f
            canvas.drawRect(x, y, x + r, y + r * 1.8f, paint)
        }
        return bmp
    }

    /**
     * Renders realistic rear-facing traffic vehicles (Sedan, Taxi, Coupe, SUV, Truck, Van)
     * with depth shading, window tint, bumpers, tires, and taillights.
     */
    private fun renderTrafficBitmap(
        width: Int,
        height: Int,
        kind: TrafficKind,
        argbColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.5f
        val baseY = h * 0.89f

        val r = AndroidColor.red(argbColor)
        val g = AndroidColor.green(argbColor)
        val b = AndroidColor.blue(argbColor)
        val darker = AndroidColor.rgb((r * 0.55f).toInt(), (g * 0.55f).toInt(), (b * 0.55f).toInt())
        val lighter = AndroidColor.rgb(
            (r + (255 - r) * 0.35f).toInt().coerceAtMost(255),
            (g + (255 - g) * 0.35f).toInt().coerceAtMost(255),
            (b + (255 - b) * 0.35f).toInt().coerceAtMost(255)
        )

        val halfW = w * when (kind) {
            TrafficKind.TRUCK -> 0.40f
            TrafficKind.VAN, TrafficKind.SUV -> 0.37f
            TrafficKind.COUPE -> 0.35f
            else -> 0.34f
        }
        val bodyH = h * when (kind) {
            TrafficKind.TRUCK -> 0.68f
            TrafficKind.VAN -> 0.60f
            TrafficKind.SUV -> 0.54f
            TrafficKind.COUPE -> 0.38f
            else -> 0.44f
        }

        // Contact shadow
        paint.shader = RadialGradient(
            cx, baseY + h * 0.02f, halfW * 1.15f,
            intArrayOf(0xCC06080B.toInt(), AndroidColor.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(RectF(cx - halfW * 1.12f, baseY - h * 0.06f, cx + halfW * 1.12f, baseY + h * 0.08f), paint)
        paint.shader = null

        // Tires
        val tireW = halfW * 0.22f
        val tireH = h * 0.16f
        paint.color = 0xFF101216.toInt()
        for (side in listOf(-1f, 1f)) {
            val tx = cx + side * halfW * 0.80f
            canvas.drawRoundRect(RectF(tx - tireW * 0.5f, baseY - tireH * 0.85f, tx + tireW * 0.5f, baseY), 6f, 6f, paint)
        }

        val topY = baseY - bodyH
        when (kind) {
            TrafficKind.TRUCK -> {
                // Tall box cargo trailer + rear mudflaps + roll-up door
                paint.shader = LinearGradient(cx - halfW, topY, cx + halfW, baseY - tireH * 0.5f, lighter, 0xFF9CA3AF.toInt(), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(RectF(cx - halfW, topY, cx + halfW, baseY - tireH * 0.45f), 8f, 8f, paint)
                paint.shader = null
                paint.color = 0xFFD1D5DB.toInt()
                canvas.drawRect(cx - halfW * 0.84f, topY + bodyH * 0.08f, cx + halfW * 0.84f, baseY - tireH * 0.65f, paint)
                // Horizontal roll-up door seams
                paint.color = 0xFF94A3B8.toInt()
                paint.strokeWidth = 2f
                var sy = topY + bodyH * 0.18f
                while (sy < baseY - tireH * 0.72f) {
                    canvas.drawLine(cx - halfW * 0.84f, sy, cx + halfW * 0.84f, sy, paint)
                    sy += bodyH * 0.12f
                }
                // Rear steel bumper
                paint.color = 0xFF1E222A.toInt()
                canvas.drawRect(cx - halfW * 0.96f, baseY - tireH * 0.55f, cx + halfW * 0.96f, baseY - tireH * 0.26f, paint)
            }
            TrafficKind.VAN, TrafficKind.SUV -> {
                // Full height boxy rear body
                paint.shader = LinearGradient(cx, topY, cx, baseY - tireH * 0.4f, lighter, argbColor, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(RectF(cx - halfW, topY, cx + halfW, baseY - tireH * 0.4f), 14f, 14f, paint)
                paint.shader = null
                // Dark rear window
                paint.color = 0xFF111620.toInt()
                canvas.drawRoundRect(
                    RectF(cx - halfW * 0.78f, topY + bodyH * 0.10f, cx + halfW * 0.78f, topY + bodyH * 0.44f),
                    8f, 8f, paint
                )
                // Lower bumper
                paint.color = darker
                canvas.drawRoundRect(
                    RectF(cx - halfW * 0.98f, baseY - tireH * 0.68f, cx + halfW * 0.98f, baseY - tireH * 0.32f),
                    6f, 6f, paint
                )
            }
            else -> {
                // Sedan, Taxi, Coupe
                val deckY = baseY - bodyH * 0.62f
                // Cabin greenhouse
                val roofW = halfW * 0.74f
                val cabinPath = Path().apply {
                    moveTo(cx - roofW * 0.82f, topY)
                    lineTo(cx + roofW * 0.82f, topY)
                    lineTo(cx + halfW * 0.90f, deckY)
                    lineTo(cx - halfW * 0.90f, deckY)
                    close()
                }
                paint.shader = LinearGradient(cx, topY, cx, deckY, lighter, argbColor, Shader.TileMode.CLAMP)
                canvas.drawPath(cabinPath, paint)
                paint.shader = null

                // Tinted rear windshield
                val glassPath = Path().apply {
                    moveTo(cx - roofW * 0.68f, topY + bodyH * 0.08f)
                    lineTo(cx + roofW * 0.68f, topY + bodyH * 0.08f)
                    lineTo(cx + halfW * 0.76f, deckY - bodyH * 0.03f)
                    lineTo(cx - halfW * 0.76f, deckY - bodyH * 0.03f)
                    close()
                }
                paint.color = 0xFF0E131B.toInt()
                canvas.drawPath(glassPath, paint)

                // Taxi roof beacon
                if (kind == TrafficKind.TAXI) {
                    paint.color = 0xFFFDE047.toInt()
                    canvas.drawRoundRect(RectF(cx - w * 0.08f, topY - h * 0.06f, cx + w * 0.08f, topY + 2f), 4f, 4f, paint)
                }

                // Trunk & rear bumper
                paint.shader = LinearGradient(cx, deckY, cx, baseY - tireH * 0.35f, argbColor, darker, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(
                    RectF(cx - halfW, deckY - 3f, cx + halfW, baseY - tireH * 0.34f),
                    12f, 12f, paint
                )
                paint.shader = null
            }
        }

        // License plate + Glowing Red Taillights
        val tailY = baseY - bodyH * 0.34f
        paint.color = 0xFFF1F5F9.toInt()
        canvas.drawRoundRect(RectF(cx - halfW * 0.22f, tailY + bodyH * 0.02f, cx + halfW * 0.22f, tailY + bodyH * 0.14f), 3f, 3f, paint)

        for (side in listOf(-1f, 1f)) {
            val tx = cx + side * halfW * 0.76f
            paint.shader = RadialGradient(tx, tailY, w * 0.07f, intArrayOf(0x88EF4444.toInt(), AndroidColor.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(tx, tailY, w * 0.07f, paint)
            paint.shader = null

            paint.color = 0xFFEF233C.toInt()
            canvas.drawRoundRect(
                RectF(tx - halfW * 0.16f, tailY - bodyH * 0.06f, tx + halfW * 0.16f, tailY + bodyH * 0.06f),
                4f, 4f, paint
            )
        }
        return bmp
    }

    private fun renderPalmTreeBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.48f

        // Gently curved textured palm trunk with golden-hour rim light
        val trunkPath = Path().apply {
            moveTo(cx - w * 0.065f, h * 0.98f)
            quadTo(cx - w * 0.02f, h * 0.56f, cx + w * 0.03f, h * 0.28f)
            lineTo(cx + w * 0.075f, h * 0.28f)
            quadTo(cx + w * 0.04f, h * 0.58f, cx + w * 0.025f, h * 0.98f)
            close()
        }
        paint.shader = LinearGradient(cx - w * 0.05f, h * 0.3f, cx + w * 0.08f, h * 0.95f, 0xFF8C6D46.toInt(), 0xFF4F3B24.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(trunkPath, paint)
        paint.shader = null

        // Bark segment rings
        paint.color = 0x442A1E12
        paint.strokeWidth = 2.2f
        for (i in 0..11) {
            val y = h * (0.32f + i * 0.054f)
            canvas.drawLine(cx - w * 0.03f, y, cx + w * 0.05f, y + 3f, paint)
        }

        // Layered tropical palm fronds lit by warm golden sunlight
        val crownX = cx + w * 0.05f
        val crownY = h * 0.27f
        val frondAngles = listOf(-160f, -128f, -92f, -55f, -20f, 12f, 36f, 146f, 174f)
        frondAngles.forEachIndexed { idx, deg ->
            val rad = deg * PI.toFloat() / 180f
            val frondLen = w * (0.34f + (idx % 3) * 0.05f)
            val endX = crownX + cos(rad) * frondLen
            val endY = crownY + sin(rad) * frondLen * 0.72f + frondLen * 0.24f
            val midX = (crownX + endX) * 0.5f
            val midY = minOf(crownY, endY) - h * 0.045f

            paint.color = if (deg > -90f && deg < 40f) 0xFF4A6B29.toInt() else 0xFF2E4B1D.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = w * 0.022f
            val stem = Path().apply {
                moveTo(crownX, crownY)
                quadTo(midX, midY, endX, endY)
            }
            canvas.drawPath(stem, paint)

            // Individual palm leaflets along the frond spine
            paint.style = Paint.Style.FILL
            val steps = 11
            for (s in 1..steps) {
                val t = s.toFloat() / steps
                val omt = 1f - t
                val lx = omt * omt * crownX + 2f * omt * t * midX + t * t * endX
                val ly = omt * omt * crownY + 2f * omt * t * midY + t * t * endY
                val leafLen = w * 0.08f * (1f - t * 0.45f)
                paint.color = if (s % 2 == 0) 0xFF5D7B31.toInt() else 0xFF335220.toInt()
                canvas.drawLine(lx, ly, lx + cos(rad + 1.1f) * leafLen, ly + leafLen * 0.65f, paint.apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.015f
                })
                canvas.drawLine(lx, ly, lx + cos(rad - 1.1f) * leafLen, ly + leafLen * 0.55f, paint)
            }
            paint.style = Paint.Style.FILL
        }
        return bmp
    }

    private fun renderBushBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        val puffs = listOf(
            Triple(0.28f, 0.62f, 0.24f),
            Triple(0.72f, 0.64f, 0.23f),
            Triple(0.42f, 0.46f, 0.26f),
            Triple(0.60f, 0.48f, 0.24f),
            Triple(0.50f, 0.58f, 0.27f)
        )
        puffs.forEachIndexed { idx, (xf, yf, rf) ->
            paint.shader = RadialGradient(
                w * xf - w * 0.05f, h * yf - h * 0.08f, w * rf,
                intArrayOf(if (idx % 2 == 0) 0xFF5E7E36.toInt() else 0xFF4B6929.toInt(), 0xFF263B17.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(w * xf, h * yf, w * rf, paint)
        }
        paint.shader = null
        return bmp
    }

    private fun renderRockBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        val p = Path().apply {
            moveTo(w * 0.08f, h * 0.90f)
            lineTo(w * 0.22f, h * 0.34f)
            lineTo(w * 0.48f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.30f)
            lineTo(w * 0.92f, h * 0.88f)
            close()
        }
        paint.shader = LinearGradient(w * 0.3f, h * 0.1f, w * 0.8f, h * 0.9f, 0xFFB89668.toInt(), 0xFF5D4C38.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(p, paint)
        paint.shader = null
        // Sunlit warm rock facet
        val facet = Path().apply {
            moveTo(w * 0.48f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.30f)
            lineTo(w * 0.62f, h * 0.72f)
            lineTo(w * 0.42f, h * 0.56f)
            close()
        }
        paint.color = 0x55FDE2B8
        canvas.drawPath(facet, paint)
        return bmp
    }

    private fun renderHighwaySignBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = 0xFF94A3B8.toInt()
        canvas.drawRect(w * 0.46f, h * 0.36f, w * 0.54f, h * 0.98f, paint)

        paint.color = 0xFFF59E0B.toInt()
        canvas.drawRoundRect(RectF(w * 0.16f, h * 0.08f, w * 0.84f, h * 0.44f), 10f, 10f, paint)
        paint.color = 0xFF111827.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = w * 0.03f
        canvas.drawRoundRect(RectF(w * 0.21f, h * 0.12f, w * 0.79f, h * 0.40f), 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        // Directional chevron on sign
        val chevron = Path().apply {
            moveTo(w * 0.36f, h * 0.19f)
            lineTo(w * 0.62f, h * 0.26f)
            lineTo(w * 0.36f, h * 0.33f)
            lineTo(w * 0.44f, h * 0.26f)
            close()
        }
        canvas.drawPath(chevron, paint)
        return bmp
    }

    private fun renderPineTreeBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = 0xFF4B3624.toInt()
        canvas.drawRect(w * 0.45f, h * 0.72f, w * 0.55f, h * 0.98f, paint)
        for (tier in 0 until 3) {
            val topY = h * (0.06f + tier * 0.18f)
            val botY = h * (0.44f + tier * 0.18f)
            val halfW = w * (0.24f + tier * 0.10f)
            val p = Path().apply {
                moveTo(w * 0.5f, topY)
                lineTo(w * 0.5f + halfW, botY)
                lineTo(w * 0.5f - halfW, botY)
                close()
            }
            paint.shader = LinearGradient(w * 0.25f, topY, w * 0.75f, botY, 0xFF3E6135.toInt(), 0xFF1C321C.toInt(), Shader.TileMode.CLAMP)
            canvas.drawPath(p, paint)
        }
        paint.shader = null
        return bmp
    }

    private fun renderStreetLampBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.color = 0xFF64748B.toInt()
        canvas.drawRect(w * 0.44f, h * 0.10f, w * 0.52f, h * 0.98f, paint)
        canvas.drawRect(w * 0.44f, h * 0.08f, w * 0.86f, h * 0.12f, paint)
        paint.shader = RadialGradient(
            w * 0.80f, h * 0.16f, w * 0.26f,
            intArrayOf(0xEEFEF3C7.toInt(), 0x44FDE68A, AndroidColor.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w * 0.80f, h * 0.16f, w * 0.26f, paint)
        paint.shader = null
        paint.color = 0xFFFEF9C3.toInt()
        canvas.drawRoundRect(RectF(w * 0.72f, h * 0.11f, w * 0.88f, h * 0.15f), 4f, 4f, paint)
        return bmp
    }
}
