package com.example.ui.race

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.data.CarCustomization
import com.example.model.CarBodyStyle
import com.example.model.CarPaintColor
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.example.model.TrackSpec
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.GemSky
import com.example.ui.theme.RacingAccent
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@Composable
fun RaceCanvas(
    engine: RaceEngine,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val shakeMag = engine.screenShake * 14.dp.toPx()
        val shakeX = if (shakeMag > 0f) sin(engine.elapsedSeconds * 62f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0f) cos(engine.elapsedSeconds * 49f) * shakeMag else 0f

        val isLandscape = w > h
        val horizonY = h * ((if (isLandscape) 0.30f else 0.27f) - engine.nitroZoom * 0.015f) + shakeY
        val playerLateralShift = -engine.playerX * w * (if (isLandscape) 0.045f else 0.055f)
        val vanishX = w * 0.5f + playerLateralShift * 0.35f + shakeX
        val roadBottomHalfW = w * ((if (isLandscape) 0.36f else 0.48f) + engine.nitroZoom * 0.02f)
        val roadTopHalfW = w * (if (isLandscape) 0.065f else 0.068f)

        fun persp(z: Float): Float = z.coerceIn(0f, 1.3f).pow(2.15f)
        fun yAt(z: Float): Float = horizonY + (h - horizonY) * persp(z)
        fun halfWAt(z: Float): Float {
            val p = persp(z)
            return roadTopHalfW + (roadBottomHalfW - roadTopHalfW) * p
        }
        fun xCenterAt(z: Float): Float {
            val p = persp(z)
            return vanishX + (w * 0.5f + playerLateralShift - vanishX) * p
        }

        // 1. Realistic Sky Gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(engine.trackSpec.skyTopColor, engine.trackSpec.skyBottomColor),
                startY = 0f,
                endY = horizonY + 24f
            ),
            size = Size(w, horizonY + 24f)
        )

        // 2. Real-World Horizon Environment (Sea/Mountains, Golden Hour Pines/Cliffs, or City Skyline)
        drawRealisticHorizon(
            track = engine.trackSpec,
            w = w,
            horizonY = horizonY,
            vanishX = vanishX,
            elapsed = engine.elapsedSeconds
        )

        // Atmospheric horizon haze & subtle sunlight scattering
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    engine.trackSpec.sunColor.copy(alpha = 0.25f),
                    Color.Transparent
                ),
                startY = horizonY - 18.dp.toPx(),
                endY = horizonY + 32.dp.toPx()
            ),
            topLeft = Offset(0f, horizonY - 18.dp.toPx()),
            size = Size(w, 50.dp.toPx())
        )

        // 3. Natural Roadside Terrain / Ground
        drawRealisticGround(
            track = engine.trackSpec,
            w = w,
            h = h,
            horizonY = horizonY
        )

        // 4. Perspective Asphalt Road Surface
        val topLeft = Offset(vanishX - roadTopHalfW, horizonY)
        val topRight = Offset(vanishX + roadTopHalfW, horizonY)
        val botLeft = Offset(xCenterAt(1f) - roadBottomHalfW, h)
        val botRight = Offset(xCenterAt(1f) + roadBottomHalfW, h)

        val roadPath = Path().apply {
            moveTo(topLeft.x, topLeft.y)
            lineTo(topRight.x, topRight.y)
            lineTo(botRight.x, botRight.y)
            lineTo(botLeft.x, botLeft.y)
            close()
        }
        drawPath(
            path = roadPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    engine.trackSpec.roadColor.copy(alpha = 0.92f),
                    engine.trackSpec.roadColor
                ),
                startY = horizonY,
                endY = h
            )
        )

        // Wet asphalt reflection sheen during City Expressway rain
        if (engine.trackSpec.id == TrackId.CITY_EXPRESSWAY && engine.rainActive) {
            drawPath(
                path = roadPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF94A3B8).copy(alpha = 0.16f),
                        Color(0xFF475569).copy(alpha = 0.08f)
                    ),
                    startY = horizonY,
                    endY = h
                )
            )
        }

        // Longitudinal tire-wear tracks in each of the 4 lanes
        for (laneIdx in 0 until RaceEngine.LANE_COUNT) {
            val u = engine.laneToX(laneIdx)
            for (wheelOff in listOf(-0.08f, 0.08f)) {
                val trackU = u + wheelOff
                drawLine(
                    color = Color.Black.copy(alpha = 0.11f),
                    start = Offset(vanishX + roadTopHalfW * trackU, horizonY),
                    end = Offset(xCenterAt(1f) + roadBottomHalfW * trackU, h),
                    strokeWidth = 6.dp.toPx()
                )
            }
        }

        // Dynamic Drift Skid Marks on Asphalt
        for (skid in engine.skidMarks) {
            if (skid.z < 0.05f || skid.z > 1.05f) continue
            val p = persp(skid.z)
            val sy = yAt(skid.z)
            val shw = halfWAt(skid.z)
            val sxc = xCenterAt(skid.z)
            val sx = sxc + shw * skid.xNorm
            drawCircle(
                color = Color(0xFF141619).copy(alpha = skid.alpha * skid.z.coerceIn(0f, 1f)),
                radius = (2.dp.toPx() + 4.dp.toPx() * p),
                center = Offset(sx, sy)
            )
        }

        // 5. Perspective Road Texture Bands & Dashed White Lane Markings
        val bandCount = 12
        for (i in 0 until bandCount) {
            val z0 = (i.toFloat() + engine.roadScroll) / bandCount
            val z1 = ((i.toFloat() + 0.46f + engine.roadScroll) / bandCount).coerceAtMost(1.05f)
            if (z0 >= 1f) continue
            val y0 = yAt(z0)
            val y1 = yAt(z1.coerceAtMost(1f))
            val hw0 = halfWAt(z0)
            val hw1 = halfWAt(z1.coerceAtMost(1f))
            val xc0 = xCenterAt(z0)
            val xc1 = xCenterAt(z1.coerceAtMost(1f))

            // Subtle asphalt aggregate tonal variation
            val bandPath = Path().apply {
                moveTo(xc0 - hw0, y0)
                lineTo(xc0 + hw0, y0)
                lineTo(xc1 + hw1, y1)
                lineTo(xc1 - hw1, y1)
                close()
            }
            drawPath(
                path = bandPath,
                color = Color.Black.copy(alpha = 0.045f * z0.coerceIn(0f, 1f))
            )

            // Crisp highway dashed lane dividers
            for (laneSep in listOf(-0.5f, 0f, 0.5f)) {
                val strokeW = (1.0f + 2.4f * persp(z0)).dp.toPx()
                drawLine(
                    color = engine.trackSpec.laneLineColor.copy(alpha = 0.82f * z0.coerceIn(0.2f, 1f)),
                    start = Offset(xc0 + hw0 * laneSep, y0),
                    end = Offset(xc1 + hw1 * laneSep, y1),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Butt
                )
            }
        }

        // Solid white/yellow road shoulder markings & steel guardrails
        drawLine(
            color = engine.trackSpec.roadEdgeColor.copy(alpha = 0.9f),
            start = topLeft,
            end = botLeft,
            strokeWidth = 3.dp.toPx()
        )
        drawLine(
            color = engine.trackSpec.roadEdgeColor.copy(alpha = 0.9f),
            start = topRight,
            end = botRight,
            strokeWidth = 3.dp.toPx()
        )

        // Continuous Guardrail beams along road edges
        drawLine(
            color = engine.trackSpec.guardrailColor,
            start = Offset(vanishX - roadTopHalfW * 1.12f, horizonY - 2.dp.toPx()),
            end = Offset(xCenterAt(1f) - roadBottomHalfW * 1.12f, h - 18.dp.toPx()),
            strokeWidth = 4.dp.toPx()
        )
        drawLine(
            color = engine.trackSpec.guardrailColor,
            start = Offset(vanishX + roadTopHalfW * 1.12f, horizonY - 2.dp.toPx()),
            end = Offset(xCenterAt(1f) + roadBottomHalfW * 1.12f, h - 18.dp.toPx()),
            strokeWidth = 4.dp.toPx()
        )

        // 6. Recycling Roadside Trees, Guardrail Posts, Street Lamps & Highway Signs
        val propCount = 9
        for (i in 0 until propCount) {
            val z = ((i.toFloat() + engine.sceneryScroll) / propCount).coerceIn(0.02f, 1f)
            val p = persp(z)
            val y = yAt(z)
            val hw = halfWAt(z)
            val xc = xCenterAt(z)
            val sideOffset = hw * 1.24f
            val propH = (14.dp.toPx() + 92.dp.toPx() * p)
            val propW = (6.dp.toPx() + 26.dp.toPx() * p)

            drawRealisticRoadsideProp(
                track = engine.trackSpec,
                index = i,
                leftCenter = Offset(xc - sideOffset, y),
                rightCenter = Offset(xc + sideOffset, y),
                propW = propW,
                propH = propH,
                alpha = z.coerceIn(0.25f, 1f)
            )
        }

        // City Expressway overhead highway bridge / gantry signboard
        if (engine.trackSpec.id == TrackId.CITY_EXPRESSWAY) {
            val gz = engine.bridgeScroll.coerceIn(0.04f, 1.05f)
            if (gz in 0.06f..0.95f) {
                val gp = persp(gz)
                val gy = yAt(gz)
                val ghw = halfWAt(gz)
                val gxc = xCenterAt(gz)
                val barH = 4.dp.toPx() + 14.dp.toPx() * gp
                val postH = 26.dp.toPx() + 135.dp.toPx() * gp
                val signW = ghw * 0.85f
                val signH = 8.dp.toPx() + 34.dp.toPx() * gp

                // Steel gantry truss
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(gxc - ghw * 1.15f, gy),
                    end = Offset(gxc - ghw * 1.15f, gy - postH),
                    strokeWidth = (2.dp.toPx() + 6.dp.toPx() * gp)
                )
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(gxc + ghw * 1.15f, gy),
                    end = Offset(gxc + ghw * 1.15f, gy - postH),
                    strokeWidth = (2.dp.toPx() + 6.dp.toPx() * gp)
                )
                drawRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(gxc - ghw * 1.18f, gy - postH),
                    size = Size(ghw * 2.36f, barH)
                )
                // Green highway direction signboard
                drawRoundRect(
                    color = Color(0xFF166534),
                    topLeft = Offset(gxc - signW * 0.5f, gy - postH - signH * 0.45f),
                    size = Size(signW, signH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.8f),
                    topLeft = Offset(gxc - signW * 0.5f, gy - postH - signH * 0.45f),
                    size = Size(signW, signH),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx() * gp.coerceAtLeast(0.4f))
                )
            }
        }

        // 7. Depth-sorted Pickups & Traffic
        val sortedPickups = engine.pickups.sortedBy { it.z }
        for (pickup in sortedPickups) {
            if (pickup.z < 0.03f || pickup.z > 1.05f) continue
            val p = persp(pickup.z)
            val y = yAt(pickup.z)
            val hw = halfWAt(pickup.z)
            val xc = xCenterAt(pickup.z)
            val u = engine.laneToX(pickup.lane)
            val px = xc + hw * u
            val radius = (5.dp.toPx() + 14.dp.toPx() * p)
            val spinScale = abs(cos(engine.elapsedSeconds * 5.0f + pickup.spinPhase)).coerceAtLeast(0.28f)

            drawRealisticPickup(
                kind = pickup.kind,
                center = Offset(px, y - radius * 0.9f),
                radius = radius,
                spinScale = spinScale
            )
        }

        val sortedTraffic = engine.traffic.sortedBy { it.z }
        for (car in sortedTraffic) {
            if (car.z < 0.03f || car.z > 1.08f) continue
            val p = persp(car.z)
            val y = yAt(car.z)
            val hw = halfWAt(car.z)
            val xc = xCenterAt(car.z)
            val u = engine.laneToX(car.lane)
            val cx = xc + hw * u
            val carW = (14.dp.toPx() + (if (isLandscape) 48.dp else 56.dp).toPx() * p) * car.kind.widthScale
            val carH = (12.dp.toPx() + (if (isLandscape) 42.dp else 48.dp).toPx() * p) * car.kind.heightScale

            drawRealistic3DCar(
                centerBottom = Offset(cx, y),
                carWidth = carW,
                carHeight = carH,
                baseColor = car.kind.bodyColor,
                shadowColor = car.kind.shadowColor,
                highlightColor = car.kind.highlightColor,
                isMatte = false,
                rimStyle = RimStyle.SILVER_5,
                spoilerStyle = SpoilerStyle.STOCK,
                isPlayer = false,
                bodyStyle = if (car.kind == TrafficKind.TRUCK) CarBodyStyle.HATCH else CarBodyStyle.MUSCLE,
                tiltDeg = 0f,
                isNitro = false,
                isDuskOrRain = engine.trackSpec.id != TrackId.COASTAL_HIGHWAY
            )
        }

        // 8. Player Car with full PBR paint, rims, spoiler & headlights
        if (!engine.isCrashed) {
            val pz = RaceEngine.PLAYER_Z
            val p = persp(pz)
            val py = yAt(pz)
            val phw = halfWAt(pz)
            val pxc = xCenterAt(pz)
            val pu = engine.playerX
            val playerX = pxc + phw * pu
            val playerW = (14.dp.toPx() + (if (isLandscape) 50.dp else 58.dp).toPx() * p)
            val playerH = (12.dp.toPx() + (if (isLandscape) 44.dp else 50.dp).toPx() * p)
            val duskMode = engine.trackSpec.id != TrackId.COASTAL_HIGHWAY

            // Realistic warm-white headlight beam cone on dusk / overcast roads
            if (duskMode) {
                val coneAlpha = if (engine.trackSpec.id == TrackId.CITY_EXPRESSWAY) 0.24f else 0.14f
                val conePath = Path().apply {
                    moveTo(playerX - playerW * 0.36f, py - playerH * 0.65f)
                    lineTo(playerX + playerW * 0.36f, py - playerH * 0.65f)
                    lineTo(playerX + playerW * 0.92f, py - playerH * 2.5f)
                    lineTo(playerX - playerW * 0.92f, py - playerH * 2.5f)
                    close()
                }
                drawPath(
                    path = conePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFFF7D6).copy(alpha = coneAlpha)),
                        startY = py - playerH * 2.5f,
                        endY = py - playerH * 0.65f
                    )
                )
            }

            val paint = engine.carCustomization.paint
            drawRealistic3DCar(
                centerBottom = Offset(playerX, py),
                carWidth = playerW,
                carHeight = playerH,
                baseColor = paint.baseColor,
                shadowColor = paint.shadowColor,
                highlightColor = paint.highlightColor,
                isMatte = paint.isMatte,
                rimStyle = engine.carCustomization.rim,
                spoilerStyle = engine.carCustomization.spoiler,
                isPlayer = true,
                bodyStyle = engine.carSpec.bodyStyle,
                tiltDeg = engine.carTiltDeg,
                isNitro = engine.isNitroActive,
                isDuskOrRain = duskMode || engine.isBrakePressed
            )

            if (engine.invulnerableTimer > 0f) {
                val pulse = 0.35f + 0.35f * kotlin.math.abs(sin(engine.elapsedSeconds * 10f))
                drawOval(
                    color = com.example.ui.theme.GemSky.copy(alpha = pulse),
                    topLeft = Offset(playerX - playerW * 0.72f, py - playerH * 1.05f),
                    size = Size(playerW * 1.44f, playerH * 1.25f),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // 9. Realistic Particles (Tire smoke, dust, exhaust flames, crash smoke)
        for (particle in engine.particles) {
            val alpha = (particle.life / particle.maxLife).coerceIn(0f, 1f)
            val pos = Offset(particle.xNorm * w, particle.yNorm * h)
            drawCircle(
                color = particle.color.copy(alpha = alpha * 0.72f),
                radius = particle.sizeDp.dp.toPx() * (0.6f + (1f - alpha) * 0.6f),
                center = pos
            )
        }

        // 10. Heat Haze & Peripheral Motion Blur at High Speed
        if (engine.speedKmh > 190f && engine.trackSpec.id != TrackId.CITY_EXPRESSWAY) {
            val hazeAlpha = ((engine.speedKmh - 190f) / 180f).coerceIn(0f, 0.16f)
            val shimmerY = horizonY + sin(engine.elapsedSeconds * 16f) * 2.dp.toPx()
            drawRect(
                color = engine.trackSpec.sunColor.copy(alpha = hazeAlpha),
                topLeft = Offset(0f, shimmerY - 4.dp.toPx()),
                size = Size(w, 8.dp.toPx())
            )
        }

        if (engine.speedKmh > 210f || engine.isNitroActive) {
            val blurAlpha = if (engine.isNitroActive) 0.24f else ((engine.speedKmh - 210f) / 220f).coerceIn(0f, 0.16f)
            val streakCount = 10
            for (i in 0 until streakCount) {
                val side = if (i % 2 == 0) 0.04f else 0.96f
                val yOffset = ((i * 113 + (engine.elapsedSeconds * 420f).toInt()) % 100) / 100f
                val startY = horizonY + yOffset * (h - horizonY)
                drawLine(
                    color = Color.White.copy(alpha = blurAlpha),
                    start = Offset(w * side, startY),
                    end = Offset(w * side, startY + 34.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // 11. City Expressway Light Rain Overlay
        if (engine.trackSpec.id == TrackId.CITY_EXPRESSWAY && engine.rainActive) {
            val dropCount = 46
            for (i in 0 until dropCount) {
                val rx = ((i * 73 + (engine.elapsedSeconds * 45f).toInt()) % 100) / 100f * w
                val ry = ((i * 41 + (engine.elapsedSeconds * 920f).toInt()) % 100) / 100f * h
                drawLine(
                    color = Color(0xFFCBD5E1).copy(alpha = 0.34f),
                    start = Offset(rx, ry),
                    end = Offset(rx - 3.dp.toPx(), ry + 14.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

private fun DrawScope.drawRealisticHorizon(
    track: TrackSpec,
    w: Float,
    horizonY: Float,
    vanishX: Float,
    elapsed: Float
) {
    when (track.id) {
        TrackId.COASTAL_HIGHWAY -> {
            // Soft white daytime clouds
            val cloudDrift = (elapsed * 4f) % (w * 0.4f)
            for (cx in listOf(w * 0.18f + cloudDrift * 0.3f, w * 0.68f - cloudDrift * 0.2f)) {
                drawOval(
                    color = Color.White.copy(alpha = 0.72f),
                    topLeft = Offset(cx - 56.dp.toPx(), horizonY * 0.26f),
                    size = Size(112.dp.toPx(), 24.dp.toPx())
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.65f),
                    topLeft = Offset(cx - 32.dp.toPx(), horizonY * 0.18f),
                    size = Size(68.dp.toPx(), 22.dp.toPx())
                )
            }
            // Distant coastal mountains on the left
            val mtn = Path().apply {
                moveTo(0f, horizonY)
                lineTo(w * 0.16f, horizonY - 46.dp.toPx())
                lineTo(w * 0.36f, horizonY - 28.dp.toPx())
                lineTo(w * 0.52f, horizonY)
                close()
            }
            drawPath(mtn, color = Color(0xFF4B6B7C))
            // Shimmering blue ocean on the right
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0284C7), Color(0xFF0369A1)),
                    startY = horizonY - 14.dp.toPx(),
                    endY = horizonY + 4.dp.toPx()
                ),
                topLeft = Offset(w * 0.46f, horizonY - 14.dp.toPx()),
                size = Size(w * 0.54f, 18.dp.toPx())
            )
            // Sunlit sea glint
            drawOval(
                color = Color(0xFFBAE6FD).copy(alpha = 0.55f),
                topLeft = Offset(w * 0.68f, horizonY - 10.dp.toPx()),
                size = Size(48.dp.toPx(), 4.dp.toPx())
            )
        }
        TrackId.MOUNTAIN_ROAD -> {
            // Warm Golden Hour Sun disc with subtle natural bloom
            val sunCenter = Offset(vanishX + w * 0.12f, horizonY - 28.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFEF3C7).copy(alpha = 0.9f),
                        Color(0xFFF59E0B).copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = sunCenter,
                    radius = 56.dp.toPx()
                ),
                radius = 56.dp.toPx(),
                center = sunCenter
            )
            drawCircle(
                color = Color(0xFFFFFBEB),
                radius = 18.dp.toPx(),
                center = sunCenter
            )
            // Layered rocky cliffs & alpine pine ridges
            val backRidge = Path().apply {
                moveTo(0f, horizonY)
                lineTo(w * 0.14f, horizonY - 54.dp.toPx())
                lineTo(w * 0.34f, horizonY - 30.dp.toPx())
                lineTo(w * 0.54f, horizonY - 58.dp.toPx())
                lineTo(w * 0.78f, horizonY - 26.dp.toPx())
                lineTo(w, horizonY - 48.dp.toPx())
                lineTo(w, horizonY)
                close()
            }
            drawPath(backRidge, color = Color(0xFF4A3D39))
            val forestRidge = Path().apply {
                moveTo(0f, horizonY)
                lineTo(w * 0.22f, horizonY - 26.dp.toPx())
                lineTo(w * 0.45f, horizonY - 14.dp.toPx())
                lineTo(w * 0.72f, horizonY - 32.dp.toPx())
                lineTo(w, horizonY - 18.dp.toPx())
                lineTo(w, horizonY)
                close()
            }
            drawPath(forestRidge, color = Color(0xFF1E3A2B))
        }
        TrackId.CITY_EXPRESSWAY -> {
            // Realistic overcast dusk city skyline buildings
            val heights = listOf(0.18f, 0.28f, 0.22f, 0.34f, 0.16f, 0.30f, 0.24f, 0.32f, 0.19f)
            val bw = w / heights.size
            heights.forEachIndexed { idx, hf ->
                val bh = size.height * hf * 0.48f
                val bx = idx * bw
                drawRect(
                    color = if (idx % 2 == 0) Color(0xFF1F2630) else Color(0xFF28303D),
                    topLeft = Offset(bx + 2f, horizonY - bh),
                    size = Size(bw - 4f, bh)
                )
                // Warm interior office windows
                for (wy in 1..4) {
                    drawRect(
                        color = Color(0xFFFDE68A).copy(alpha = 0.28f),
                        topLeft = Offset(bx + bw * 0.25f, horizonY - bh * (wy * 0.2f)),
                        size = Size(bw * 0.5f, 2.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawRealisticGround(
    track: TrackSpec,
    w: Float,
    h: Float,
    horizonY: Float
) {
    when (track.id) {
        TrackId.COASTAL_HIGHWAY -> {
            // Left sandy/grassy coastal shoulder, right ocean-border embankment
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF6B7F5E), Color(0xFF556B49)),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w * 0.5f, h - horizonY)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0369A1), Color(0xFF8C7A5B)),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(w * 0.5f, horizonY),
                size = Size(w * 0.5f, h - horizonY)
            )
        }
        TrackId.MOUNTAIN_ROAD -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF4A4236), Color(0xFF3A332A)),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )
        }
        TrackId.CITY_EXPRESSWAY -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF262B33), Color(0xFF1B1F26)),
                    startY = horizonY,
                    endY = h
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )
        }
    }
}

private fun DrawScope.drawRealisticRoadsideProp(
    track: TrackSpec,
    index: Int,
    leftCenter: Offset,
    rightCenter: Offset,
    propW: Float,
    propH: Float,
    alpha: Float
) {
    when (track.id) {
        TrackId.COASTAL_HIGHWAY -> {
            // Palm tree on left, white highway marker / occasional palm on right
            drawPalmTree(leftCenter, propW, propH, alpha)
            if (index % 2 == 0) {
                drawPalmTree(rightCenter, propW * 0.9f, propH * 0.9f, alpha)
            } else {
                // White highway milepost / guardrail post
                drawRect(
                    color = Color(0xFFE5E7EB).copy(alpha = alpha),
                    topLeft = Offset(rightCenter.x - propW * 0.08f, rightCenter.y - propH * 0.28f),
                    size = Size(propW * 0.16f, propH * 0.28f)
                )
            }
        }
        TrackId.MOUNTAIN_ROAD -> {
            // Pine trees & rock/guardrail posts
            drawPineTree(leftCenter, propW, propH, alpha)
            drawPineTree(rightCenter, propW * 0.95f, propH * 0.95f, alpha)
        }
        TrackId.CITY_EXPRESSWAY -> {
            // Realistic tall metallic street lamps with warm-white bulbs
            for (pos in listOf(leftCenter, rightCenter)) {
                val isLeft = pos == leftCenter
                val armDir = if (isLeft) 1f else -1f
                drawRect(
                    color = Color(0xFF64748B).copy(alpha = alpha),
                    topLeft = Offset(pos.x - propW * 0.08f, pos.y - propH),
                    size = Size(propW * 0.16f, propH)
                )
                drawLine(
                    color = Color(0xFF94A3B8).copy(alpha = alpha),
                    start = Offset(pos.x, pos.y - propH),
                    end = Offset(pos.x + armDir * propW * 0.65f, pos.y - propH * 0.96f),
                    strokeWidth = (propW * 0.12f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
                // Soft warm-white lamp light cone
                val lampPos = Offset(pos.x + armDir * propW * 0.65f, pos.y - propH * 0.96f)
                drawCircle(
                    color = Color(0xFFFEF3C7).copy(alpha = alpha * 0.85f),
                    radius = propW * 0.22f,
                    center = lampPos
                )
                drawCircle(
                    color = Color(0xFFFEF3C7).copy(alpha = alpha * 0.18f),
                    radius = propW * 0.65f,
                    center = lampPos
                )
            }
        }
    }
}

private fun DrawScope.drawPalmTree(base: Offset, propW: Float, propH: Float, alpha: Float) {
    val trunkW = (propW * 0.14f).coerceAtLeast(2f)
    drawRect(
        color = Color(0xFF6D4C3D).copy(alpha = alpha),
        topLeft = Offset(base.x - trunkW * 0.5f, base.y - propH * 0.85f),
        size = Size(trunkW, propH * 0.85f)
    )
    val top = Offset(base.x, base.y - propH * 0.85f)
    val frondColor = Color(0xFF2E6F40).copy(alpha = alpha)
    for (dir in listOf(-1f, -0.5f, 0.5f, 1f)) {
        drawLine(
            color = frondColor,
            start = top,
            end = Offset(top.x + dir * propW * 0.8f, top.y + abs(dir) * propH * 0.18f - propH * 0.08f),
            strokeWidth = (propW * 0.16f).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPineTree(base: Offset, propW: Float, propH: Float, alpha: Float) {
    drawRect(
        color = Color(0xFF4B3621).copy(alpha = alpha),
        topLeft = Offset(base.x - propW * 0.08f, base.y - propH * 0.22f),
        size = Size(propW * 0.16f, propH * 0.22f)
    )
    val pineDark = Color(0xFF1B4332).copy(alpha = alpha)
    val pineLight = Color(0xFF2D6A4F).copy(alpha = alpha)
    for (tier in 0..2) {
        val tierBottomY = base.y - propH * (0.18f + tier * 0.22f)
        val tierTopY = tierBottomY - propH * 0.34f
        val halfSpan = propW * (0.55f - tier * 0.12f)
        val p = Path().apply {
            moveTo(base.x, tierTopY)
            lineTo(base.x + halfSpan, tierBottomY)
            lineTo(base.x - halfSpan, tierBottomY)
            close()
        }
        drawPath(p, color = if (tier % 2 == 0) pineDark else pineLight)
    }
}

private fun DrawScope.drawRealisticPickup(
    kind: PickupKind,
    center: Offset,
    radius: Float,
    spinScale: Float
) {
    when (kind) {
        PickupKind.COIN -> {
            drawOval(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(center.x - radius * 0.9f, center.y + radius * 0.7f),
                size = Size(radius * 1.8f, radius * 0.5f)
            )
            drawOval(
                color = CoinAmber,
                topLeft = Offset(center.x - radius * spinScale, center.y - radius),
                size = Size(radius * 2f * spinScale, radius * 2f)
            )
            drawOval(
                color = Color(0xFFFEF08A),
                topLeft = Offset(center.x - radius * 0.6f * spinScale, center.y - radius * 0.6f),
                size = Size(radius * 1.2f * spinScale, radius * 1.2f),
                style = Stroke(width = (radius * 0.18f).coerceAtLeast(1.4f))
            )
        }
        PickupKind.GEM -> {
            val rw = radius * 1.05f * spinScale
            val rh = radius * 1.2f
            val diamond = Path().apply {
                moveTo(center.x, center.y - rh)
                lineTo(center.x + rw, center.y)
                lineTo(center.x, center.y + rh)
                lineTo(center.x - rw, center.y)
                close()
            }
            drawPath(diamond, color = GemSky)
            drawPath(diamond, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = 1.3.dp.toPx()))
        }
        PickupKind.NITRO_CELL -> {
            val w = radius * 1.35f
            val h = radius * 1.75f
            drawRoundRect(
                color = RacingAccent,
                topLeft = Offset(center.x - w * 0.5f, center.y - h * 0.5f),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius * 0.35f)
            )
            drawRoundRect(
                color = Color(0xFFD1D5DB),
                topLeft = Offset(center.x - w * 0.25f, center.y - h * 0.6f),
                size = Size(w * 0.5f, h * 0.16f),
                cornerRadius = CornerRadius(2f)
            )
        }
    }
}

/**
 * Draws a physically-shaded, true-to-life 3D-perspective vehicle with glossy/matte paint,
 * tinted glass, rubber tires, alloy rims, spoilers, chrome exhausts, and real taillights.
 */
fun DrawScope.drawRealistic3DCar(
    centerBottom: Offset,
    carWidth: Float,
    carHeight: Float,
    baseColor: Color,
    shadowColor: Color,
    highlightColor: Color,
    isMatte: Boolean,
    rimStyle: RimStyle,
    spoilerStyle: SpoilerStyle,
    isPlayer: Boolean,
    bodyStyle: CarBodyStyle,
    tiltDeg: Float = 0f,
    isNitro: Boolean = false,
    isDuskOrRain: Boolean = false
) {
    val cx = centerBottom.x
    val by = centerBottom.y
    val halfW = carWidth * 0.5f

    rotate(degrees = tiltDeg, pivot = Offset(cx, by - carHeight * 0.35f)) {
        // 1. Soft Ambient Occlusion + Directional Sunlight Shadow (no neon underglow!)
        drawOval(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(cx - halfW * 1.04f, by - carHeight * 0.11f),
            size = Size(carWidth * 1.08f, carHeight * 0.22f)
        )
        drawOval(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(cx - halfW * 0.92f, by - carHeight * 0.08f),
            size = Size(carWidth * 1.12f, carHeight * 0.18f)
        )

        // 2. Rubber Tires + Alloy Rim Lip
        val wheelW = carWidth * 0.19f
        val wheelH = carHeight * 0.27f
        for (side in listOf(-1f, 1f)) {
            val wx = if (side < 0f) cx - halfW * 0.96f else cx + halfW * 0.96f - wheelW
            val wy = by - wheelH * 0.92f
            drawRoundRect(
                color = Color(0xFF141619),
                topLeft = Offset(wx, wy),
                size = Size(wheelW, wheelH),
                cornerRadius = CornerRadius(wheelW * 0.3f)
            )
            // Subtle rim edge visible on tire inner edge
            val rimEdgeX = if (side < 0f) wx + wheelW * 0.15f else wx + wheelW * 0.65f
            drawRect(
                color = rimStyle.rimColor.copy(alpha = 0.7f),
                topLeft = Offset(rimEdgeX, wy + wheelH * 0.18f),
                size = Size(wheelW * 0.2f, wheelH * 0.64f)
            )
        }

        // 3. Sculpted Lower Body & Rear Fenders
        val bodyPath = Path().apply {
            moveTo(cx - halfW * 0.94f, by - carHeight * 0.16f)
            lineTo(cx - halfW * 0.90f, by - carHeight * 0.55f)
            lineTo(cx - halfW * 0.64f, by - carHeight * 0.90f)
            lineTo(cx + halfW * 0.64f, by - carHeight * 0.90f)
            lineTo(cx + halfW * 0.90f, by - carHeight * 0.55f)
            lineTo(cx + halfW * 0.94f, by - carHeight * 0.16f)
            close()
        }
        val paintStops = if (isMatte) {
            listOf(baseColor, shadowColor)
        } else {
            listOf(highlightColor, baseColor, shadowColor)
        }
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = paintStops,
                startY = by - carHeight * 0.90f,
                endY = by - carHeight * 0.16f
            )
        )
        drawPath(
            path = bodyPath,
            color = shadowColor,
            style = Stroke(width = (carWidth * 0.018f).coerceAtLeast(1.2f))
        )

        // Glossy metallic roof/hood specular sheen
        if (!isMatte) {
            drawLine(
                color = Color.White.copy(alpha = 0.42f),
                start = Offset(cx - halfW * 0.48f, by - carHeight * 0.87f),
                end = Offset(cx + halfW * 0.48f, by - carHeight * 0.87f),
                strokeWidth = (carHeight * 0.03f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
        }

        // Side Mirrors
        for (side in listOf(-1f, 1f)) {
            val mx = cx + side * halfW * 0.72f
            val my = by - carHeight * 0.68f
            drawRoundRect(
                color = baseColor,
                topLeft = Offset(mx - carWidth * 0.06f, my),
                size = Size(carWidth * 0.12f, carHeight * 0.07f),
                cornerRadius = CornerRadius(3f)
            )
        }

        // 4. Black Tinted Glass Cabin & Sky Reflection
        val cabinPath = Path().apply {
            moveTo(cx - halfW * 0.64f, by - carHeight * 0.54f)
            lineTo(cx - halfW * 0.45f, by - carHeight * 0.84f)
            lineTo(cx + halfW * 0.45f, by - carHeight * 0.84f)
            lineTo(cx + halfW * 0.64f, by - carHeight * 0.54f)
            close()
        }
        drawPath(
            path = cabinPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0B0E14), Color(0xFF1C2533)),
                startY = by - carHeight * 0.84f,
                endY = by - carHeight * 0.54f
            )
        )
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(cx - halfW * 0.34f, by - carHeight * 0.79f),
            end = Offset(cx + halfW * 0.14f, by - carHeight * 0.59f),
            strokeWidth = (carWidth * 0.028f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )

        // 5. Rear Spoiler Styles (Stock, Ducktail, Carbon GT, Dual Aero)
        val effectiveSpoiler = if (isPlayer) spoilerStyle else if (bodyStyle == CarBodyStyle.MUSCLE) SpoilerStyle.DUCKTAIL else SpoilerStyle.STOCK
        when (effectiveSpoiler) {
            SpoilerStyle.STOCK -> {
                // Subtle factory trunk lip
                drawLine(
                    color = shadowColor,
                    start = Offset(cx - halfW * 0.55f, by - carHeight * 0.53f),
                    end = Offset(cx + halfW * 0.55f, by - carHeight * 0.53f),
                    strokeWidth = (carHeight * 0.03f).coerceAtLeast(1.5f)
                )
            }
            SpoilerStyle.DUCKTAIL -> {
                val duck = Path().apply {
                    moveTo(cx - halfW * 0.66f, by - carHeight * 0.52f)
                    lineTo(cx - halfW * 0.60f, by - carHeight * 0.59f)
                    lineTo(cx + halfW * 0.60f, by - carHeight * 0.59f)
                    lineTo(cx + halfW * 0.66f, by - carHeight * 0.52f)
                    close()
                }
                drawPath(duck, color = baseColor)
            }
            SpoilerStyle.CARBON_GT -> {
                val wingY = by - carHeight * 0.64f
                // Stanchions
                drawRect(Color(0xFF1E222A), Offset(cx - halfW * 0.32f, wingY), Size(carWidth * 0.06f, carHeight * 0.10f))
                drawRect(Color(0xFF1E222A), Offset(cx + halfW * 0.26f, wingY), Size(carWidth * 0.06f, carHeight * 0.10f))
                // Carbon wing blade
                drawRoundRect(
                    color = Color(0xFF1C2026),
                    topLeft = Offset(cx - halfW * 0.82f, wingY - carHeight * 0.05f),
                    size = Size(carWidth * 0.82f, carHeight * 0.06f),
                    cornerRadius = CornerRadius(2f)
                )
            }
            SpoilerStyle.DUAL_AERO -> {
                val wingY = by - carHeight * 0.67f
                drawRect(Color(0xFF1E222A), Offset(cx - halfW * 0.36f, wingY), Size(carWidth * 0.06f, carHeight * 0.13f))
                drawRect(Color(0xFF1E222A), Offset(cx + halfW * 0.30f, wingY), Size(carWidth * 0.06f, carHeight * 0.13f))
                drawRoundRect(
                    color = Color(0xFF16191F),
                    topLeft = Offset(cx - halfW * 0.88f, wingY - carHeight * 0.06f),
                    size = Size(carWidth * 0.88f, carHeight * 0.055f),
                    cornerRadius = CornerRadius(2f)
                )
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(cx - halfW * 0.82f, wingY + carHeight * 0.01f),
                    size = Size(carWidth * 0.82f, carHeight * 0.04f),
                    cornerRadius = CornerRadius(2f)
                )
            }
        }

        // 6. Normal Realistic Taillights (subtle bloom only in dusk/rain)
        val tailColor = Color(0xFFDC2626)
        val tailW = carWidth * 0.25f
        val tailH = carHeight * 0.085f
        val tailY = by - carHeight * 0.39f
        for (tx in listOf(cx - halfW * 0.78f, cx + halfW * 0.78f - tailW)) {
            if (isDuskOrRain) {
                drawOval(
                    color = Color(0xFFEF4444).copy(alpha = 0.32f),
                    topLeft = Offset(tx - tailW * 0.25f, tailY - tailH * 0.5f),
                    size = Size(tailW * 1.5f, tailH * 2f)
                )
            }
            drawRoundRect(
                color = tailColor,
                topLeft = Offset(tx, tailY),
                size = Size(tailW, tailH),
                cornerRadius = CornerRadius(tailH * 0.35f)
            )
            // Inner bright brake filament
            drawRoundRect(
                color = Color(0xFFFCA5A5),
                topLeft = Offset(tx + tailW * 0.15f, tailY + tailH * 0.25f),
                size = Size(tailW * 0.7f, tailH * 0.35f),
                cornerRadius = CornerRadius(tailH * 0.2f)
            )
        }

        // 7. Rear Diffuser + Chrome Twin Exhaust Tips + License Plate
        drawRoundRect(
            color = Color(0xFF15181E),
            topLeft = Offset(cx - halfW * 0.52f, by - carHeight * 0.24f),
            size = Size(carWidth * 0.52f, carHeight * 0.11f),
            cornerRadius = CornerRadius(3f)
        )
        // License plate rectangle
        drawRect(
            color = Color(0xFFE5E7EB),
            topLeft = Offset(cx - halfW * 0.18f, by - carHeight * 0.38f),
            size = Size(carWidth * 0.18f, carHeight * 0.08f)
        )
        // Chrome exhaust pipes
        for (ex in listOf(cx - halfW * 0.42f, cx + halfW * 0.30f)) {
            drawCircle(
                color = Color(0xFFD1D5DB),
                radius = carWidth * 0.055f,
                center = Offset(ex + carWidth * 0.06f, by - carHeight * 0.185f)
            )
            drawCircle(
                color = Color(0xFF111317),
                radius = carWidth * 0.035f,
                center = Offset(ex + carWidth * 0.06f, by - carHeight * 0.185f)
            )
        }

        // 8. Realistic Afterburner Nitro Flame
        if (isNitro && isPlayer) {
            for (ex in listOf(cx - halfW * 0.36f, cx + halfW * 0.36f)) {
                drawOval(
                    color = Color(0xFFFF6B18).copy(alpha = 0.85f),
                    topLeft = Offset(ex - carWidth * 0.07f, by - carHeight * 0.16f),
                    size = Size(carWidth * 0.14f, carHeight * 0.28f)
                )
                drawOval(
                    color = Color(0xFFFEF08A),
                    topLeft = Offset(ex - carWidth * 0.035f, by - carHeight * 0.14f),
                    size = Size(carWidth * 0.07f, carHeight * 0.16f)
                )
            }
        }
    }
}
