package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Thick, angled 3D brushed-gold coin with fine edge reeding, raised rim,
 * embossed steering wheel emblem, soft inner shadow, dark outline, and shine sweep.
 */
@Composable
fun GoldCoinIcon(
    modifier: Modifier = Modifier.size(20.dp),
    animateShine: Boolean = true,
    contentDescriptionText: String? = null
) {
    val shineProgress = if (animateShine) {
        val transition = rememberInfiniteTransition(label = "coin_shine")
        val value by transition.animateFloat(
            initialValue = -0.7f,
            targetValue = 2.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "coin_shine_sweep"
        )
        value
    } else {
        -1f
    }

    val descModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Canvas(modifier = descModifier) {
        drawGoldCoin(
            center = Offset(size.width * 0.5f, size.height * 0.48f),
            radius = size.minDimension * 0.44f,
            shineProgress = shineProgress
        )
    }
}

internal fun DrawScope.drawGoldCoin(
    center: Offset,
    radius: Float,
    shineProgress: Float = -1f,
    tiltRatio: Float = 0.86f
) {
    if (radius <= 0.5f) return
    val rx = radius
    val ry = radius * tiltRatio
    val edgeDepth = (radius * 0.24f).coerceAtLeast(1.8f)
    val outlineW = (radius * 0.08f).coerceAtLeast(0.8f)

    // 1. Soft ground shadow beneath angled coin
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
            center = Offset(center.x, center.y + edgeDepth * 1.15f),
            radius = rx * 1.15f
        ),
        topLeft = Offset(center.x - rx * 1.06f, center.y + edgeDepth * 0.45f),
        size = Size(rx * 2.12f, ry * 1.28f)
    )

    // 2. Extruded 3D side edge (visible thickness + reeding ridges)
    val rimEdgePath = Path().apply {
        moveTo(center.x - rx, center.y)
        lineTo(center.x - rx, center.y + edgeDepth)
        arcTo(
            rect = Rect(center.x - rx, center.y - ry + edgeDepth, center.x + rx, center.y + ry + edgeDepth),
            startAngleDegrees = 180f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        lineTo(center.x + rx, center.y)
        arcTo(
            rect = Rect(center.x - rx, center.y - ry, center.x + rx, center.y + ry),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }
    drawPath(
        path = rimEdgePath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF5C2808),
                Color(0xFF92400E),
                Color(0xFFF59E0B),
                Color(0xFFFDE047),
                Color(0xFFB45309),
                Color(0xFF4A1F05)
            ),
            startX = center.x - rx,
            endX = center.x + rx
        )
    )

    // Fine vertical reeding (ridged grooves along the visible curved lower coin edge)
    val reedCount = if (radius >= 16f) 24 else 14
    val reedStroke = (rx * 0.032f).coerceAtLeast(0.55f)
    for (i in 1 until reedCount) {
        val frac = i.toFloat() / reedCount
        val theta = PI * frac // 0..PI along front bottom half
        val px = center.x - cos(theta).toFloat() * rx * 0.98f
        val pyTop = center.y + sin(theta).toFloat() * ry * 0.98f
        val isLit = (frac in 0.45f..0.72f)
        drawLine(
            color = if (isLit) Color(0xFFFEF08A).copy(alpha = 0.55f) else Color(0xFF451A03).copy(alpha = 0.62f),
            start = Offset(px, pyTop),
            end = Offset(px, pyTop + edgeDepth * 0.92f),
            strokeWidth = reedStroke
        )
    }

    // Dark outline around extruded edge
    drawPath(
        path = rimEdgePath,
        color = Color(0xFF2B1304),
        style = Stroke(width = outlineW, join = StrokeJoin.Round)
    )

    // 3. Raised Outer Rim Face (beveled brushed gold)
    val faceRect = Rect(center.x - rx, center.y - ry, center.x + rx, center.y + ry)
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFFBEB),
                Color(0xFFFDE047),
                Color(0xFFF59E0B),
                Color(0xFFB45309),
                Color(0xFF78350F)
            ),
            start = Offset(center.x - rx * 0.85f, center.y - ry * 0.85f),
            end = Offset(center.x + rx * 0.95f, center.y + ry * 0.95f)
        ),
        topLeft = faceRect.topLeft,
        size = faceRect.size
    )

    // Crisp dark outer outline on coin face
    drawOval(
        color = Color(0xFF2B1304),
        topLeft = faceRect.topLeft,
        size = faceRect.size,
        style = Stroke(width = outlineW)
    )

    // 4. Recessed Inner Coin Well with Soft Inner Shadow + Brushed Gold Metal
    val innerRx = rx * 0.77f
    val innerRy = ry * 0.77f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFEF08A),
                Color(0xFFFACC15),
                Color(0xFFD97706),
                Color(0xFF92400E)
            ),
            center = Offset(center.x - innerRx * 0.28f, center.y - innerRy * 0.28f),
            radius = innerRx * 1.45f
        ),
        topLeft = Offset(center.x - innerRx, center.y - innerRy),
        size = Size(innerRx * 2f, innerRy * 2f)
    )

    // Soft inner shadow along the upper-left interior rim step
    drawOval(
        color = Color(0xFF78350F).copy(alpha = 0.72f),
        topLeft = Offset(center.x - innerRx, center.y - innerRy),
        size = Size(innerRx * 2f, innerRy * 2f),
        style = Stroke(width = (rx * 0.085f).coerceAtLeast(0.9f))
    )
    // Bright gold catchlight along lower-right interior rim step
    drawArc(
        color = Color(0xFFFFFBEB).copy(alpha = 0.75f),
        startAngle = 15f,
        sweepAngle = 125f,
        useCenter = false,
        topLeft = Offset(center.x - innerRx * 0.95f, center.y - innerRy * 0.95f),
        size = Size(innerRx * 1.90f, innerRy * 1.90f),
        style = Stroke(width = (rx * 0.055f).coerceAtLeast(0.7f), cap = StrokeCap.Round)
    )

    // Subtle brushed-metal concentric sheen rings inside well
    if (radius >= 12f) {
        drawOval(
            color = Color(0xFFFFFBEB).copy(alpha = 0.14f),
            topLeft = Offset(center.x - innerRx * 0.80f, center.y - innerRy * 0.80f),
            size = Size(innerRx * 1.60f, innerRy * 1.60f),
            style = Stroke(width = (rx * 0.025f).coerceAtLeast(0.6f))
        )
    }

    // 5. Embossed Motorsport Steering Wheel Emblem in Center
    val wheelRx = innerRx * 0.62f
    val wheelRy = innerRy * 0.62f
    val wheelStroke = (rx * 0.12f).coerceAtLeast(1.3f)
    val spokeStroke = (rx * 0.095f).coerceAtLeast(1.1f)
    val embossShadowOffset = Offset(rx * 0.03f, ry * 0.045f)

    // Embossed dark relief shadow underneath steering wheel
    drawOval(
        color = Color(0xFF78350F).copy(alpha = 0.85f),
        topLeft = Offset(center.x - wheelRx + embossShadowOffset.x, center.y - wheelRy + embossShadowOffset.y),
        size = Size(wheelRx * 2f, wheelRy * 2f),
        style = Stroke(width = wheelStroke)
    )
    val spokeLeftEnd = Offset(center.x - wheelRx * 0.88f, center.y + wheelRy * 0.06f)
    val spokeRightEnd = Offset(center.x + wheelRx * 0.88f, center.y + wheelRy * 0.06f)
    val spokeBotEnd = Offset(center.x, center.y + wheelRy * 0.88f)
    drawLine(Color(0xFF78350F).copy(alpha = 0.82f), center + embossShadowOffset, spokeLeftEnd + embossShadowOffset, strokeWidth = spokeStroke, cap = StrokeCap.Round)
    drawLine(Color(0xFF78350F).copy(alpha = 0.82f), center + embossShadowOffset, spokeRightEnd + embossShadowOffset, strokeWidth = spokeStroke, cap = StrokeCap.Round)
    drawLine(Color(0xFF78350F).copy(alpha = 0.82f), center + embossShadowOffset, spokeBotEnd + embossShadowOffset, strokeWidth = spokeStroke, cap = StrokeCap.Round)

    // Raised bright gold steering wheel rim, 3 spokes & center hub
    val wheelGoldBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFFBEB), Color(0xFFFDE047), Color(0xFFF59E0B)),
        start = Offset(center.x - wheelRx, center.y - wheelRy),
        end = Offset(center.x + wheelRx, center.y + wheelRy)
    )
    drawOval(
        brush = wheelGoldBrush,
        topLeft = Offset(center.x - wheelRx, center.y - wheelRy),
        size = Size(wheelRx * 2f, wheelRy * 2f),
        style = Stroke(width = wheelStroke)
    )
    drawLine(wheelGoldBrush, center, spokeLeftEnd, strokeWidth = spokeStroke, cap = StrokeCap.Round)
    drawLine(wheelGoldBrush, center, spokeRightEnd, strokeWidth = spokeStroke, cap = StrokeCap.Round)
    drawLine(wheelGoldBrush, center, spokeBotEnd, strokeWidth = spokeStroke, cap = StrokeCap.Round)
    // Top 12-o'clock motorsport center notch on wheel
    drawArc(
        color = Color(0xFFFFFBEB),
        startAngle = -102f,
        sweepAngle = 24f,
        useCenter = false,
        topLeft = Offset(center.x - wheelRx, center.y - wheelRy),
        size = Size(wheelRx * 2f, wheelRy * 2f),
        style = Stroke(width = wheelStroke * 1.1f, cap = StrokeCap.Butt)
    )
    // Center hub boss
    drawCircle(Color(0xFF78350F), radius = rx * 0.14f, center = center + embossShadowOffset * 0.7f)
    drawCircle(wheelGoldBrush, radius = rx * 0.135f, center = center)

    // 6. Bright Top-Left Specular Rim Highlight
    drawArc(
        color = Color.White.copy(alpha = 0.82f),
        startAngle = 200f,
        sweepAngle = 78f,
        useCenter = false,
        topLeft = Offset(center.x - rx * 0.89f, center.y - ry * 0.89f),
        size = Size(rx * 1.78f, ry * 1.78f),
        style = Stroke(width = (rx * 0.085f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
    )

    // 7. Periodic Glossy Diagonal Shine Sweep clipped cleanly to coin face
    if (shineProgress in 0f..1.15f) {
        val faceClip = Path().apply { addOval(faceRect) }
        clipPath(faceClip) {
            val bandX = (center.x - rx * 1.45f) + shineProgress * (rx * 2.9f)
            val bandPath = Path().apply {
                moveTo(bandX, center.y - ry)
                lineTo(bandX + rx * 0.44f, center.y - ry)
                lineTo(bandX - rx * 0.22f, center.y + ry)
                lineTo(bandX - rx * 0.66f, center.y + ry)
                close()
            }
            drawPath(
                path = bandPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.56f),
                        Color.White.copy(alpha = 0.08f)
                    ),
                    start = Offset(bandX - rx * 0.6f, center.y),
                    end = Offset(bandX + rx * 0.4f, center.y)
                )
            )
        }
    }
}

/**
 * Brilliant-cut diamond/sapphire Gem with crown, table, girdle, and pavilion (11+ distinct facets),
 * icy blue/cyan/white light refractions, soft ambient blue glow, dark border, and twinkling star glint.
 */
@Composable
fun FacetedGemIcon(
    modifier: Modifier = Modifier.size(20.dp),
    animateSparkle: Boolean = true,
    contentDescriptionText: String? = null
) {
    val glintAlpha = if (animateSparkle) {
        val transition = rememberInfiniteTransition(label = "gem_sparkle")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gem_glint_phase"
        )
        when {
            phase < 0.14f -> (phase / 0.14f)
            phase < 0.28f -> 1f - ((phase - 0.14f) / 0.14f)
            else -> 0f
        }
    } else {
        0f
    }

    val descModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Canvas(modifier = descModifier) {
        drawFacetedGem(
            center = Offset(size.width * 0.5f, size.height * 0.50f),
            gemSize = size.minDimension * 0.88f,
            glintAlpha = glintAlpha
        )
    }
}

internal fun DrawScope.drawFacetedGem(
    center: Offset,
    gemSize: Float,
    glintAlpha: Float = 0f
) {
    if (gemSize <= 1f) return
    val hw = gemSize * 0.50f
    val topY = center.y - gemSize * 0.43f
    val upperCrownY = center.y - gemSize * 0.25f
    val girdleY = center.y - gemSize * 0.08f
    val midPavY = center.y + gemSize * 0.18f
    val botY = center.y + gemSize * 0.47f

    // Brilliant-cut key vertices
    val topL = Offset(center.x - hw * 0.54f, topY)
    val topR = Offset(center.x + hw * 0.54f, topY)
    val tblTopL = Offset(center.x - hw * 0.34f, upperCrownY)
    val tblTopR = Offset(center.x + hw * 0.34f, upperCrownY)
    val tblBotL = Offset(center.x - hw * 0.44f, girdleY - gemSize * 0.06f)
    val tblBotR = Offset(center.x + hw * 0.44f, girdleY - gemSize * 0.06f)

    val girdleFarL = Offset(center.x - hw, girdleY)
    val girdleMidL = Offset(center.x - hw * 0.42f, girdleY + gemSize * 0.03f)
    val girdleCenter = Offset(center.x, girdleY + gemSize * 0.04f)
    val girdleMidR = Offset(center.x + hw * 0.42f, girdleY + gemSize * 0.03f)
    val girdleFarR = Offset(center.x + hw, girdleY)

    val pavInnerL = Offset(center.x - hw * 0.24f, midPavY)
    val pavInnerR = Offset(center.x + hw * 0.24f, midPavY)
    val culetTip = Offset(center.x, botY)

    // 1. Soft blue ambient glow beneath the gem
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.42f),
                Color(0xFF0284C7).copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(center.x, center.y + gemSize * 0.08f),
            radius = gemSize * 0.68f
        ),
        radius = gemSize * 0.68f,
        center = Offset(center.x, center.y + gemSize * 0.08f)
    )

    // Subtle dark drop shadow right behind bottom tip
    val dropPath = Path().apply {
        moveTo(girdleFarL.x, girdleFarL.y + gemSize * 0.04f)
        lineTo(girdleFarR.x, girdleFarR.y + gemSize * 0.04f)
        lineTo(culetTip.x, culetTip.y + gemSize * 0.05f)
        close()
    }
    drawPath(dropPath, color = Color.Black.copy(alpha = 0.32f))

    // --- CROWN & TABLE FACETS (6 distinct facets) ---

    // Facet 1: Top-center table bezel (bright icy white -> crystal cyan)
    drawPath(
        Path().apply {
            moveTo(topL.x, topL.y)
            lineTo(topR.x, topR.y)
            lineTo(tblTopR.x, tblTopR.y)
            lineTo(tblTopL.x, tblTopL.y)
            close()
        },
        brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFBAE6FD)))
    )

    // Facet 2: Main flat octagonal Table facet (clear icy sky)
    drawPath(
        Path().apply {
            moveTo(tblTopL.x, tblTopL.y)
            lineTo(tblTopR.x, tblTopR.y)
            lineTo(tblBotR.x, tblBotR.y)
            lineTo(tblBotL.x, tblBotL.y)
            close()
        },
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFF0F9FF), Color(0xFF7DD3FC), Color(0xFF38BDF8)),
            start = tblTopL,
            end = tblBotR
        )
    )

    // Facet 3: Upper-left crown star facet (brightest ice highlight)
    drawPath(
        Path().apply {
            moveTo(topL.x, topL.y)
            lineTo(tblTopL.x, tblTopL.y)
            lineTo(tblBotL.x, tblBotL.y)
            lineTo(girdleFarL.x, girdleFarL.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFF7DD3FC)))
    )

    // Facet 4: Lower-left crown girdle facet (vivid cyan)
    drawPath(
        Path().apply {
            moveTo(girdleFarL.x, girdleFarL.y)
            lineTo(tblBotL.x, tblBotL.y)
            lineTo(girdleMidL.x, girdleMidL.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0EA5E9)))
    )

    // Facet 5: Front-center crown bezel (electric cyan -> sky)
    drawPath(
        Path().apply {
            moveTo(tblBotL.x, tblBotL.y)
            lineTo(tblBotR.x, tblBotR.y)
            lineTo(girdleMidR.x, girdleMidR.y)
            lineTo(girdleCenter.x, girdleCenter.y)
            lineTo(girdleMidL.x, girdleMidL.y)
            close()
        },
        brush = Brush.verticalGradient(listOf(Color(0xFFE0F2FE), Color(0xFF38BDF8)))
    )

    // Facet 6: Upper-right crown star facet (saturated azure)
    drawPath(
        Path().apply {
            moveTo(topR.x, topR.y)
            lineTo(girdleFarR.x, girdleFarR.y)
            lineTo(tblBotR.x, tblBotR.y)
            lineTo(tblTopR.x, tblTopR.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFFBAE6FD), Color(0xFF0284C7)))
    )

    // Facet 7: Lower-right crown girdle facet (deep sapphire blue)
    drawPath(
        Path().apply {
            moveTo(tblBotR.x, tblBotR.y)
            lineTo(girdleFarR.x, girdleFarR.y)
            lineTo(girdleMidR.x, girdleMidR.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0369A1)))
    )

    // --- PAVILION FACETS (5+ distinct facets converging to culet) ---

    // Facet 8: Far-left pavilion kite (bright sapphire refraction)
    drawPath(
        Path().apply {
            moveTo(girdleFarL.x, girdleFarL.y)
            lineTo(girdleMidL.x, girdleMidL.y)
            lineTo(pavInnerL.x, pavInnerL.y)
            lineTo(culetTip.x, culetTip.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0369A1)))
    )

    // Facet 9: Mid-left upper pavilion (luminous icy refraction)
    drawPath(
        Path().apply {
            moveTo(girdleMidL.x, girdleMidL.y)
            lineTo(girdleCenter.x, girdleCenter.y)
            lineTo(pavInnerL.x, pavInnerL.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFFBAE6FD), Color(0xFF0EA5E9)))
    )

    // Facet 10: Center main pavilion diamond facet (brilliant cyan -> deep royal blue)
    drawPath(
        Path().apply {
            moveTo(girdleCenter.x, girdleCenter.y)
            lineTo(pavInnerR.x, pavInnerR.y)
            lineTo(culetTip.x, culetTip.y)
            lineTo(pavInnerL.x, pavInnerL.y)
            close()
        },
        brush = Brush.verticalGradient(listOf(Color(0xFF7DD3FC), Color(0xFF0284C7), Color(0xFF0C4A6E)))
    )

    // Facet 11: Mid-right upper pavilion (rich cobalt)
    drawPath(
        Path().apply {
            moveTo(girdleCenter.x, girdleCenter.y)
            lineTo(girdleMidR.x, girdleMidR.y)
            lineTo(pavInnerR.x, pavInnerR.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0369A1)))
    )

    // Facet 12: Far-right pavilion kite (deepest indigo sapphire shadow)
    drawPath(
        Path().apply {
            moveTo(girdleMidR.x, girdleMidR.y)
            lineTo(girdleFarR.x, girdleFarR.y)
            lineTo(culetTip.x, culetTip.y)
            lineTo(pavInnerR.x, pavInnerR.y)
            close()
        },
        brush = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF082F49)))
    )

    // Subtle glossy diagonal reflection across upper crown & table
    val outerPath = Path().apply {
        moveTo(topL.x, topL.y)
        lineTo(topR.x, topR.y)
        lineTo(girdleFarR.x, girdleFarR.y)
        lineTo(culetTip.x, culetTip.y)
        lineTo(girdleFarL.x, girdleFarL.y)
        close()
    }
    clipPath(outerPath) {
        val glossPath = Path().apply {
            moveTo(topL.x - hw * 0.2f, topY)
            lineTo(topL.x + hw * 0.55f, topY)
            lineTo(center.x - hw * 0.1f, girdleY + gemSize * 0.12f)
            lineTo(girdleFarL.x, girdleY + gemSize * 0.12f)
            close()
        }
        drawPath(glossPath, color = Color.White.copy(alpha = 0.24f))
    }

    // Crisp internal facet refraction lines
    val ridgeStroke = (gemSize * 0.028f).coerceAtLeast(0.75f)
    drawLine(Color.White.copy(alpha = 0.85f), topL, topR, strokeWidth = ridgeStroke * 1.15f, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.72f), topL, tblBotL, strokeWidth = ridgeStroke)
    drawLine(Color.White.copy(alpha = 0.58f), topR, tblBotR, strokeWidth = ridgeStroke)
    drawLine(Color(0xFFE0F2FE).copy(alpha = 0.75f), girdleFarL, girdleMidL, strokeWidth = ridgeStroke)
    drawLine(Color(0xFFE0F2FE).copy(alpha = 0.78f), girdleMidL, girdleCenter, strokeWidth = ridgeStroke)
    drawLine(Color(0xFFBAE6FD).copy(alpha = 0.65f), girdleCenter, girdleMidR, strokeWidth = ridgeStroke)
    drawLine(Color(0xFF7DD3FC).copy(alpha = 0.50f), girdleMidR, girdleFarR, strokeWidth = ridgeStroke)
    drawLine(Color(0xFFBAE6FD).copy(alpha = 0.65f), girdleCenter, pavInnerL, strokeWidth = ridgeStroke)
    drawLine(Color(0xFFBAE6FD).copy(alpha = 0.65f), pavInnerL, culetTip, strokeWidth = ridgeStroke)
    drawLine(Color(0xFF7DD3FC).copy(alpha = 0.48f), pavInnerR, culetTip, strokeWidth = ridgeStroke)

    // Thin dark sapphire outline for crisp depth on all backgrounds
    drawPath(
        path = outerPath,
        color = Color(0xFF061B33),
        style = Stroke(width = (gemSize * 0.042f).coerceAtLeast(0.95f), join = StrokeJoin.Round)
    )
    // Bright crisp top-edge specular edge sparkle
    drawLine(
        color = Color.White.copy(alpha = 0.92f),
        start = topL,
        end = Offset(topL.x + (topR.x - topL.x) * 0.72f, topL.y),
        strokeWidth = (gemSize * 0.045f).coerceAtLeast(1f),
        cap = StrokeCap.Round
    )

    // Twinkling 4-point star glint on upper-left crown edge
    if (glintAlpha > 0.02f) {
        drawStarGlint(
            center = Offset(topL.x + hw * 0.08f, topL.y + gemSize * 0.12f),
            arm = gemSize * (0.15f + glintAlpha * 0.13f),
            alpha = glintAlpha
        )
    }
}

private fun DrawScope.drawStarGlint(
    center: Offset,
    arm: Float,
    alpha: Float
) {
    val sx = center.x
    val sy = center.y
    val star = Path().apply {
        moveTo(sx, sy - arm)
        lineTo(sx + arm * 0.22f, sy - arm * 0.22f)
        lineTo(sx + arm, sy)
        lineTo(sx + arm * 0.22f, sy + arm * 0.22f)
        lineTo(sx, sy + arm)
        lineTo(sx - arm * 0.22f, sy + arm * 0.22f)
        lineTo(sx - arm, sy)
        lineTo(sx - arm * 0.22f, sy - arm * 0.22f)
        close()
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = alpha * 0.55f), Color.Transparent),
            center = center,
            radius = arm * 0.85f
        ),
        radius = arm * 0.85f,
        center = center
    )
    drawPath(star, color = Color.White.copy(alpha = alpha.coerceIn(0f, 1f)))
}

/**
 * Multi-gem pile graphic for Shop cards that grows organically with pack size:
 * - Small packs: 1-3 gems
 * - Medium packs: a vibrant heap of 5-7 gems
 * - Large packs: a rich overflowing treasure pile with tray & multiple sparkling glints
 */
@Composable
fun GemStackGraphic(
    packGems: Int,
    modifier: Modifier = Modifier.size(64.dp)
) {
    val tier = when {
        packGems >= 8000 -> 6
        packGems >= 3200 -> 5
        packGems >= 400 -> 4
        packGems >= 160 -> 3
        packGems >= 40 -> 2
        else -> 1
    }

    val transition = rememberInfiniteTransition(label = "gem_stack_glint")
    val glintPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gem_stack_glint_phase"
    )
    val glintA = if (glintPhase < 0.22f) sin((glintPhase / 0.22f) * PI).toFloat() else 0f
    val glintB = if (glintPhase in 0.45f..0.70f) sin(((glintPhase - 0.45f) / 0.25f) * PI).toFloat() else 0f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.54f)

        // Radiant ambient blue glow pool beneath pile
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(GemSky.copy(alpha = 0.28f + tier * 0.03f), Color.Transparent),
                center = Offset(c.x, h * 0.80f),
                radius = w * 0.48f
            ),
            topLeft = Offset(w * 0.04f, h * 0.54f),
            size = Size(w * 0.92f, h * 0.42f)
        )

        when (tier) {
            1 -> {
                drawFacetedGem(Offset(c.x, c.y), w * 0.58f, glintA)
            }
            2 -> {
                drawFacetedGem(Offset(c.x - w * 0.17f, c.y + h * 0.07f), w * 0.44f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.17f, c.y + h * 0.07f), w * 0.44f, 0f)
                drawFacetedGem(Offset(c.x, c.y - h * 0.08f), w * 0.52f, glintA)
            }
            3 -> {
                drawFacetedGem(Offset(c.x - w * 0.24f, c.y + h * 0.10f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.24f, c.y + h * 0.10f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x, c.y + h * 0.14f), w * 0.40f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.12f, c.y - h * 0.08f), w * 0.44f, glintB)
                drawFacetedGem(Offset(c.x + w * 0.12f, c.y - h * 0.04f), w * 0.46f, glintA)
            }
            4 -> {
                drawFacetedGem(Offset(c.x - w * 0.27f, c.y + h * 0.13f), w * 0.35f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.27f, c.y + h * 0.13f), w * 0.35f, 0f)
                drawFacetedGem(Offset(c.x, c.y + h * 0.15f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.16f, c.y - h * 0.02f), w * 0.38f, glintB)
                drawFacetedGem(Offset(c.x + w * 0.16f, c.y - h * 0.02f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.04f, c.y - h * 0.18f), w * 0.44f, glintA)
                drawFacetedGem(Offset(c.x + w * 0.22f, c.y + h * 0.22f), w * 0.26f, 0f)
            }
            5 -> {
                // Big sparkling treasure heap
                drawFacetedGem(Offset(c.x - w * 0.30f, c.y + h * 0.14f), w * 0.33f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.30f, c.y + h * 0.14f), w * 0.33f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.12f, c.y + h * 0.17f), w * 0.35f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.12f, c.y + h * 0.17f), w * 0.35f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.20f, c.y - h * 0.02f), w * 0.36f, glintB)
                drawFacetedGem(Offset(c.x + w * 0.20f, c.y - h * 0.02f), w * 0.36f, 0f)
                drawFacetedGem(Offset(c.x, c.y - h * 0.05f), w * 0.40f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.09f, c.y - h * 0.20f), w * 0.40f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.09f, c.y - h * 0.16f), w * 0.44f, glintA)
            }
            else -> {
                // Tier 6: Brushed gold vault chest tray overflowing with sparkling sapphire diamonds
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color(0xFF78350F), Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFFB45309), Color(0xFF78350F))),
                    topLeft = Offset(w * 0.09f, h * 0.56f),
                    size = Size(w * 0.82f, h * 0.28f),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF2B1304),
                    topLeft = Offset(w * 0.09f, h * 0.56f),
                    size = Size(w * 0.82f, h * 0.28f),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawFacetedGem(Offset(c.x - w * 0.29f, c.y + h * 0.04f), w * 0.33f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.29f, c.y + h * 0.04f), w * 0.33f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.14f, c.y + h * 0.10f), w * 0.36f, glintB)
                drawFacetedGem(Offset(c.x + w * 0.14f, c.y + h * 0.10f), w * 0.36f, 0f)
                drawFacetedGem(Offset(c.x - w * 0.18f, c.y - h * 0.10f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.18f, c.y - h * 0.10f), w * 0.38f, 0f)
                drawFacetedGem(Offset(c.x, c.y - h * 0.04f), w * 0.42f, 0f)
                drawFacetedGem(Offset(c.x, c.y - h * 0.23f), w * 0.46f, glintA)
                // Extra foreground spilled gems
                drawFacetedGem(Offset(c.x - w * 0.30f, c.y + h * 0.26f), w * 0.22f, 0f)
                drawFacetedGem(Offset(c.x + w * 0.31f, c.y + h * 0.26f), w * 0.22f, glintB)
            }
        }
    }
}

/**
 * Multi-coin stack illustration for Shop coin packs that grows from neat stacks to
 * a tall gleaming treasure pile.
 */
@Composable
fun CoinStackGraphic(
    coinAmount: Int,
    modifier: Modifier = Modifier.size(64.dp)
) {
    val tier = when {
        coinAmount >= 3000 -> 3
        coinAmount >= 800 -> 2
        else -> 1
    }
    val transition = rememberInfiniteTransition(label = "coin_stack_shine")
    val shineProgress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "coin_stack_shine_sweep"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = w * when (tier) {
            1 -> 0.22f
            2 -> 0.20f
            else -> 0.18f
        }
        val stepY = r * 0.34f

        // Warm gold ambient glow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(CoinAmber.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.80f),
                radius = w * 0.46f
            ),
            topLeft = Offset(w * 0.06f, h * 0.56f),
            size = Size(w * 0.88f, h * 0.40f)
        )

        fun drawStackColumn(cx: Float, baseY: Float, count: Int, topShine: Float) {
            for (i in 0 until count) {
                drawGoldCoin(
                    center = Offset(cx, baseY - i * stepY),
                    radius = r,
                    shineProgress = if (i == count - 1) topShine else -1f,
                    tiltRatio = 0.62f
                )
            }
        }

        when (tier) {
            1 -> {
                drawStackColumn(w * 0.42f, h * 0.74f, 4, shineProgress)
                drawGoldCoin(Offset(w * 0.68f, h * 0.72f), r * 0.92f, shineProgress)
            }
            2 -> {
                drawStackColumn(w * 0.34f, h * 0.76f, 5, -1f)
                drawStackColumn(w * 0.62f, h * 0.74f, 3, shineProgress)
                drawGoldCoin(Offset(w * 0.48f, h * 0.76f), r * 0.95f, shineProgress)
            }
            else -> {
                drawStackColumn(w * 0.26f, h * 0.74f, 5, -1f)
                drawStackColumn(w * 0.50f, h * 0.70f, 7, shineProgress)
                drawStackColumn(w * 0.74f, h * 0.74f, 4, -1f)
                drawGoldCoin(Offset(w * 0.34f, h * 0.78f), r * 0.96f, -1f)
                drawGoldCoin(Offset(w * 0.64f, h * 0.78f), r * 0.96f, shineProgress)
            }
        }
    }
}

/**
 * Unified crisp motorsport line icons (consistent stroke weight, rounded caps & joins)
 * for Garage, Shop, Rewards, Settings, and Nitro.
 */
@Composable
fun GarageLineIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.09f
        val s = size.minDimension
        val arch = Path().apply {
            moveTo(s * 0.12f, s * 0.86f)
            lineTo(s * 0.12f, s * 0.36f)
            lineTo(s * 0.50f, s * 0.14f)
            lineTo(s * 0.88f, s * 0.36f)
            lineTo(s * 0.88f, s * 0.86f)
        }
        drawPath(arch, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val carBody = Path().apply {
            moveTo(s * 0.25f, s * 0.72f)
            lineTo(s * 0.28f, s * 0.54f)
            lineTo(s * 0.40f, s * 0.42f)
            lineTo(s * 0.60f, s * 0.42f)
            lineTo(s * 0.72f, s * 0.54f)
            lineTo(s * 0.75f, s * 0.72f)
            close()
        }
        drawPath(carBody, color = tint, style = Stroke(width = sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(s * 0.26f, s * 0.82f), Offset(s * 0.34f, s * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(s * 0.66f, s * 0.82f), Offset(s * 0.74f, s * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun ShopLineIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.09f
        val s = size.minDimension
        val bag = Path().apply {
            moveTo(s * 0.20f, s * 0.34f)
            lineTo(s * 0.80f, s * 0.34f)
            lineTo(s * 0.86f, s * 0.86f)
            lineTo(s * 0.14f, s * 0.86f)
            close()
        }
        drawPath(bag, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(s * 0.34f, s * 0.14f),
            size = Size(s * 0.32f, s * 0.38f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        val gem = Path().apply {
            moveTo(s * 0.50f, s * 0.48f)
            lineTo(s * 0.62f, s * 0.60f)
            lineTo(s * 0.50f, s * 0.73f)
            lineTo(s * 0.38f, s * 0.60f)
            close()
        }
        drawPath(gem, color = tint, style = Stroke(width = sw * 0.85f, join = StrokeJoin.Round))
    }
}

@Composable
fun RewardsLineIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.09f
        val s = size.minDimension
        drawRoundRect(
            color = tint,
            topLeft = Offset(s * 0.14f, s * 0.34f),
            size = Size(s * 0.72f, s * 0.16f),
            cornerRadius = CornerRadius(s * 0.05f),
            style = Stroke(width = sw, join = StrokeJoin.Round)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(s * 0.20f, s * 0.50f),
            size = Size(s * 0.60f, s * 0.36f),
            cornerRadius = CornerRadius(s * 0.05f),
            style = Stroke(width = sw, join = StrokeJoin.Round)
        )
        drawLine(tint, Offset(s * 0.50f, s * 0.34f), Offset(s * 0.50f, s * 0.86f), strokeWidth = sw)
        val bow = Path().apply {
            moveTo(s * 0.50f, s * 0.34f)
            cubicTo(s * 0.30f, s * 0.34f, s * 0.26f, s * 0.14f, s * 0.44f, s * 0.20f)
            lineTo(s * 0.50f, s * 0.34f)
            cubicTo(s * 0.70f, s * 0.34f, s * 0.74f, s * 0.14f, s * 0.56f, s * 0.20f)
            close()
        }
        drawPath(bow, color = tint, style = Stroke(width = sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SettingsLineIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.09f
        val s = size.minDimension
        val rows = listOf(0.26f to 0.34f, 0.50f to 0.66f, 0.74f to 0.42f)
        for ((yFrac, knobFrac) in rows) {
            val y = s * yFrac
            val kx = s * knobFrac
            val kr = s * 0.10f
            drawLine(tint, Offset(s * 0.14f, y), Offset(kx - kr, y), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, Offset(kx + kr, y), Offset(s * 0.86f, y), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(tint, radius = kr, center = Offset(kx, y), style = Stroke(width = sw))
        }
    }
}

@Composable
fun NitroLineIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.095f
        val s = size.minDimension
        val bolt = Path().apply {
            moveTo(s * 0.56f, s * 0.12f)
            lineTo(s * 0.24f, s * 0.54f)
            lineTo(s * 0.48f, s * 0.54f)
            lineTo(s * 0.40f, s * 0.88f)
            lineTo(s * 0.76f, s * 0.44f)
            lineTo(s * 0.52f, s * 0.44f)
            close()
        }
        drawPath(
            bolt,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
