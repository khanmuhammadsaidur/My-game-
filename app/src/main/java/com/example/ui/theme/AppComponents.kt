package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RacingPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = RacingAccent,
    height: Dp = 52.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "button_press_scale"
    )

    val shape = RoundedCornerShape(14.dp)
    val bgBrush = if (enabled) {
        Brush.verticalGradient(
            colors = listOf(
                if (accentColor == RacingAccent) RacingAccentLight else accentColor,
                if (accentColor == RacingAccent) RacingAccentDark else accentColor.copy(alpha = 0.85f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(CharcoalElevated, CharcoalCard)
        )
    }
    Box(
        modifier = modifier
            .scale(pressScale)
            .minimumInteractiveComponentSize()
            .height(height)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.5f)
            )
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.22f) else CharcoalBorder,
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun CharcoalCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    borderColor: Color = if (highlighted) RacingAccent else CharcoalGlassBorder,
    backgroundColor: Color = CharcoalGlass,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.45f))
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Box(content = content)
    }
}

@Composable
fun WhitePanelCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.4f))
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = PanelWhite,
        border = BorderStroke(1.dp, PanelWhiteSubtle),
        tonalElevation = 2.dp
    ) {
        Box(content = content)
    }
}

@Composable
fun CurrencyPill(
    coins: Int,
    gems: Int,
    modifier: Modifier = Modifier,
    onAddGemsClick: (() -> Unit)? = null
) {
    var prevCoins by remember { mutableIntStateOf(coins) }
    var prevGems by remember { mutableIntStateOf(gems) }
    val coinScale = remember { Animatable(1f) }
    val gemScale = remember { Animatable(1f) }

    LaunchedEffect(coins) {
        if (coins != prevCoins) {
            val earned = coins > prevCoins
            prevCoins = coins
            coinScale.snapTo(if (earned) 1.30f else 0.86f)
            coinScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
        }
    }

    LaunchedEffect(gems) {
        if (gems != prevGems) {
            val earned = gems > prevGems
            prevGems = gems
            gemScale.snapTo(if (earned) 1.32f else 0.86f)
            gemScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .scale(coinScale.value)
                .clip(RoundedCornerShape(10.dp))
                .background(CharcoalGlass)
                .border(1.dp, CharcoalGlassBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GoldCoinIcon(modifier = Modifier.size(18.dp), contentDescriptionText = "Coins")
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = formatCompactNumber(coins),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }

        Row(
            modifier = Modifier
                .scale(gemScale.value)
                .clip(RoundedCornerShape(10.dp))
                .background(CharcoalGlass)
                .border(1.dp, CharcoalGlassBorder, RoundedCornerShape(10.dp))
                .then(
                    if (onAddGemsClick != null) {
                        Modifier.clickable { onAddGemsClick() }
                    } else {
                        Modifier
                    }
                )
                .padding(start = 9.dp, end = if (onAddGemsClick != null) 4.dp else 9.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FacetedGemIcon(modifier = Modifier.size(18.dp), contentDescriptionText = "Gems")
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = formatCompactNumber(gems),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false
            )
            if (onAddGemsClick != null) {
                Spacer(modifier = Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(RacingAccent)
                        .testTag("top_bar_add_gems_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Open Gem Shop",
                        tint = PanelWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RacingTopBar(
    title: String,
    coins: Int,
    gems: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddGemsClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .testTag("back_button")
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CharcoalGlass)
                .border(1.dp, CharcoalGlassBorder, RoundedCornerShape(12.dp))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        CurrencyPill(coins = coins, gems = gems, onAddGemsClick = onAddGemsClick)
    }
}

@Composable
fun FullBleedPhotoBackdrop(
    modifier: Modifier = Modifier,
    topScrimAlpha: Float = 0.78f,
    midScrimAlpha: Float = 0.66f,
    bottomScrimAlpha: Float = 0.92f
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBg)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_coastal_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to CharcoalBg.copy(alpha = topScrimAlpha),
                        0.45f to CharcoalBg.copy(alpha = midScrimAlpha),
                        1.0f to CharcoalBg.copy(alpha = bottomScrimAlpha)
                    )
                )
        )
    }
}

@Composable
fun StatBarWithPreview(
    label: String,
    currentValue: Float,
    previewDelta: Float,
    valueText: String,
    modifier: Modifier = Modifier,
    lightBackground: Boolean = false
) {
    val clampedCurrent = currentValue.coerceIn(0f, 1f)
    val clampedPreview = (clampedCurrent + previewDelta).coerceIn(clampedCurrent, 1f)
    val animCurrent by animateFloatAsState(
        targetValue = clampedCurrent,
        animationSpec = tween(durationMillis = 360),
        label = "stat_bar_current"
    )
    val animPreview by animateFloatAsState(
        targetValue = clampedPreview,
        animationSpec = tween(durationMillis = 360),
        label = "stat_bar_preview"
    )
    val labelCol = if (lightBackground) TextMutedOnWhite else TextSecondary
    val valueCol = if (lightBackground) TextOnWhite else TextPrimary
    val trackCol = if (lightBackground) PanelWhiteSubtle else CharcoalBg.copy(alpha = 0.75f)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = labelCol
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = valueCol
                )
                if (previewDelta > 0.001f) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+${(previewDelta * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PositiveGreen
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(trackCol)
        ) {
            if (animPreview > animCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animPreview)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(PositiveGreen)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(animCurrent)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(RacingAccent)
            )
        }
    }
}

fun formatCompactNumber(value: Int): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
        value >= 10_000 -> String.format(Locale.US, "%.1fK", value / 1_000f)
        else -> value.toString()
    }
}

private data class CurrencyFlightParticle(
    val isGem: Boolean,
    val isEarn: Boolean,
    val startNormX: Float,
    val startNormY: Float,
    val targetNormX: Float,
    val targetNormY: Float,
    val arcLiftX: Float,
    val delayFraction: Float
)

/**
 * Overlay that spawns realistic coins or gems flying in curved Bezier arcs into (when earned)
 * or outward from (when spent) the top-right currency counters.
 */
@Composable
fun CurrencyFlyOverlay(
    coins: Int,
    gems: Int,
    modifier: Modifier = Modifier,
    coinTargetNormX: Float = 0.72f,
    gemTargetNormX: Float = 0.89f,
    targetNormY: Float = 0.065f
) {
    var initialized by remember { mutableIntStateOf(0) }
    var lastCoins by remember { mutableIntStateOf(coins) }
    var lastGems by remember { mutableIntStateOf(gems) }
    var activeBurst by remember { mutableStateOf<List<CurrencyFlightParticle>>(emptyList()) }
    val flightProgress = remember { Animatable(0f) }

    LaunchedEffect(coins, gems) {
        if (initialized == 0) {
            initialized = 1
            lastCoins = coins
            lastGems = gems
            return@LaunchedEffect
        }
        val particles = mutableListOf<CurrencyFlightParticle>()
        if (coins != lastCoins) {
            val earned = coins > lastCoins
            lastCoins = coins
            val count = if (earned) 7 else 5
            for (i in 0 until count) {
                val angle = (i.toFloat() / count) * 2f * PI.toFloat()
                particles.add(
                    CurrencyFlightParticle(
                        isGem = false,
                        isEarn = earned,
                        startNormX = 0.50f + cos(angle) * 0.12f,
                        startNormY = 0.54f + sin(angle) * 0.10f,
                        targetNormX = coinTargetNormX,
                        targetNormY = targetNormY,
                        arcLiftX = ((i % 3) - 1) * 0.10f,
                        delayFraction = i * 0.055f
                    )
                )
            }
        }
        if (gems != lastGems) {
            val earned = gems > lastGems
            lastGems = gems
            val count = if (earned) 8 else 5
            for (i in 0 until count) {
                val angle = (i.toFloat() / count) * 2f * PI.toFloat() + 0.3f
                particles.add(
                    CurrencyFlightParticle(
                        isGem = true,
                        isEarn = earned,
                        startNormX = 0.50f + cos(angle) * 0.14f,
                        startNormY = 0.50f + sin(angle) * 0.11f,
                        targetNormX = gemTargetNormX,
                        targetNormY = targetNormY,
                        arcLiftX = ((i % 3) - 1) * 0.11f,
                        delayFraction = i * 0.050f
                    )
                )
            }
        }
        if (particles.isNotEmpty()) {
            activeBurst = particles
            flightProgress.snapTo(0f)
            flightProgress.animateTo(1f, tween(durationMillis = 720))
            activeBurst = emptyList()
        }
    }

    if (activeBurst.isNotEmpty()) {
        val tGlobal = flightProgress.value
        androidx.compose.foundation.Canvas(modifier = modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            activeBurst.forEach { p ->
                val localT = ((tGlobal - p.delayFraction) / (1f - p.delayFraction).coerceAtLeast(0.25f))
                    .coerceIn(0f, 1f)
                if (localT <= 0f || localT >= 1f) return@forEach

                val eased = localT * localT * (3f - 2f * localT)
                val sx = if (p.isEarn) p.startNormX else p.targetNormX
                val sy = if (p.isEarn) p.startNormY else p.targetNormY
                val ex = if (p.isEarn) p.targetNormX else p.startNormX
                val ey = if (p.isEarn) p.targetNormY else p.startNormY
                val cx = (sx + ex) * 0.5f + p.arcLiftX
                val cy = minOf(sy, ey) - 0.10f

                val omt = 1f - eased
                val px = (omt * omt * sx + 2f * omt * eased * cx + eased * eased * ex) * w
                val py = (omt * omt * sy + 2f * omt * eased * cy + eased * eased * ey) * h
                val iconPx = 18.dp.toPx() * (1.15f - 0.35f * eased)

                if (p.isGem) {
                    drawFacetedGem(
                        center = androidx.compose.ui.geometry.Offset(px, py),
                        gemSize = iconPx,
                        glintAlpha = if (localT in 0.25f..0.75f) 0.9f else 0f
                    )
                } else {
                    drawGoldCoin(
                        center = androidx.compose.ui.geometry.Offset(px, py),
                        radius = iconPx * 0.52f,
                        shineProgress = localT
                    )
                }
            }
        }
    }
}

/**
 * Slanted motorsport crown-shaped "K" emblem with a 3-point racing crown crest
 * in the orange-red racing accent sitting atop a bold italic "K".
 */
@Composable
fun KingDriftCrownKMark(
    modifier: Modifier = Modifier.size(width = 26.dp, height = 24.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outlineStroke = Stroke(
            width = (size.minDimension * 0.06f).coerceAtLeast(1.1f),
            join = StrokeJoin.Round
        )

        // Subtle soft shadow behind mark
        val shadowOffset = size.minDimension * 0.04f

        // 1. Bold italic "K" base
        val kPath = Path().apply {
            // Left slanted stem
            moveTo(w * 0.20f, h * 0.41f)
            lineTo(w * 0.37f, h * 0.41f)
            lineTo(w * 0.32f, h * 0.63f)
            lineTo(w * 0.66f, h * 0.41f)
            lineTo(w * 0.87f, h * 0.41f)
            lineTo(w * 0.46f, h * 0.66f)
            lineTo(w * 0.78f, h * 0.94f)
            lineTo(w * 0.56f, h * 0.94f)
            lineTo(w * 0.29f, h * 0.70f)
            lineTo(w * 0.25f, h * 0.94f)
            lineTo(w * 0.08f, h * 0.94f)
            close()
        }

        val kShadowPath = Path().apply {
            addPath(kPath, Offset(shadowOffset, shadowOffset * 1.3f))
        }
        drawPath(kShadowPath, color = Color.Black.copy(alpha = 0.48f))
        drawPath(
            path = kPath,
            brush = Brush.verticalGradient(
                colors = listOf(PanelWhite, Color(0xFFDCE3ED)),
                startY = h * 0.41f,
                endY = h * 0.94f
            )
        )
        drawPath(path = kPath, color = Color(0xFF141820), style = outlineStroke)

        // Small orange-red racing accent wedge on the lower kick of the K
        val kAccentLeg = Path().apply {
            moveTo(w * 0.58f, h * 0.94f)
            lineTo(w * 0.78f, h * 0.94f)
            lineTo(w * 0.68f, h * 0.85f)
            lineTo(w * 0.50f, h * 0.85f)
            close()
        }
        drawPath(path = kAccentLeg, color = RacingAccent)

        // 2. Motorsport 3-point metallic gold crown crest tilted forward
        val crownPath = Path().apply {
            moveTo(w * 0.20f, h * 0.36f)
            lineTo(w * 0.17f, h * 0.14f)
            lineTo(w * 0.35f, h * 0.26f)
            lineTo(w * 0.53f, h * 0.05f)
            lineTo(w * 0.67f, h * 0.26f)
            lineTo(w * 0.88f, h * 0.13f)
            lineTo(w * 0.79f, h * 0.36f)
            close()
        }
        val crownShadowPath = Path().apply {
            addPath(crownPath, Offset(shadowOffset, shadowOffset * 1.2f))
        }
        drawPath(crownShadowPath, color = Color.Black.copy(alpha = 0.55f))
        drawPath(
            path = crownPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFF5B8), Color(0xFFF5BC2E), Color(0xFFA8640B)),
                startY = h * 0.05f,
                endY = h * 0.36f
            )
        )
        drawPath(path = crownPath, color = Color(0xFF2B1702), style = outlineStroke)

        // Crisp specular jewels on the three gold crown tips
        drawCircle(
            color = Color(0xFFFFFCEB),
            radius = (size.minDimension * 0.042f).coerceAtLeast(1.1f),
            center = Offset(w * 0.525f, h * 0.09f)
        )
        drawCircle(
            color = Color(0xFFFFF2B2),
            radius = (size.minDimension * 0.028f).coerceAtLeast(0.8f),
            center = Offset(w * 0.19f, h * 0.16f)
        )
        drawCircle(
            color = Color(0xFFFFF2B2),
            radius = (size.minDimension * 0.028f).coerceAtLeast(0.8f),
            center = Offset(w * 0.86f, h * 0.15f)
        )
    }
}

/**
 * Bold italic racing-style "KING DRIFT" logo with orange-red accent and crown-K mark.
 */
@Composable
fun KingDriftLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (compact) {
        Row(
            modifier = modifier.testTag("king_drift_logo"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(25.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(RacingAccent)
            )
            Spacer(modifier = Modifier.width(7.dp))
            KingDriftCrownKMark(
                modifier = Modifier.size(width = 23.dp, height = 21.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "KING",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "DRIFT",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = RacingAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    } else {
        Column(
            modifier = modifier.testTag("king_drift_logo_hero"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            KingDriftCrownKMark(
                modifier = Modifier.size(width = 58.dp, height = 52.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "KING",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 38.sp,
                        letterSpacing = (-1.0).sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = "DRIFT",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 38.sp,
                        letterSpacing = (-1.0).sp
                    ),
                    color = RacingAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .width(172.dp)
                    .height(5.dp)
            ) {
                val slant = size.height * 0.9f
                val stripe = Path().apply {
                    moveTo(slant, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width - slant, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    path = stripe,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            RacingAccentLight,
                            RacingAccent,
                            RacingAccent.copy(alpha = 0.25f)
                        )
                    )
                )
            }
        }
    }
}
