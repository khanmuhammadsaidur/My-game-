package com.example.ui.race.pseudo3d

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.example.model.CameraMode
import com.example.model.GraphicsQuality
import com.example.model.TrackId
import com.example.ui.race.ParticleKind
import com.example.ui.race.PickupKind
import com.example.ui.race.RaceEngine
import com.example.ui.race.RaceRenderSnapshot
import com.example.ui.race.TrafficKind
import com.example.ui.theme.RaceCarBitmapCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private class Pseudo3DRenderState(maxSegments: Int) {
    val segX = FloatArray(maxSegments + 1)
    val segY = FloatArray(maxSegments + 1)
    val segHalfW = FloatArray(maxSegments + 1)
    val segZ = FloatArray(maxSegments + 1)
    val segCurveWorld = FloatArray(maxSegments + 1)
    val segScale = FloatArray(maxSegments + 1)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val path = Path()
    val rectF = RectF()
    val srcRect = Rect()
    val shaderMatrix = Matrix()
}

private data class DepthPropItem(
    val zNorm: Float, // 0 = horizon, 1 = near camera
    val worldSide: Float, // negative = left, positive = right
    val kind: ScenerySpriteKind,
    val scaleFactor: Float
)

/**
 * 60 FPS Photo-Realistic Pseudo-3D Race Renderer.
 * Renders a curving, hilly coastal/mountain/city highway with parallax layers, textured asphalt,
 * double center markings, sea-side guardrails, scaled roadside sprites, sprite-swapped player car,
 * varied traffic vehicles, golden-hour bloom/glare, and speed/nitro motion streaks.
 */
@Composable
fun Pseudo3DRaceView(
    engine: RaceEngine,
    cameraMode: CameraMode,
    graphicsQuality: GraphicsQuality,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playerCarBitmap = remember(engine.carSpec.id) {
        RaceCarBitmapCache.get(context, engine.carSpec.id)
    }
    val snapshot = remember { RaceRenderSnapshot() }

    val segmentCount = when (graphicsQuality) {
        GraphicsQuality.LOW -> 72
        GraphicsQuality.MEDIUM -> 104
        GraphicsQuality.HIGH -> 132
    }
    val rs = remember(segmentCount) { Pseudo3DRenderState(segmentCount) }

    val envLayers = remember(engine.trackSpec.id, graphicsQuality) {
        RaceSpriteAtlas.getEnvironment(context, engine.trackSpec.id, graphicsQuality)
    }

    val asphaltShader = remember(envLayers.asphaltTexture) {
        BitmapShader(envLayers.asphaltTexture, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    LaunchedEffect(engine.trackSpec.id, graphicsQuality) {
        RaceSpriteAtlas.prewarmTrackEnvironmentAndProps(
            context = context,
            trackId = engine.trackSpec.id,
            quality = graphicsQuality
        )
    }

    // Touch engine state on composition frame so Compose invalidates the Canvas cleanly at 60 FPS
    val frameTick = engine.elapsedSeconds + engine.roadScroll

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read snapshot thread-safely (reference frameTick so Compose redraws every frame)
        @Suppress("UNUSED_VARIABLE")
        val _redrawTrigger = frameTick
        engine.copyRenderSnapshot(snapshot)

        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val trackId = snapshot.trackId
        val speedNorm = ((snapshot.speedKmh - 60f) / 290f).coerceIn(0f, 1.2f)
        val fovFactor = (snapshot.cameraFovDeg / 58f).coerceIn(0.9f, 1.45f)

        // Subtle camera shake at high speed / curb rumble / crash
        val shakeMag = snapshot.screenShake * w * 0.012f
        val shakeX = if (shakeMag > 0.1f) sin(snapshot.elapsedSeconds * 57f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.1f) cos(snapshot.elapsedSeconds * 63f) * shakeMag * 0.7f else 0f

        // Base horizon shifted by camera pitch & hill crest
        val cameraPitchShift = snapshot.carPitchDeg * h * 0.0045f
        val horizonCurveX = RaceEngine.roadCurveOffsetX(snapshot.distanceMeters, RaceEngine.VIEW_DISTANCE_M)
        val hillHorizonY = RaceEngine.roadHillOffsetY(snapshot.distanceMeters, RaceEngine.VIEW_DISTANCE_M)
        val baseHorizonY = (h * 0.42f + cameraPitchShift - hillHorizonY * h * 0.009f)
            .coerceIn(h * 0.28f, h * 0.56f)

        val roadCenterNearX = w * 0.5f - snapshot.cameraLagX * w * 0.26f + shakeX
        val roadNearY = h + shakeY
        val halfRoadNearW = w * 0.48f * fovFactor
        val halfRoadFarW = w * 0.030f

        // Precompute segment geometry from z=0 (horizon) to z=1 (bottom)
        val curveStrengthPx = w * 0.022f
        val hillStrengthPx = h * 0.011f
        for (i in 0..segmentCount) {
            val t = i.toFloat() / segmentCount // 0 = far horizon, 1 = near camera
            // Perspective non-linear mapping so road speeds up realistically toward bottom
            val depth = 1f - t
            val perspScale = 0.06f + t.pow(1.65f) * 0.94f
            val aheadMeters = depth.pow(1.45f) * RaceEngine.VIEW_DISTANCE_M
            val curveWorld = RaceEngine.roadCurveOffsetX(snapshot.distanceMeters, aheadMeters)
            val hillWorld = RaceEngine.roadHillOffsetY(snapshot.distanceMeters, aheadMeters)

            val sy = baseHorizonY + (roadNearY - baseHorizonY) * t.pow(1.38f) - hillWorld * hillStrengthPx * (1f - t * 0.7f)
            val sx = roadCenterNearX + curveWorld * curveStrengthPx * (1f - t * 0.85f)
            val hw = halfRoadFarW + (halfRoadNearW - halfRoadFarW) * perspScale

            rs.segX[i] = sx
            rs.segY[i] = sy
            rs.segHalfW[i] = hw
            rs.segZ[i] = t
            rs.segCurveWorld[i] = curveWorld
            rs.segScale[i] = perspScale
        }

        drawIntoCanvas { composeCanvas ->
            val nc = composeCanvas.nativeCanvas
            val p = rs.paint

            // 1. PARALLAX LAYER 1: SKY + GOLDEN-HOUR SUN & CLOUDS
            drawParallaxLayer(
                nc = nc,
                bmp = envLayers.skyBitmap,
                topY = 0f,
                bottomY = baseHorizonY + h * 0.08f,
                parallaxOffsetPx = horizonCurveX * w * 0.008f - snapshot.cameraLagX * w * 0.04f,
                screenW = w,
                paint = p,
                dstRect = rs.rectF
            )

            // 2. PARALLAX LAYER 2: DISTANT MOUNTAINS / SKYLINE
            val mtnH = h * 0.22f
            drawParallaxLayer(
                nc = nc,
                bmp = envLayers.mountainBitmap,
                topY = baseHorizonY - mtnH * 0.78f,
                bottomY = baseHorizonY + mtnH * 0.26f,
                parallaxOffsetPx = horizonCurveX * w * 0.016f - snapshot.cameraLagX * w * 0.08f,
                screenW = w,
                paint = p,
                dstRect = rs.rectF
            )

            // 3. PARALLAX LAYER 3: OCEAN & COASTAL CLIFFS HORIZON
            val coastH = h * 0.19f
            drawParallaxLayer(
                nc = nc,
                bmp = envLayers.coastOrMidBitmap,
                topY = baseHorizonY - coastH * 0.22f,
                bottomY = baseHorizonY + coastH * 0.78f,
                parallaxOffsetPx = horizonCurveX * w * 0.025f - snapshot.cameraLagX * w * 0.12f,
                screenW = w,
                paint = p,
                dstRect = rs.rectF
            )

            // 4. SEGMENTED GROUND & ROAD STRIPS (Cliff Embankment Left, Shimmering Sea Right, Asphalt Center)
            val stripePhase = (snapshot.distanceMeters * 0.18f) % 2f
            for (i in 0 until segmentCount) {
                val y0 = rs.segY[i]
                val y1 = rs.segY[i + 1]
                if (y1 <= y0 || y1 < baseHorizonY - 2f) continue

                val x0 = rs.segX[i]
                val x1 = rs.segX[i + 1]
                val hw0 = rs.segHalfW[i]
                val hw1 = rs.segHalfW[i + 1]
                val tMid = (rs.segZ[i] + rs.segZ[i + 1]) * 0.5f

                // Alternating distance band index for tactile speed feedback
                val depthMeters = (1f - tMid).pow(1.45f) * RaceEngine.VIEW_DISTANCE_M
                val bandParity = (((snapshot.distanceMeters + depthMeters) * 0.16f).toInt() and 1) == 0

                // Left Ground Strip (Coastal Cliff / Mountain Slope / Urban Shoulder)
                p.color = when (trackId) {
                    TrackId.COASTAL_HIGHWAY -> if (bandParity) 0xFF7D6544.toInt() else 0xFF6B5538.toInt()
                    TrackId.MOUNTAIN_ROAD -> if (bandParity) 0xFF3E4F33.toInt() else 0xFF314028.toInt()
                    TrackId.CITY_EXPRESSWAY -> if (bandParity) 0xFF212834.toInt() else 0xFF1A202B.toInt()
                }
                nc.drawRect(0f, y0, x1 - hw1 + 4f, y1 + 1f, p)

                // Right Ground Strip (Coastal Shimmering Pacific Ocean / Alpine / Urban)
                if (trackId == TrackId.COASTAL_HIGHWAY) {
                    // Narrow rocky cliff ledge right outside the sea guardrail, then ocean beyond
                    val cliffEdgeX = max(x0 + hw0, x1 + hw1) + hw1 * 0.24f
                    p.color = if (bandParity) 0xFF68553B.toInt() else 0xFF564631.toInt()
                    nc.drawRect(min(x0 + hw0, x1 + hw1) - 2f, y0, cliffEdgeX, y1 + 1f, p)

                    p.color = if (bandParity) 0xFF1F6396.toInt() else 0xFF256EA3.toInt()
                    nc.drawRect(cliffEdgeX - 2f, y0, w, y1 + 1f, p)

                    // Occasional sun-kissed whitecap glints on the sea
                    if ((i + (stripePhase * 3).toInt()) % 5 == 0 && tMid > 0.10f) {
                        p.color = 0x55FFF6DC
                        val waveStart = cliffEdgeX + (w - cliffEdgeX) * ((i * 37 % 7) / 9f + 0.08f)
                        nc.drawRect(waveStart, y0, waveStart + (w - cliffEdgeX) * 0.14f, min(y1, y0 + 2.5f), p)
                    }
                } else {
                    p.color = when (trackId) {
                        TrackId.MOUNTAIN_ROAD -> if (bandParity) 0xFF36472C.toInt() else 0xFF2B3A23.toInt()
                        else -> if (bandParity) 0xFF202632.toInt() else 0xFF191E28.toInt()
                    }
                    nc.drawRect(min(x0 + hw0, x1 + hw1) - 2f, y0, w, y1 + 1f, p)
                }

                // Shoulder gravel / curb apron next to asphalt
                val shW0 = hw0 * 1.13f
                val shW1 = hw1 * 1.13f
                rs.path.reset()
                rs.path.moveTo(x0 - shW0, y0)
                rs.path.lineTo(x0 + shW0, y0)
                rs.path.lineTo(x1 + shW1, y1 + 0.8f)
                rs.path.lineTo(x1 - shW1, y1 + 0.8f)
                rs.path.close()
                p.color = when (trackId) {
                    TrackId.COASTAL_HIGHWAY -> if (bandParity) 0xFF9C8461.toInt() else 0xFF887252.toInt()
                    TrackId.MOUNTAIN_ROAD -> if (bandParity) 0xFF6B5D4D.toInt() else 0xFF5A4E40.toInt()
                    TrackId.CITY_EXPRESSWAY -> if (bandParity) 0xFF333B49.toInt() else 0xFF29303D.toInt()
                }
                nc.drawPath(rs.path, p)

                // Main Asphalt Quad
                rs.path.reset()
                rs.path.moveTo(x0 - hw0, y0)
                rs.path.lineTo(x0 + hw0, y0)
                rs.path.lineTo(x1 + hw1, y1 + 0.8f)
                rs.path.lineTo(x1 - hw1, y1 + 0.8f)
                rs.path.close()

                if (graphicsQuality != GraphicsQuality.LOW) {
                    val texScale = (hw1 / 160f).coerceIn(0.25f, 3.0f)
                    rs.shaderMatrix.reset()
                    rs.shaderMatrix.setScale(texScale, texScale * 1.4f)
                    rs.shaderMatrix.postTranslate(x1 - hw1, (snapshot.distanceMeters * 6.5f) % envLayers.asphaltTexture.height)
                    asphaltShader.setLocalMatrix(rs.shaderMatrix)
                    rs.shaderPaint.shader = asphaltShader
                    nc.drawPath(rs.path, rs.shaderPaint)

                    // Subtle distance atmospheric haze & wet sheen on asphalt
                    if (tMid < 0.28f) {
                        p.color = AndroidColor.argb(((0.28f - tMid) / 0.28f * 75f).toInt(), 235, 208, 172)
                        nc.drawPath(rs.path, p)
                    } else if (snapshot.rainActive) {
                        p.color = 0x223B4D63
                        nc.drawPath(rs.path, p)
                    }
                } else {
                    p.color = if (bandParity) 0xFF363A42.toInt() else 0xFF2E3239.toInt()
                    nc.drawPath(rs.path, p)
                }

                // Crisp White Outer Shoulder Edge Lines
                val edgeW0 = max(1.4f, hw0 * 0.032f)
                val edgeW1 = max(1.6f, hw1 * 0.032f)
                p.color = 0xEEEDF2F7.toInt()
                // Left edge line
                rs.path.reset()
                rs.path.moveTo(x0 - hw0 * 0.92f - edgeW0 * 0.5f, y0)
                rs.path.lineTo(x0 - hw0 * 0.92f + edgeW0 * 0.5f, y0)
                rs.path.lineTo(x1 - hw1 * 0.92f + edgeW1 * 0.5f, y1 + 0.8f)
                rs.path.lineTo(x1 - hw1 * 0.92f - edgeW1 * 0.5f, y1 + 0.8f)
                rs.path.close()
                nc.drawPath(rs.path, p)

                // Right edge line
                rs.path.reset()
                rs.path.moveTo(x0 + hw0 * 0.92f - edgeW0 * 0.5f, y0)
                rs.path.lineTo(x0 + hw0 * 0.92f + edgeW0 * 0.5f, y0)
                rs.path.lineTo(x1 + hw1 * 0.92f + edgeW1 * 0.5f, y1 + 0.8f)
                rs.path.lineTo(x1 + hw1 * 0.92f - edgeW1 * 0.5f, y1 + 0.8f)
                rs.path.close()
                nc.drawPath(rs.path, p)

                // Worn Double Center Line Markings (exact visual match to coastal highway photo)
                val gap0 = max(1.2f, hw0 * 0.028f)
                val gap1 = max(1.4f, hw1 * 0.028f)
                val lineW0 = max(1.0f, hw0 * 0.020f)
                val lineW1 = max(1.2f, hw1 * 0.020f)
                val wearSkip = ((snapshot.distanceMeters + depthMeters).toInt() % 11) == 0
                p.color = if (wearSkip) 0x88EBDDBA.toInt() else 0xCCF6E9C8.toInt()
                for (side in listOf(-1f, 1f)) {
                    rs.path.reset()
                    rs.path.moveTo(x0 + side * gap0 - lineW0 * 0.5f, y0)
                    rs.path.lineTo(x0 + side * gap0 + lineW0 * 0.5f, y0)
                    rs.path.lineTo(x1 + side * gap1 + lineW1 * 0.5f, y1 + 0.8f)
                    rs.path.lineTo(x1 + side * gap1 - lineW1 * 0.5f, y1 + 0.8f)
                    rs.path.close()
                    nc.drawPath(rs.path, p)
                }

                // Dashed Lane Dividers for the 4 lanes (-0.46, +0.46)
                val dashPhase = (((snapshot.distanceMeters + depthMeters) * 0.24f).toInt() and 3)
                if (dashPhase < 2 && tMid > 0.06f) {
                    p.color = 0x88E2E8F0.toInt()
                    for (laneX in listOf(-0.46f, 0.46f)) {
                        rs.path.reset()
                        rs.path.moveTo(x0 + hw0 * laneX - lineW0 * 0.4f, y0)
                        rs.path.lineTo(x0 + hw0 * laneX + lineW0 * 0.4f, y0)
                        rs.path.lineTo(x1 + hw1 * laneX + lineW1 * 0.4f, y1 + 0.8f)
                        rs.path.lineTo(x1 + hw1 * laneX - lineW1 * 0.4f, y1 + 0.8f)
                        rs.path.close()
                        nc.drawPath(rs.path, p)
                    }
                }
            }

            // 5. SEA-SIDE STEEL GUARDRAIL (continuous steel W-beam + posts along right edge, plus left on mountain/city)
            drawGuardrailPass(
                nc = nc,
                rs = rs,
                segmentCount = segmentCount,
                distanceMeters = snapshot.distanceMeters,
                trackId = trackId
            )

            // 6. SKID MARKS ON ASPHALT
            for (s in 0 until snapshot.skidCount) {
                val zNorm = snapshot.skidZ[s]
                if (zNorm !in 0.05f..1.05f) continue
                val segF = (zNorm * segmentCount).coerceIn(0f, (segmentCount - 1).toFloat())
                val idx = segF.toInt()
                val frac = segF - idx
                val sx = rs.segX[idx] + (rs.segX[idx + 1] - rs.segX[idx]) * frac
                val sy = rs.segY[idx] + (rs.segY[idx + 1] - rs.segY[idx]) * frac
                val hw = rs.segHalfW[idx] + (rs.segHalfW[idx + 1] - rs.segHalfW[idx]) * frac
                val px = sx + snapshot.skidX[s] * hw * 0.88f
                val markW = max(2f, hw * 0.036f)
                val markH = max(4f, hw * 0.055f)
                p.color = AndroidColor.argb((snapshot.skidAlpha[s] * 145f).toInt().coerceIn(0, 200), 14, 16, 20)
                nc.drawRect(px - markW * 0.5f, sy - markH, px + markW * 0.5f, sy, p)
            }

            // 7. DEPTH-SORTED ROADSIDE SPRITES, PICKUPS, AND TRAFFIC VEHICLES (far -> near)
            drawDepthSortedWorldEntities(
                nc = nc,
                rs = rs,
                snapshot = snapshot,
                segmentCount = segmentCount,
                graphicsQuality = graphicsQuality,
                screenW = w,
                baseHorizonY = baseHorizonY
            )

            // 8. PARTICLES (Nitro Exhaust, Drift Tire Smoke, Curb Sparks, Water Spray)
            drawParticlesPass(nc, rs, snapshot, segmentCount, w)

            // 9. PLAYER CAR / HOOD / COCKPIT RENDERING
            when (cameraMode) {
                CameraMode.CHASE -> {
                    drawPlayerCarChase(
                        nc = nc,
                        rs = rs,
                        snapshot = snapshot,
                        carBitmap = playerCarBitmap,
                        segmentCount = segmentCount,
                        screenW = w
                    )
                }
                CameraMode.HOOD -> {
                    drawHoodPerspective(nc, rs, snapshot, w, h)
                }
                CameraMode.COCKPIT -> {
                    drawCockpitPerspective(nc, rs, snapshot, w, h)
                }
            }

            // 10. ATMOSPHERIC POST-FX: GOLDEN-HOUR GRADING, SUN GLARE, BLOOM, RAIN, MOTION BLUR & VIGNETTE
            drawAtmosphericEffects(
                nc = nc,
                rs = rs,
                snapshot = snapshot,
                trackId = trackId,
                graphicsQuality = graphicsQuality,
                speedNorm = speedNorm,
                screenW = w,
                screenH = h,
                horizonY = baseHorizonY
            )
        }
    }
}

private fun drawParallaxLayer(
    nc: android.graphics.Canvas,
    bmp: android.graphics.Bitmap,
    topY: Float,
    bottomY: Float,
    parallaxOffsetPx: Float,
    screenW: Float,
    paint: Paint,
    dstRect: RectF
) {
    val drawH = bottomY - topY
    if (drawH <= 1f) return
    val drawW = max(screenW * 1.15f, drawH * (bmp.width.toFloat() / bmp.height.toFloat()))
    val wrappedShift = ((parallaxOffsetPx % drawW) + drawW) % drawW
    var startX = -wrappedShift
    while (startX < screenW) {
        dstRect.set(startX, topY, startX + drawW + 2f, bottomY)
        nc.drawBitmap(bmp, null, dstRect, paint)
        startX += drawW
    }
}

private fun drawGuardrailPass(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    segmentCount: Int,
    distanceMeters: Float,
    trackId: TrackId
) {
    val p = rs.paint
    val sides = if (trackId == TrackId.COASTAL_HIGHWAY) listOf(1f) else listOf(-1f, 1f)
    for (side in sides) {
        for (i in 4 until segmentCount) {
            val y0 = rs.segY[i]
            val y1 = rs.segY[i + 1]
            if (y1 <= y0) continue
            val x0 = rs.segX[i] + side * rs.segHalfW[i] * 1.07f
            val x1 = rs.segX[i + 1] + side * rs.segHalfW[i + 1] * 1.07f
            val railH0 = max(1.8f, rs.segHalfW[i] * 0.085f)
            val railH1 = max(2.2f, rs.segHalfW[i + 1] * 0.085f)
            val postH1 = railH1 * 1.55f

            val depthMeters = (1f - rs.segZ[i]).pow(1.45f) * RaceEngine.VIEW_DISTANCE_M
            val postStep = ((distanceMeters + depthMeters) * 0.28f).toInt()
            val prevPostStep = ((distanceMeters + (1f - rs.segZ[i - 1]).pow(1.45f) * RaceEngine.VIEW_DISTANCE_M) * 0.28f).toInt()
            if (postStep != prevPostStep) {
                val postW = max(1.4f, rs.segHalfW[i + 1] * 0.022f)
                p.color = 0xFF3E4552.toInt()
                nc.drawRect(x1 - postW * 0.5f, y1 - postH1, x1 + postW * 0.5f, y1 + 1f, p)
            }

            // Continuous corrugated silver-steel W-beam rail
            rs.path.reset()
            rs.path.moveTo(x0, y0 - railH0 * 1.5f)
            rs.path.lineTo(x1, y1 - railH1 * 1.5f)
            rs.path.lineTo(x1, y1 - railH1 * 0.55f)
            rs.path.lineTo(x0, y0 - railH0 * 0.55f)
            rs.path.close()
            p.color = if (trackId == TrackId.COASTAL_HIGHWAY) 0xFFD4DCE6.toInt() else 0xFFB5BEC9.toInt()
            nc.drawPath(rs.path, p)

            // Center dark shadow rib on W-beam
            p.color = 0xFF6B7280.toInt()
            p.strokeWidth = max(1f, railH1 * 0.22f)
            nc.drawLine(x0, y0 - railH0, x1, y1 - railH1, p)
        }
    }
}

private fun drawDepthSortedWorldEntities(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    segmentCount: Int,
    graphicsQuality: GraphicsQuality,
    screenW: Float,
    baseHorizonY: Float
) {
    val p = rs.paint
    val trackId = snapshot.trackId

    // Generate deterministic recycled roadside sprites along distanceMeters
    val spacingM = when (graphicsQuality) {
        GraphicsQuality.LOW -> 20f
        GraphicsQuality.MEDIUM -> 14f
        GraphicsQuality.HIGH -> 11f
    }
    val startCell = (snapshot.distanceMeters / spacingM).toInt()
    val endCell = ((snapshot.distanceMeters + RaceEngine.VIEW_DISTANCE_M) / spacingM).toInt()

    // Collect traffic + pickup indices sorted by z ascending (far -> near)
    val trafficOrder = ArrayList<Int>(snapshot.trafficCount)
    for (i in 0 until snapshot.trafficCount) trafficOrder.add(i)
    trafficOrder.sortBy { snapshot.trafficZ[it] }

    val pickupOrder = ArrayList<Int>(snapshot.pickupCount)
    for (i in 0 until snapshot.pickupCount) pickupOrder.add(i)
    pickupOrder.sortBy { snapshot.pickupZ[it] }

    var tCursor = 0
    var pCursor = 0

    // Iterate recycled roadside cells from far (endCell) to near (startCell) and interleave traffic & pickups by zNorm
    for (cell in endCell downTo startCell) {
        val distAhead = cell * spacingM - snapshot.distanceMeters
        if (distAhead < 1f || distAhead > RaceEngine.VIEW_DISTANCE_M) continue
        val depthRatio = (distAhead / RaceEngine.VIEW_DISTANCE_M).coerceIn(0f, 1f)
        val zNorm = (1f - depthRatio.pow(1f / 1.45f)).coerceIn(0.02f, 0.99f)

        // Draw any traffic & pickups that are further away than this prop zNorm first
        while (tCursor < trafficOrder.size && snapshot.trafficZ[trafficOrder[tCursor]] <= zNorm) {
            drawTrafficVehicle(nc, rs, snapshot, trafficOrder[tCursor], segmentCount, graphicsQuality)
            tCursor++
        }
        while (pCursor < pickupOrder.size && snapshot.pickupZ[pickupOrder[pCursor]] <= zNorm) {
            drawRoadPickup(nc, rs, snapshot, pickupOrder[pCursor], segmentCount)
            pCursor++
        }

        // Interpolate road curve at zNorm
        val segF = (zNorm * segmentCount).coerceIn(0f, (segmentCount - 1).toFloat())
        val idx = segF.toInt()
        val frac = segF - idx
        val roadX = rs.segX[idx] + (rs.segX[idx + 1] - rs.segX[idx]) * frac
        val roadY = rs.segY[idx] + (rs.segY[idx + 1] - rs.segY[idx]) * frac
        val hw = rs.segHalfW[idx] + (rs.segHalfW[idx + 1] - rs.segHalfW[idx]) * frac
        if (roadY < baseHorizonY - 2f) continue

        val hash = abs((cell * 1103515245 + 12345) ushr 16)
        when (trackId) {
            TrackId.COASTAL_HIGHWAY -> {
                // Left cliffside: palm trees, bushes, rocks, and occasional yellow highway curve signs
                val leftKind = when (hash % 7) {
                    0, 2, 4 -> ScenerySpriteKind.PALM_TREE
                    1, 5 -> ScenerySpriteKind.BUSH
                    3 -> ScenerySpriteKind.COASTAL_ROCK
                    else -> ScenerySpriteKind.HIGHWAY_SIGN
                }
                val leftSide = if (leftKind == ScenerySpriteKind.HIGHWAY_SIGN) -1.20f else -(1.38f + (hash % 4) * 0.25f)
                drawScenerySprite(nc, rs, leftKind, graphicsQuality, roadX + hw * leftSide, roadY, hw)

                // Right sea cliff edge: occasional low palms or coastal scrub (keeping ocean view open!)
                if (hash % 4 == 0) {
                    val rightKind = if (hash % 8 == 0) ScenerySpriteKind.PALM_TREE else ScenerySpriteKind.BUSH
                    drawScenerySprite(nc, rs, rightKind, graphicsQuality, roadX + hw * 1.32f, roadY, hw * 0.88f)
                }
            }
            TrackId.MOUNTAIN_ROAD -> {
                val leftKind = if (hash % 5 == 0) ScenerySpriteKind.COASTAL_ROCK else if (hash % 6 == 1) ScenerySpriteKind.HIGHWAY_SIGN else ScenerySpriteKind.PINE_TREE
                drawScenerySprite(nc, rs, leftKind, graphicsQuality, roadX - hw * (1.35f + (hash % 3) * 0.2f), roadY, hw)
                if (hash % 2 == 0) {
                    drawScenerySprite(nc, rs, ScenerySpriteKind.PINE_TREE, graphicsQuality, roadX + hw * 1.42f, roadY, hw)
                }
            }
            TrackId.CITY_EXPRESSWAY -> {
                if (hash % 2 == 0) {
                    drawScenerySprite(nc, rs, ScenerySpriteKind.STREET_LAMP, graphicsQuality, roadX - hw * 1.18f, roadY, hw)
                    drawScenerySprite(nc, rs, ScenerySpriteKind.STREET_LAMP, graphicsQuality, roadX + hw * 1.18f, roadY, hw)
                } else if (hash % 5 == 0) {
                    drawScenerySprite(nc, rs, ScenerySpriteKind.HIGHWAY_SIGN, graphicsQuality, roadX - hw * 1.24f, roadY, hw)
                }
            }
        }
    }

    // Flush remaining traffic & pickups closer than near cell
    while (tCursor < trafficOrder.size) {
        drawTrafficVehicle(nc, rs, snapshot, trafficOrder[tCursor], segmentCount, graphicsQuality)
        tCursor++
    }
    while (pCursor < pickupOrder.size) {
        drawRoadPickup(nc, rs, snapshot, pickupOrder[pCursor], segmentCount)
        pCursor++
    }
}

private fun drawScenerySprite(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    kind: ScenerySpriteKind,
    quality: GraphicsQuality,
    anchorX: Float,
    groundY: Float,
    roadHalfW: Float
) {
    val bmp = RaceSpriteAtlas.getScenerySprite(kind, quality)
    val aspect = bmp.width.toFloat() / bmp.height.toFloat()
    val spriteH = roadHalfW * when (kind) {
        ScenerySpriteKind.PALM_TREE -> 1.35f
        ScenerySpriteKind.PINE_TREE -> 1.28f
        ScenerySpriteKind.STREET_LAMP -> 1.32f
        ScenerySpriteKind.HIGHWAY_SIGN -> 0.65f
        ScenerySpriteKind.BUSH -> 0.42f
        ScenerySpriteKind.COASTAL_ROCK -> 0.44f
    }
    val spriteW = spriteH * aspect
    if (spriteW < 4f) return

    // Soft ground shadow
    rs.paint.color = 0x5506080A
    nc.drawOval(
        anchorX - spriteW * 0.36f,
        groundY - spriteH * 0.04f,
        anchorX + spriteW * 0.36f,
        groundY + spriteH * 0.06f,
        rs.paint
    )

    rs.rectF.set(
        anchorX - spriteW * 0.5f,
        groundY - spriteH * 0.96f,
        anchorX + spriteW * 0.5f,
        groundY + spriteH * 0.04f
    )
    nc.drawBitmap(bmp, null, rs.rectF, rs.paint)
}

private fun drawTrafficVehicle(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    index: Int,
    segmentCount: Int,
    quality: GraphicsQuality
) {
    val zNorm = snapshot.trafficZ[index]
    if (zNorm !in 0.02f..1.16f) return
    val segF = (zNorm * segmentCount).coerceIn(0f, (segmentCount - 1).toFloat())
    val idx = segF.toInt()
    val frac = segF - idx
    val sx = rs.segX[idx] + (rs.segX[idx + 1] - rs.segX[idx]) * frac
    val sy = rs.segY[idx] + (rs.segY[idx + 1] - rs.segY[idx]) * frac
    val hw = rs.segHalfW[idx] + (rs.segHalfW[idx + 1] - rs.segHalfW[idx]) * frac

    val kind = TrafficKind.entries[snapshot.trafficKind[index].coerceIn(0, TrafficKind.entries.lastIndex)]
    val bmp = RaceSpriteAtlas.getTrafficSprite(kind, snapshot.trafficColor[index], quality)

    val vehicleX = sx + snapshot.trafficX[index] * hw * 0.86f
    val drawW = hw * 0.44f * kind.widthScale
    val drawH = drawW * (bmp.height.toFloat() / bmp.width.toFloat())
    if (drawW < 6f) return

    rs.rectF.set(
        vehicleX - drawW * 0.5f,
        sy - drawH * 0.89f,
        vehicleX + drawW * 0.5f,
        sy + drawH * 0.11f
    )
    nc.drawBitmap(bmp, null, rs.rectF, rs.paint)
}

private fun drawRoadPickup(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    index: Int,
    segmentCount: Int
) {
    val zNorm = snapshot.pickupZ[index]
    if (zNorm !in 0.03f..1.10f) return
    val segF = (zNorm * segmentCount).coerceIn(0f, (segmentCount - 1).toFloat())
    val idx = segF.toInt()
    val frac = segF - idx
    val sx = rs.segX[idx] + (rs.segX[idx + 1] - rs.segX[idx]) * frac
    val sy = rs.segY[idx] + (rs.segY[idx + 1] - rs.segY[idx]) * frac
    val hw = rs.segHalfW[idx] + (rs.segHalfW[idx + 1] - rs.segHalfW[idx]) * frac

    val px = sx + snapshot.pickupX[index] * hw * 0.86f
    val r = max(4f, hw * 0.068f)
    val bob = sin(snapshot.elapsedSeconds * 5f + index) * r * 0.35f
    val cy = sy - r * 1.4f + bob
    val p = rs.paint

    // Ground shadow
    p.color = 0x55000000
    nc.drawOval(px - r * 0.9f, sy - r * 0.25f, px + r * 0.9f, sy + r * 0.2f, p)

    when (PickupKind.entries[snapshot.pickupKind[index].coerceIn(0, PickupKind.entries.lastIndex)]) {
        PickupKind.COIN -> {
            val spinW = r * (0.36f + 0.64f * abs(cos(snapshot.elapsedSeconds * 4.2f + index)))
            // Thick extruded gold side edge
            p.color = 0xFF78350F.toInt()
            nc.drawOval(px - spinW, cy - r * 0.85f + r * 0.24f, px + spinW, cy + r * 0.85f + r * 0.24f, p)
            // Raised rim + dark outline
            p.color = 0xFF2B1304.toInt()
            nc.drawOval(px - spinW - 1.2f, cy - r * 0.86f - 1.2f, px + spinW + 1.2f, cy + r * 0.86f + 1.2f, p)
            p.color = 0xFFF59E0B.toInt()
            nc.drawOval(px - spinW, cy - r * 0.86f, px + spinW, cy + r * 0.86f, p)
            p.color = 0xFFFDE047.toInt()
            nc.drawOval(px - spinW * 0.76f, cy - r * 0.65f, px + spinW * 0.76f, cy + r * 0.65f, p)
            // Inner embossed emblem highlight
            p.color = 0xFFFFFBEB.toInt()
            nc.drawOval(px - spinW * 0.42f, cy - r * 0.36f, px + spinW * 0.42f, cy + r * 0.36f, p)
        }
        PickupKind.GEM -> {
            // Soft blue glow under gem
            p.color = 0x4438BDF8
            nc.drawCircle(px, cy, r * 1.45f, p)
            // Crown & Pavilion facets
            rs.path.reset()
            rs.path.moveTo(px - r * 0.62f, cy - r * 0.92f)
            rs.path.lineTo(px + r * 0.62f, cy - r * 0.92f)
            rs.path.lineTo(px + r * 1.05f, cy - r * 0.16f)
            rs.path.lineTo(px, cy + r * 1.10f)
            rs.path.lineTo(px - r * 1.05f, cy - r * 0.16f)
            rs.path.close()
            p.color = 0xFF0284C7.toInt()
            nc.drawPath(rs.path, p)

            // Table bright icy facet
            rs.path.reset()
            rs.path.moveTo(px - r * 0.50f, cy - r * 0.86f)
            rs.path.lineTo(px + r * 0.50f, cy - r * 0.86f)
            rs.path.lineTo(px + r * 0.42f, cy - r * 0.22f)
            rs.path.lineTo(px - r * 0.42f, cy - r * 0.22f)
            rs.path.close()
            p.color = 0xFFE0F2FE.toInt()
            nc.drawPath(rs.path, p)

            // Left crown icy cyan facet + right deep sapphire facet
            rs.path.reset()
            rs.path.moveTo(px - r * 1.0f, cy - r * 0.16f)
            rs.path.lineTo(px - r * 0.42f, cy - r * 0.22f)
            rs.path.lineTo(px, cy + r * 1.06f)
            rs.path.close()
            p.color = 0xFF38BDF8.toInt()
            nc.drawPath(rs.path, p)

            rs.path.reset()
            rs.path.moveTo(px + r * 1.0f, cy - r * 0.16f)
            rs.path.lineTo(px + r * 0.42f, cy - r * 0.22f)
            rs.path.lineTo(px, cy + r * 1.06f)
            rs.path.close()
            p.color = 0xFF075985.toInt()
            nc.drawPath(rs.path, p)

            // Top specular glint
            p.color = 0xFFFFFFFF.toInt()
            nc.drawCircle(px - r * 0.35f, cy - r * 0.62f, r * 0.22f, p)
        }
        PickupKind.NITRO_CELL -> {
            p.color = 0xFFDC2626.toInt()
            nc.drawRoundRect(px - r * 0.65f, cy - r * 0.95f, px + r * 0.65f, cy + r * 0.95f, r * 0.35f, r * 0.35f, p)
            p.color = 0xFFFFEDD5.toInt()
            nc.drawRoundRect(px - r * 0.35f, cy - r * 0.55f, px + r * 0.35f, cy + r * 0.25f, r * 0.2f, r * 0.2f, p)
        }
    }
}

private fun drawParticlesPass(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    segmentCount: Int,
    screenW: Float
) {
    val p = rs.paint
    val baseIdx = (RaceEngine.PLAYER_Z * segmentCount).toInt().coerceIn(0, segmentCount - 1)
    val baseRoadX = rs.segX[baseIdx]
    val baseRoadY = rs.segY[baseIdx]
    val baseHw = rs.segHalfW[baseIdx]

    for (i in 0 until snapshot.particleCount) {
        val alpha = (snapshot.particleAlpha[i] * 225f).toInt().coerceIn(0, 235)
        if (alpha <= 4) continue
        val kind = ParticleKind.entries[snapshot.particleKind[i].coerceIn(0, ParticleKind.entries.lastIndex)]
        val worldNormX = snapshot.particleX[i] / RaceEngine.ROAD_WORLD_HALF_WIDTH
        val px = baseRoadX + worldNormX * baseHw * 0.88f
        val py = baseRoadY - snapshot.particleY[i] * baseHw * 0.16f - snapshot.particleZ[i] * baseHw * 0.03f
        val radius = max(2f, snapshot.particleSize[i] * (screenW / 400f) * if (kind == ParticleKind.SMOKE || kind == ParticleKind.CRASH_SMOKE) 1.35f else 0.75f)
        val col = snapshot.particleColor[i]
        p.color = AndroidColor.argb(alpha, AndroidColor.red(col), AndroidColor.green(col), AndroidColor.blue(col))
        nc.drawCircle(px, py, radius, p)
    }

    // Tumbling 3D debris on crash
    for (i in 0 until snapshot.debrisCount) {
        val worldNormX = snapshot.debrisX[i] / RaceEngine.ROAD_WORLD_HALF_WIDTH
        val dx = baseRoadX + worldNormX * baseHw * 0.88f
        val dy = baseRoadY - snapshot.debrisY[i] * baseHw * 0.22f
        val s = max(5f, snapshot.debrisScale[i] * baseHw * 0.045f)
        p.color = snapshot.debrisColor[i]
        nc.save()
        nc.rotate((snapshot.debrisRotZ[i] * 57.3f), dx, dy)
        nc.drawRect(dx - s, dy - s * 0.55f, dx + s, dy + s * 0.55f, p)
        nc.restore()
    }
}

private fun drawPlayerCarChase(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    carBitmap: Bitmap,
    segmentCount: Int,
    screenW: Float
) {
    // Shield blink during post-revive invulnerability
    if (snapshot.invulnerableTimer > 0f && ((snapshot.invulnerableTimer * 12f).toInt() % 2 == 1)) {
        return
    }

    val segF = (RaceEngine.PLAYER_Z * segmentCount).coerceIn(0f, (segmentCount - 1).toFloat())
    val idx = segF.toInt()
    val frac = segF - idx
    val roadX = rs.segX[idx] + (rs.segX[idx + 1] - rs.segX[idx]) * frac
    val roadY = rs.segY[idx] + (rs.segY[idx + 1] - rs.segY[idx]) * frac
    val hw = rs.segHalfW[idx] + (rs.segHalfW[idx + 1] - rs.segHalfW[idx]) * frac

    val carX = roadX + snapshot.playerX * hw * 0.86f + snapshot.steerInput * hw * 0.03f
    val carW = min(screenW * 0.44f, hw * 0.56f)
    val carH = carW * (carBitmap.height.toFloat() / carBitmap.width.toFloat())
    val brakeSquatY = if (snapshot.isBraking) carH * 0.018f else 0f
    val bounceOffset = snapshot.suspensionBounceY * carH * 0.42f + brakeSquatY
    val carBottomY = roadY + carH * 0.08f + bounceOffset

    val p = rs.paint

    // 1. Warm golden-hour rim light bloom around upper car silhouette
    p.shader = RadialGradient(
        carX + carW * 0.06f, carBottomY - carH * 0.55f, carW * 0.62f,
        intArrayOf(0x44FFB85C, 0x1AF59E0B, AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawOval(carX - carW * 0.60f, carBottomY - carH * 1.05f, carX + carW * 0.64f, carBottomY + carH * 0.05f, p)
    p.shader = null

    // 2. Soft ambient contact shadow directly on the asphalt
    p.shader = RadialGradient(
        carX, roadY + carH * 0.04f, carW * 0.56f,
        intArrayOf(0xD8040507.toInt(), 0x6606080B, AndroidColor.TRANSPARENT),
        floatArrayOf(0.32f, 0.74f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawOval(carX - carW * 0.54f, roadY - carH * 0.06f, carX + carW * 0.54f, roadY + carH * 0.13f, p)
    p.shader = null

    // 3. Subtle inverted wet-asphalt reflection beneath the car
    nc.save()
    nc.translate(carX, roadY + carH * 0.05f)
    nc.scale(0.95f, -0.32f)
    p.alpha = 52
    rs.rectF.set(-carW * 0.5f, -carH, carW * 0.5f, 0f)
    nc.drawBitmap(carBitmap, null, rs.rectF, p)
    p.alpha = 255
    nc.restore()

    // 4. Photorealistic player car bitmap with dynamic steering roll + drift yaw
    nc.save()
    val totalTilt = (snapshot.carTiltDeg * 0.45f + snapshot.carYawDeg * 0.65f).coerceIn(-16f, 16f)
    nc.rotate(totalTilt, carX, carBottomY - carH * 0.28f)

    rs.rectF.set(carX - carW * 0.5f, carBottomY - carH, carX + carW * 0.5f, carBottomY)
    nc.drawBitmap(carBitmap, null, rs.rectF, p)

    // Subtle crimson underbody / rear-quarter brake aura when braking
    if (snapshot.isBraking) {
        p.shader = RadialGradient(
            carX - carW * 0.12f, carBottomY - carH * 0.14f, carW * 0.42f,
            intArrayOf(0x99FF2A1A.toInt(), 0x44DC2626, AndroidColor.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        nc.drawOval(carX - carW * 0.52f, carBottomY - carH * 0.28f, carX + carW * 0.36f, carBottomY + carH * 0.06f, p)
        p.shader = null
    }

    // Active Nitro speed underglow & dual exhaust streak behind car
    if (snapshot.isNitroActive) {
        val pulse = 0.88f + 0.12f * sin(snapshot.elapsedSeconds * 42f)
        p.shader = RadialGradient(
            carX - carW * 0.16f, carBottomY - carH * 0.12f, carW * 0.48f * pulse,
            intArrayOf(0xBBFDE68A.toInt(), 0x99FF6B18.toInt(), AndroidColor.TRANSPARENT),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        nc.drawOval(carX - carW * 0.58f, carBottomY - carH * 0.24f, carX + carW * 0.34f, carBottomY + carH * 0.08f, p)
        p.shader = null
    }
    nc.restore()
}

private fun drawHoodPerspective(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    w: Float,
    h: Float
) {
    val p = rs.paint
    val baseCol = snapshot.paintColor.baseColor.toArgb()
    val lightCol = snapshot.paintColor.highlightColor.toArgb()
    val hoodTop = h * 0.72f + snapshot.suspensionBounceY * h * 0.08f
    val shift = snapshot.steerInput * w * 0.04f

    rs.path.reset()
    rs.path.moveTo(w * 0.16f + shift, hoodTop)
    rs.path.lineTo(w * 0.84f + shift, hoodTop)
    rs.path.lineTo(w * 1.02f, h)
    rs.path.lineTo(-w * 0.02f, h)
    rs.path.close()

    p.shader = LinearGradient(
        w * 0.5f, hoodTop, w * 0.5f, h,
        intArrayOf(lightCol, baseCol, snapshot.paintColor.shadowColor.toArgb()),
        floatArrayOf(0f, 0.4f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawPath(rs.path, p)
    p.shader = null

    // Sculpted center hood creases
    p.color = 0x55FFF5D6
    p.strokeWidth = 3f
    nc.drawLine(w * 0.34f + shift, hoodTop + 4f, w * 0.24f, h, p)
    nc.drawLine(w * 0.66f + shift, hoodTop + 4f, w * 0.76f, h, p)
}

private fun drawCockpitPerspective(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    w: Float,
    h: Float
) {
    val p = rs.paint
    // Subtle A-pillars
    p.color = 0xE60B0E14.toInt()
    rs.path.reset()
    rs.path.moveTo(0f, 0f)
    rs.path.lineTo(w * 0.10f, 0f)
    rs.path.lineTo(w * 0.04f, h * 0.78f)
    rs.path.lineTo(0f, h * 0.78f)
    rs.path.close()
    nc.drawPath(rs.path, p)

    rs.path.reset()
    rs.path.moveTo(w * 0.90f, 0f)
    rs.path.lineTo(w, 0f)
    rs.path.lineTo(w, h * 0.78f)
    rs.path.lineTo(w * 0.96f, h * 0.78f)
    rs.path.close()
    nc.drawPath(rs.path, p)

    // Hood visible through windshield
    drawHoodPerspective(nc, rs, snapshot, w, h * 0.88f)

    // Stitched leather dashboard cowl
    val dashTop = h * 0.74f
    p.shader = LinearGradient(0f, dashTop, 0f, h, 0xFF1F242D.toInt(), 0xFF0A0C10.toInt(), Shader.TileMode.CLAMP)
    rs.path.reset()
    rs.path.moveTo(0f, dashTop + h * 0.04f)
    rs.path.quadTo(w * 0.32f, dashTop - h * 0.03f, w * 0.68f, dashTop)
    rs.path.lineTo(w, dashTop + h * 0.05f)
    rs.path.lineTo(w, h)
    rs.path.lineTo(0f, h)
    rs.path.close()
    nc.drawPath(rs.path, p)
    p.shader = null

    // Cockpit steering wheel turning with steerInput
    val wheelCx = w * 0.32f
    val wheelCy = h * 0.89f
    val wheelR = min(w, h) * 0.14f
    nc.save()
    nc.rotate(snapshot.steerInput * 48f, wheelCx, wheelCy)
    p.style = Paint.Style.STROKE
    p.strokeWidth = wheelR * 0.18f
    p.color = 0xFF14171E.toInt()
    nc.drawCircle(wheelCx, wheelCy, wheelR, p)
    p.color = 0xFFFF4518.toInt()
    nc.drawArc(
        wheelCx - wheelR, wheelCy - wheelR, wheelCx + wheelR, wheelCy + wheelR,
        -100f, 20f, false, p
    )
    p.style = Paint.Style.FILL
    nc.restore()
}

private fun drawAtmosphericEffects(
    nc: android.graphics.Canvas,
    rs: Pseudo3DRenderState,
    snapshot: RaceRenderSnapshot,
    trackId: TrackId,
    graphicsQuality: GraphicsQuality,
    speedNorm: Float,
    screenW: Float,
    screenH: Float,
    horizonY: Float
) {
    val p = rs.paint

    // 1. Golden-Hour Sun Glare & Subtle Natural Bloom (Coastal & Mountain)
    if (trackId != TrackId.CITY_EXPRESSWAY) {
        val sunX = screenW * 0.79f
        val sunY = horizonY * 0.48f
        p.shader = RadialGradient(
            sunX, sunY, screenW * 0.42f,
            intArrayOf(0x66FFFBE6, 0x2DFDBA74, AndroidColor.TRANSPARENT),
            floatArrayOf(0f, 0.36f, 1f),
            Shader.TileMode.CLAMP
        )
        nc.drawCircle(sunX, sunY, screenW * 0.42f, p)
        p.shader = null

        if (graphicsQuality != GraphicsQuality.LOW) {
            // Subtle lens flare ghosts diagonally across screen
            p.color = 0x1EFFF3C4
            nc.drawCircle(screenW * 0.62f, horizonY * 0.66f, screenW * 0.045f, p)
            p.color = 0x18FDBA74
            nc.drawCircle(screenW * 0.48f, horizonY * 0.86f, screenW * 0.028f, p)
        }

        // Warm golden-hour color grade wash
        p.color = if (trackId == TrackId.COASTAL_HIGHWAY) 0x16F59E0B else 0x1CD97706
        nc.drawRect(0f, 0f, screenW, screenH, p)
    } else if (snapshot.rainActive) {
        // Crisp angled rain streaks on City Expressway
        p.color = 0x55CBD5E1
        p.strokeWidth = 1.6f
        val dropCount = if (graphicsQuality == GraphicsQuality.HIGH) 56 else 32
        val t = snapshot.elapsedSeconds * 18f
        for (i in 0 until dropCount) {
            val rx = ((i * 97 + t * 23f) % screenW)
            val ry = ((i * 151 + t * 145f) % screenH)
            nc.drawLine(rx, ry, rx - 8f, ry + 26f, p)
        }
    }

    // 2. High-Speed Motion Blur Streaks & Nitro Radial Speed Lines
    if (speedNorm > 0.45f || snapshot.isNitroActive) {
        val intensity = if (snapshot.isNitroActive) 1f else ((speedNorm - 0.45f) / 0.6f).coerceIn(0f, 0.7f)
        val lineCount = if (snapshot.isNitroActive) 22 else 12
        val cx = screenW * 0.5f
        val cy = horizonY * 1.05f
        p.strokeWidth = if (snapshot.isNitroActive) 2.6f else 1.8f
        for (i in 0 until lineCount) {
            val angle = (i.toFloat() / lineCount) * 2f * PI.toFloat() + (snapshot.elapsedSeconds * 0.6f)
            val cosA = cos(angle)
            val sinA = sin(angle)
            val rInner = max(screenW, screenH) * (0.38f + ((i % 3) * 0.06f))
            val rOuter = max(screenW, screenH) * 0.75f
            val alpha = (intensity * (if (snapshot.isNitroActive) 115f else 55f)).toInt()
            p.color = if (snapshot.isNitroActive && i % 2 == 0) {
                AndroidColor.argb(alpha, 255, 224, 160)
            } else {
                AndroidColor.argb(alpha, 248, 250, 252)
            }
            nc.drawLine(cx + cosA * rInner, cy + sinA * rInner, cx + cosA * rOuter, cy + sinA * rOuter, p)
        }
    }

    // 3. Subtle Cinematic Edge Vignette
    val vigRadius = max(screenW, screenH) * 0.85f
    p.shader = RadialGradient(
        screenW * 0.5f, screenH * 0.52f, vigRadius,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT, 0x5506080C),
        floatArrayOf(0f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawRect(0f, 0f, screenW, screenH, p)
    p.shader = null
}
