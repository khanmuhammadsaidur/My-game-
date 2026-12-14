package com.example.ui.race

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sign

private const val MAX_WHEEL_ANGLE_DEG = 135f

/**
 * Realistic touch-rotatable GT steering wheel.
 * Dragging rotates up to ±135° for smooth analog steering, and releasing smoothly springs back to 0°.
 */
@Composable
fun SteeringWheelControl(
    enabled: Boolean,
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    wheelSize: Dp = 148.dp
) {
    val wheelAngle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnSteer by rememberUpdatedState(onSteerChange)
    var isTouching by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            isTouching = false
            wheelAngle.snapTo(0f)
            currentOnSteer(0f)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            currentOnSteer(0f)
        }
    }

    Box(
        modifier = modifier
            .size(wheelSize)
            .alpha(if (isTouching) 0.84f else 0.66f)
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = "Steering wheel control" }
            .testTag("steering_wheel_control")
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val center = Offset(size.width / 2f, size.height / 2f)
                val deadRadiusPx = size.width * 0.12f

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    scope.launch { wheelAngle.stop() }

                    var prevPos = down.position
                    var prevAngleRad = atan2(prevPos.y - center.y, prevPos.x - center.x)
                    var angleDeg = wheelAngle.value

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                        val pos = change.position
                        val distFromCenter = hypot(pos.x - center.x, pos.y - center.y)

                        val deltaDeg = if (distFromCenter > deadRadiusPx &&
                            hypot(prevPos.x - center.x, prevPos.y - center.y) > deadRadiusPx
                        ) {
                            val currentRad = atan2(pos.y - center.y, pos.x - center.x)
                            var diff = currentRad - prevAngleRad
                            while (diff > PI) diff -= (2.0 * PI).toFloat()
                            while (diff < -PI) diff += (2.0 * PI).toFloat()
                            prevAngleRad = currentRad
                            (diff * (180f / PI.toFloat()))
                        } else {
                            // Horizontal swipe fallback when finger passes near hub center
                            prevAngleRad = atan2(pos.y - center.y, pos.x - center.x)
                            ((pos.x - prevPos.x) / (size.width * 0.55f)) * MAX_WHEEL_ANGLE_DEG
                        }
                        prevPos = pos

                        angleDeg = (angleDeg + deltaDeg).coerceIn(-MAX_WHEEL_ANGLE_DEG, MAX_WHEEL_ANGLE_DEG)
                        scope.launch {
                            wheelAngle.snapTo(angleDeg)
                        }
                        currentOnSteer((angleDeg / MAX_WHEEL_ANGLE_DEG).coerceIn(-1f, 1f))
                    }

                    isTouching = false
                    scope.launch {
                        wheelAngle.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) {
                            currentOnSteer((value / MAX_WHEEL_ANGLE_DEG).coerceIn(-1f, 1f))
                        }
                        currentOnSteer(0f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.44f
            val center = Offset(size.width / 2f, size.height / 2f)
            val rimThickness = radius * 0.23f

            // Subtle ambient drop backing behind wheel
            drawCircle(
                color = CharcoalBg.copy(alpha = if (isTouching) 0.55f else 0.35f),
                radius = radius + rimThickness * 0.65f,
                center = center
            )

            rotate(degrees = wheelAngle.value, pivot = center) {
                // Brushed aluminum 3-spoke structural frame
                val spokeBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFF9CA3AF), Color(0xFF4B5563), Color(0xFF6B7280))
                )
                // Left spoke
                drawLine(
                    brush = spokeBrush,
                    start = Offset(center.x - radius * 0.14f, center.y + radius * 0.04f),
                    end = Offset(center.x - radius * 0.88f, center.y + radius * 0.08f),
                    strokeWidth = radius * 0.22f,
                    cap = StrokeCap.Butt
                )
                // Right spoke
                drawLine(
                    brush = spokeBrush,
                    start = Offset(center.x + radius * 0.14f, center.y + radius * 0.04f),
                    end = Offset(center.x + radius * 0.88f, center.y + radius * 0.08f),
                    strokeWidth = radius * 0.22f,
                    cap = StrokeCap.Butt
                )
                // Bottom spoke (flat-bottom motorsport style)
                drawLine(
                    brush = spokeBrush,
                    start = Offset(center.x, center.y + radius * 0.15f),
                    end = Offset(center.x, center.y + radius * 0.88f),
                    strokeWidth = radius * 0.24f,
                    cap = StrokeCap.Butt
                )

                // Dark shadow under rim
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = radius,
                    center = Offset(center.x, center.y + 3.dp.toPx()),
                    style = Stroke(width = rimThickness)
                )

                // Perforated dark Alcantara / leather wheel rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2B303A), Color(0xFF14171D), Color(0xFF232731)),
                        center = center,
                        radius = radius + rimThickness * 0.5f
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = rimThickness)
                )

                // Inner contrast stitching ring
                drawCircle(
                    color = Color(0xFF9CA3AF).copy(alpha = 0.35f),
                    radius = radius - rimThickness * 0.22f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Ergonomic 9 and 3 o'clock thumb bolsters
                drawArc(
                    color = Color(0xFF2F3542),
                    startAngle = 152f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = rimThickness * 1.18f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFF2F3542),
                    startAngle = -28f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = rimThickness * 1.18f, cap = StrokeCap.Round)
                )

                // 12 o'clock racing red center stripe
                drawArc(
                    color = RacingAccent,
                    startAngle = -96f,
                    sweepAngle = 12f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = rimThickness * 1.04f, cap = StrokeCap.Butt)
                )

                // Center carbon horn hub
                drawCircle(
                    color = Color(0xFF374151),
                    radius = radius * 0.33f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF12151B),
                    radius = radius * 0.29f,
                    center = center
                )
                drawCircle(
                    color = if (isTouching) RacingAccent else CharcoalBorder,
                    radius = radius * 0.29f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Center emblem chevron
                val chevron = Path().apply {
                    moveTo(center.x, center.y - radius * 0.11f)
                    lineTo(center.x + radius * 0.11f, center.y + radius * 0.08f)
                    lineTo(center.x, center.y + radius * 0.03f)
                    lineTo(center.x - radius * 0.11f, center.y + radius * 0.08f)
                    close()
                }
                drawPath(chevron, color = PanelWhite)
            }
        }
    }
}

/**
 * Large right-hand brushed-metal Gas pedal with real multitouch hold state.
 */
@Composable
fun AcceleratorPedal(
    enabled: Boolean,
    isPressed: Boolean,
    autoGasEnabled: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 114.dp
) {
    val currentOnPressed by rememberUpdatedState(onPressedChange)

    DisposableEffect(enabled) {
        if (!enabled) currentOnPressed(false)
        onDispose { currentOnPressed(false) }
    }

    val activeHighlight = isPressed || autoGasEnabled
    val borderColor = when {
        isPressed -> PositiveGreen
        autoGasEnabled -> PositiveGreen.copy(alpha = 0.55f)
        else -> CharcoalBorder
    }

    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .alpha(if (isPressed) 0.86f else 0.66f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = "Gas pedal" }
            .testTag("gas_pedal")
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    currentOnPressed(true)
                    waitForUpOrCancellation()
                    currentOnPressed(false)
                }
            },
        shape = RoundedCornerShape(14.dp),
        color = if (isPressed) Color(0xFF232B27) else CharcoalCard.copy(alpha = 0.78f),
        border = BorderStroke(if (isPressed) 2.dp else 1.2.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padLeft = size.width * 0.16f
                val padRight = size.width * 0.84f
                val topY = size.height * 0.12f
                val bottomY = size.height * 0.88f

                // Metallic pedal plate
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (isPressed) {
                            listOf(Color(0xFF6B7280), Color(0xFF374151))
                        } else {
                            listOf(Color(0xFF9CA3AF), Color(0xFF4B5563))
                        }
                    ),
                    topLeft = Offset(padLeft, topY),
                    size = Size(padRight - padLeft, bottomY - topY),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )

                // Rubber traction ribs
                val ribCount = 6
                val stepY = (bottomY - topY - 26.dp.toPx()) / ribCount
                for (i in 0 until ribCount) {
                    val y = topY + 12.dp.toPx() + i * stepY
                    drawRoundRect(
                        color = Color(0xFF14171D),
                        topLeft = Offset(padLeft + 6.dp.toPx(), y),
                        size = Size((padRight - padLeft) - 12.dp.toPx(), 5.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Active throttle bar at top
                drawRoundRect(
                    color = if (activeHighlight) PositiveGreen else CharcoalBg,
                    topLeft = Offset(padLeft + 6.dp.toPx(), topY + 4.dp.toPx()),
                    size = Size((padRight - padLeft) - 12.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (autoGasEnabled && !isPressed) "AUTO" else "GAS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    ),
                    color = if (activeHighlight) PositiveGreen else PanelWhite
                )
            }
        }
    }
}

/**
 * Wide Brake pedal positioned on the left with real multitouch hold state.
 */
@Composable
fun BrakePedal(
    enabled: Boolean,
    isPressed: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 74.dp,
    height: Dp = 74.dp
) {
    val currentOnPressed by rememberUpdatedState(onPressedChange)

    DisposableEffect(enabled) {
        if (!enabled) currentOnPressed(false)
        onDispose { currentOnPressed(false) }
    }

    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .alpha(if (isPressed) 0.86f else 0.66f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = "Brake pedal" }
            .testTag("brake_pedal")
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    currentOnPressed(true)
                    waitForUpOrCancellation()
                    currentOnPressed(false)
                }
            },
        shape = RoundedCornerShape(14.dp),
        color = if (isPressed) Color(0xFF331B1E) else CharcoalCard.copy(alpha = 0.78f),
        border = BorderStroke(if (isPressed) 2.dp else 1.2.dp, if (isPressed) DangerRed else CharcoalBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padLeft = size.width * 0.14f
                val padRight = size.width * 0.86f
                val topY = size.height * 0.14f
                val bottomY = size.height * 0.78f

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (isPressed) {
                            listOf(Color(0xFF525866), Color(0xFF282C34))
                        } else {
                            listOf(Color(0xFF7B8494), Color(0xFF3F4652))
                        }
                    ),
                    topLeft = Offset(padLeft, topY),
                    size = Size(padRight - padLeft, bottomY - topY),
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                )

                val ribCount = 4
                val stepX = (padRight - padLeft - 14.dp.toPx()) / ribCount
                for (i in 0 until ribCount) {
                    val x = padLeft + 9.dp.toPx() + i * stepX
                    drawRoundRect(
                        color = Color(0xFF14171D),
                        topLeft = Offset(x, topY + 7.dp.toPx()),
                        size = Size(5.dp.toPx(), (bottomY - topY) - 14.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Caliper red indicator line
                drawRoundRect(
                    color = if (isPressed) DangerRed else DangerRed.copy(alpha = 0.5f),
                    topLeft = Offset(padLeft + 4.dp.toPx(), topY + 2.dp.toPx()),
                    size = Size((padRight - padLeft) - 8.dp.toPx(), 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            Text(
                text = "BRAKE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp
                ),
                color = if (isPressed) DangerRed else PanelWhite,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            )
        }
    }
}

/**
 * Simple hold-to-steer left/right buttons for players who select Button controls in Settings.
 */
@Composable
fun SimpleSteerButtons(
    enabled: Boolean,
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 64.dp
) {
    var leftPressed by remember { mutableStateOf(false) }
    var rightPressed by remember { mutableStateOf(false) }
    val currentOnSteer by rememberUpdatedState(onSteerChange)

    LaunchedEffect(enabled, leftPressed, rightPressed) {
        val target = when {
            !enabled -> 0f
            leftPressed && !rightPressed -> -1f
            rightPressed && !leftPressed -> 1f
            else -> 0f
        }
        currentOnSteer(target)
    }

    DisposableEffect(Unit) {
        onDispose { currentOnSteer(0f) }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .size(buttonSize)
                .alpha(if (leftPressed) 0.86f else 0.66f)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .semantics { contentDescription = "Steer left" }
                .testTag("steer_left_button")
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        leftPressed = true
                        waitForUpOrCancellation()
                        leftPressed = false
                    }
                },
            shape = CircleShape,
            color = if (leftPressed) RacingAccent.copy(alpha = 0.28f) else CharcoalCard.copy(alpha = 0.76f),
            border = BorderStroke(1.5.dp, if (leftPressed) RacingAccent else CharcoalBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = PanelWhite,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Surface(
            modifier = Modifier
                .size(buttonSize)
                .alpha(if (rightPressed) 0.86f else 0.66f)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .semantics { contentDescription = "Steer right" }
                .testTag("steer_right_button")
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        rightPressed = true
                        waitForUpOrCancellation()
                        rightPressed = false
                    }
                },
            shape = CircleShape,
            color = if (rightPressed) RacingAccent.copy(alpha = 0.28f) else CharcoalCard.copy(alpha = 0.76f),
            border = BorderStroke(1.5.dp, if (rightPressed) RacingAccent else CharcoalBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PanelWhite,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}

/**
 * Visual cockpit indicator showing live tilt angle when Tilt Steering mode is active.
 */
@Composable
fun TiltHudIndicator(
    steerValue: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.alpha(0.74f),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalCard.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = null,
                    tint = RacingAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "TILT STEER",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .width(120.dp)
                    .height(14.dp)
            ) {
                val trackY = size.height / 2f
                drawRoundRect(
                    color = CharcoalBg,
                    topLeft = Offset(0f, trackY - 3.dp.toPx()),
                    size = Size(size.width, 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawLine(
                    color = TextSecondary.copy(alpha = 0.5f),
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )
                val dotX = (0.5f + steerValue.coerceIn(-1f, 1f) * 0.45f) * size.width
                drawCircle(
                    color = RacingAccent,
                    radius = 5.5.dp.toPx(),
                    center = Offset(dotX, trackY)
                )
            }
        }
    }
}

/**
 * Observes the device accelerometer/gravity orientation compensated for current screen rotation.
 * Returns normalized lateral tilt (~ -1f .. +1f).
 */
@Composable
fun rememberRawTiltState(active: Boolean): Pair<State<Float>, Boolean> {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val accelerometer = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val rawTiltState = remember { mutableFloatStateOf(0f) }

    DisposableEffect(active, sensorManager, accelerometer) {
        if (!active || sensorManager == null || accelerometer == null) {
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                private var filteredTilt = 0f

                override fun onSensorChanged(event: SensorEvent) {
                    val rotation = getCurrentDisplayRotation(context)
                    val x = event.values[0]
                    val y = event.values[1]
                    val rawG = when (rotation) {
                        Surface.ROTATION_90 -> -y / 9.81f
                        Surface.ROTATION_270 -> y / 9.81f
                        Surface.ROTATION_180 -> -x / 9.81f
                        else -> x / 9.81f
                    }
                    // Low-pass filter for smooth, jitter-free steering
                    filteredTilt = filteredTilt * 0.72f + rawG * 0.28f
                    rawTiltState.floatValue = filteredTilt.coerceIn(-1f, 1f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    return rawTiltState to (accelerometer != null)
}

/**
 * Feeds calibrated Tilt sensor input into [onSteerChange] during active racing.
 */
@Composable
fun TiltSteeringEffect(
    enabled: Boolean,
    calibrationOffset: Float,
    onRawTiltUpdate: (Float) -> Unit,
    onSteerChange: (Float) -> Unit
) {
    val (rawTiltState, hasSensor) = rememberRawTiltState(active = enabled)
    val currentOnSteer by rememberUpdatedState(onSteerChange)
    val currentOnRawUpdate by rememberUpdatedState(onRawTiltUpdate)

    LaunchedEffect(enabled, hasSensor, rawTiltState.value, calibrationOffset) {
        val raw = rawTiltState.value
        currentOnRawUpdate(raw)
        if (!enabled || !hasSensor) {
            currentOnSteer(0f)
        } else {
            val delta = raw - calibrationOffset
            val deadzone = 0.045f
            val normalized = if (abs(delta) <= deadzone) {
                0f
            } else {
                // Full steering lock at ~30 degrees (~0.50g)
                ((abs(delta) - deadzone) / 0.45f).coerceIn(0f, 1f) * sign(delta)
            }
            currentOnSteer(normalized)
        }
    }

    DisposableEffect(Unit) {
        onDispose { currentOnSteer(0f) }
    }
}

private fun getCurrentDisplayRotation(context: Context): Int {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }.getOrDefault(Surface.ROTATION_0)
}
