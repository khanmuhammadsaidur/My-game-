package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R

@DrawableRes
fun carDrawableRes(carId: String): Int = when (carId) {
    "pulse" -> R.drawable.img_car_pulse
    "viper" -> R.drawable.img_car_viper
    "phantom" -> R.drawable.img_car_phantom
    "volt" -> R.drawable.img_car_volt
    "solaris" -> R.drawable.img_car_solaris
    "nebula" -> R.drawable.img_car_nebula
    else -> R.drawable.img_car_solaris
}

object RaceCarBitmapCache {
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun get(context: Context, carId: String): Bitmap {
        return cache.getOrPut(carId) {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, carDrawableRes(carId), opts)
        }
    }
}

/**
 * Renders the bundled photorealistic car drawable with:
 * - Warm golden-hour rim light
 * - Soft dark contact shadow on asphalt
 * - Subtle road reflection below the tires
 */
@Composable
fun PhotorealHeroCarStage(
    carId: String,
    carName: String,
    modifier: Modifier = Modifier,
    animateIdleHover: Boolean = true,
    showRoadReflection: Boolean = true,
    showGoldenRimLight: Boolean = true,
    rimAccentColor: Color = Color(0xFFFFB454)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hero_car_idle")
    val hoverPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_phase"
    )
    val hoverOffsetDp = if (animateIdleHover) hoverPhase * 2.5f else 0f
    val carPainter = painterResource(id = carDrawableRes(carId))

    Box(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        // 1. Warm golden-hour rim light + soft ambient ground contact shadow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (showGoldenRimLight) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            rimAccentColor.copy(alpha = 0.44f),
                            Color(0xFFF59E0B).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.56f, h * 0.42f),
                        radius = w * 0.54f
                    ),
                    topLeft = Offset(w * 0.04f, h * 0.06f),
                    size = Size(w * 0.94f, h * 0.72f)
                )
            }

            drawContactShadow(w = w, h = h)
        }

        // 2. Subtle road reflection directly beneath the tires with vertical fade
        if (showRoadReflection) {
            Image(
                painter = carPainter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxSize(0.50f)
                    .align(Alignment.BottomCenter)
                    .offset(y = (18f + hoverOffsetDp).dp)
                    .graphicsLayer {
                        scaleY = -0.36f
                        alpha = 0.28f
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )
        }

        // 3. Crisp photorealistic car asset
        Image(
            painter = carPainter,
            contentDescription = carName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxSize(0.84f)
                .align(Alignment.Center)
                .offset(y = (-6 + hoverOffsetDp).dp)
        )
    }
}

private fun DrawScope.drawContactShadow(w: Float, h: Float) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xD8040507),
                Color(0x8806080B),
                Color.Transparent
            ),
            center = Offset(w * 0.50f, h * 0.80f),
            radius = w * 0.48f
        ),
        topLeft = Offset(w * 0.05f, h * 0.67f),
        size = Size(w * 0.90f, h * 0.25f)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xEE020305),
                Color(0x99030407),
                Color.Transparent
            ),
            center = Offset(w * 0.50f, h * 0.80f),
            radius = w * 0.36f
        ),
        topLeft = Offset(w * 0.14f, h * 0.72f),
        size = Size(w * 0.72f, h * 0.14f)
    )
}
