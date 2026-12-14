package com.example.ui.race

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.HapticManager
import com.example.audio.SoundEngine
import com.example.data.GameUiState
import com.example.model.GameCatalog
import com.example.model.SteeringMode
import com.example.ui.race.pseudo3d.Pseudo3DRaceView
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CurrencyFlyOverlay
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Exo2ItalicFontFamily
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.GemSky
import com.example.ui.theme.GoldCoinIcon
import com.example.ui.theme.KingDriftLogo
import com.example.ui.theme.NitroLineIcon
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingAccentLight
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.TextOnWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RaceScreen(
    uiState: GameUiState,
    soundEngine: SoundEngine,
    hapticManager: HapticManager,
    onGrantTiltPermissionAndCalibrate: (Float) -> Unit,
    onCalibrateTilt: (Float) -> Unit,
    onReviveWithGems: (Int, (Boolean) -> Unit) -> Unit,
    onRaceFinished: (RaceSummary, Boolean) -> Unit,
    onExitToMenu: () -> Unit
) {
    var raceRunKey by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    var isLoadingRace by remember(raceRunKey) { mutableStateOf(true) }
    val raceLoadProgress = remember(raceRunKey) { Animatable(0f) }
    var crashSummary by remember(raceRunKey) { mutableStateOf<RaceSummary?>(null) }
    var latestRawTilt by remember { mutableFloatStateOf(uiState.tiltCalibrationOffset) }
    var tiltDeclinedToWheel by remember { mutableStateOf(false) }

    LaunchedEffect(raceRunKey) {
        isLoadingRace = true
        raceLoadProgress.snapTo(0f)
        raceLoadProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        isLoadingRace = false
    }

    var recordedCoins by remember(raceRunKey) { mutableIntStateOf(0) }
    var recordedGems by remember(raceRunKey) { mutableIntStateOf(0) }
    var recordedDistance by remember(raceRunKey) { mutableIntStateOf(0) }
    var recordedNearMisses by remember(raceRunKey) { mutableIntStateOf(0) }
    var hasRecordedRunCount by remember(raceRunKey) { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = remember(context) { context as? Activity }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Respect user's Landscape default for racing and restore orientation on exit
    DisposableEffect(activity, uiState.landscapeRaceDefault) {
        activity?.requestedOrientation = if (uiState.landscapeRaceDefault) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val needsTiltPermission = uiState.steeringMode == SteeringMode.TILT &&
        !uiState.tiltPermissionGranted &&
        !tiltDeclinedToWheel
    val effectivePaused = isPaused || needsTiltPermission || isLoadingRace

    val carSpec = remember(uiState.selectedCarId) { GameCatalog.carById(uiState.selectedCarId) }
    val carProgress = remember(uiState.selectedCarId, uiState.carProgressMap) {
        uiState.carProgress(uiState.selectedCarId)
    }
    val carCustomization = remember(uiState.selectedCarId, uiState.carCustomizationMap) {
        uiState.carCustomization(uiState.selectedCarId)
    }
    val trackSpec = remember(uiState.selectedTrackId) { GameCatalog.trackById(uiState.selectedTrackId) }

    val engine = remember(raceRunKey) {
        crashSummary = null
        isPaused = false
        RaceEngine(
            carSpec = carSpec,
            carProgress = carProgress,
            carCustomization = carCustomization,
            trackSpec = trackSpec,
            rainActive = uiState.rainEnabled,
            autoGasEnabled = uiState.autoGasEnabled,
            steeringSensitivity = uiState.steeringSensitivity,
            previousBestScore = uiState.bestScore,
            onCoinPickup = { soundEngine.playCoin() },
            onGemPickup = { soundEngine.playGem() },
            onNitroStart = {
                soundEngine.playNitro()
                hapticManager.playNitroBurst(uiState.hapticsEnabled)
            },
            onNearMiss = { soundEngine.playNearMiss() },
            onCurbHit = { hapticManager.playCurbRumble(uiState.hapticsEnabled) },
            onCrash = { summary ->
                crashSummary = summary
                val deltaCoins = (summary.coinsEarned - recordedCoins).coerceAtLeast(0)
                val deltaGems = (summary.gemsEarned - recordedGems).coerceAtLeast(0)
                val deltaDist = (summary.distanceMeters - recordedDistance).coerceAtLeast(0)
                val deltaNear = (summary.nearMisses - recordedNearMisses).coerceAtLeast(0)
                recordedCoins = summary.coinsEarned
                recordedGems = summary.gemsEarned
                recordedDistance = summary.distanceMeters
                recordedNearMisses = summary.nearMisses
                val incrementRace = !hasRecordedRunCount
                hasRecordedRunCount = true
                onRaceFinished(
                    summary.copy(
                        coinsEarned = deltaCoins,
                        gemsEarned = deltaGems,
                        distanceMeters = deltaDist,
                        nearMisses = deltaNear
                    ),
                    incrementRace
                )
            }
        )
    }

    // Active Tilt Sensor Monitor (reads raw tilt for calibration too)
    val tiltActive = uiState.steeringMode == SteeringMode.TILT && !tiltDeclinedToWheel
    if (tiltActive) {
        TiltSteeringEffect(
            enabled = uiState.tiltPermissionGranted && !effectivePaused && !engine.isCrashed,
            calibrationOffset = uiState.tiltCalibrationOffset,
            onRawTiltUpdate = { latestRawTilt = it },
            onSteerChange = { engine.steerInput = it }
        )
    }

    LaunchedEffect(engine.isCrashed) {
        if (engine.isCrashed) {
            soundEngine.stopEngine()
            soundEngine.playCrash()
            hapticManager.playCrashImpact(uiState.hapticsEnabled)
        }
    }

    DisposableEffect(lifecycleOwner, effectivePaused, engine.isCrashed) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                isPaused = true
                engine.isGasPressed = false
                engine.isBrakePressed = false
                soundEngine.stopEngine()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (!effectivePaused && !engine.isCrashed) {
            soundEngine.startEngine()
        } else {
            soundEngine.stopEngine()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            soundEngine.stopEngine()
        }
    }

    LaunchedEffect(engine, effectivePaused) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && !effectivePaused) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    engine.step(dt)
                    soundEngine.updateEngineTelemetry(
                        speedNorm = (engine.speedKmh / 360f).coerceIn(0.1f, 1.3f),
                        isNitro = engine.isNitroActive
                    )
                }
                lastNanos = frameNanos
            }
        }
    }

    BackHandler {
        if (crashSummary != null) {
            onExitToMenu()
        } else {
            isPaused = !isPaused
        }
    }

    val controlsEnabled = !effectivePaused && !engine.isCrashed
    val effectiveSteeringMode = if (tiltDeclinedToWheel) SteeringMode.WHEEL else uiState.steeringMode

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
    ) {
        val screenMaxWidth = this@BoxWithConstraints.maxWidth
        val screenMaxHeight = this@BoxWithConstraints.maxHeight
        val isLandscape = screenMaxWidth > screenMaxHeight

        // Full-Screen 60 FPS Photo-Realistic Pseudo-3D Race Renderer
        Pseudo3DRaceView(
            engine = engine,
            cameraMode = uiState.cameraMode,
            graphicsQuality = uiState.graphicsQuality,
            modifier = Modifier.fillMaxSize()
        )

        // Flying Coin/Gem pickups animating into top-right HUD counters
        CurrencyFlyOverlay(
            coins = engine.runCoins,
            gems = engine.runGems,
            coinTargetNormX = 0.72f,
            gemTargetNormX = 0.83f,
            targetNormY = 0.055f,
            modifier = Modifier.fillMaxSize()
        )

        // Floating Callouts
        engine.callouts.forEach { callout ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(callout.life.coerceIn(0f, 1f)),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CharcoalBg.copy(alpha = 0.85f),
                    modifier = Modifier.offset(y = (screenMaxHeight * callout.yNorm))
                ) {
                    Text(
                        text = callout.text,
                        style = MaterialTheme.typography.labelLarge,
                        color = callout.color,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        val runCoinBounce = remember { Animatable(1f) }
        val runGemBounce = remember { Animatable(1f) }
        LaunchedEffect(engine.runCoins) {
            if (engine.runCoins > 0) {
                runCoinBounce.snapTo(1.24f)
                runCoinBounce.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
        }
        LaunchedEffect(engine.runGems) {
            if (engine.runGems > 0) {
                runGemBounce.snapTo(1.28f)
                runGemBounce.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
        }

        // Slim Edge-Aligned Top Telemetry Strip (keeps center sky & road horizon wide open)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = if (isLandscape) 4.dp else 6.dp)
        ) {
            // Top-Left Slim Score & Distance Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalGlass.copy(alpha = 0.70f),
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = trackSpec.name.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = RacingAccent
                        )
                        Text(
                            text = "${engine.score}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "DIST",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = TextSecondary
                        )
                        Text(
                            text = "${engine.distanceMeters.toInt()} m",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Center Drift Indicator (only shown when drifting)
            if (engine.isDrifting) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RacingAccent.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, RacingAccent),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = "DRIFT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = RacingAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            // Top-Right Slim Run Pickups + Pause Button
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalGlass.copy(alpha = 0.70f),
                    border = BorderStroke(1.dp, CharcoalGlassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.scale(runCoinBounce.value)
                        ) {
                            GoldCoinIcon(modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "+${engine.runCoins}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = TextPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.scale(runGemBounce.value)
                        ) {
                            FacetedGemIcon(modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "+${engine.runGems}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = TextPrimary
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { isPaused = true },
                    modifier = Modifier
                        .testTag("pause_button")
                        .size(48.dp)
                        .alpha(0.84f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PanelWhite)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = "Pause race",
                        tint = TextOnWhite
                    )
                }
            }
        }

        // Bottom Controls & Realistic Dashboard HUD (Landscape vs Portrait adaptive)
        if (isLandscape) {
            // LANDSCAPE COCKPIT: Steering & Brake on Left, Analog Gauges Bottom-Center, Nitro above Gas on Right
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Left Control Cluster: Steering + Brake Pedal
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (effectiveSteeringMode) {
                        SteeringMode.WHEEL -> {
                            SteeringWheelControl(
                                enabled = controlsEnabled,
                                onSteerChange = { engine.steerInput = it },
                                wheelSize = 134.dp
                            )
                            BrakePedal(
                                enabled = controlsEnabled,
                                isPressed = engine.isBrakePressed,
                                onPressedChange = { engine.isBrakePressed = it },
                                width = 64.dp,
                                height = 74.dp
                            )
                        }
                        SteeringMode.TILT -> {
                            BrakePedal(
                                enabled = controlsEnabled,
                                isPressed = engine.isBrakePressed,
                                onPressedChange = { engine.isBrakePressed = it },
                                width = 76.dp,
                                height = 80.dp
                            )
                            TiltHudIndicator(
                                steerValue = engine.steerInput
                            )
                        }
                        SteeringMode.BUTTONS -> {
                            SimpleSteerButtons(
                                enabled = controlsEnabled,
                                onSteerChange = { engine.steerInput = it },
                                buttonSize = 62.dp
                            )
                            BrakePedal(
                                enabled = controlsEnabled,
                                isPressed = engine.isBrakePressed,
                                onPressedChange = { engine.isBrakePressed = it },
                                width = 64.dp,
                                height = 74.dp
                            )
                        }
                    }
                }

                // Bottom-Center Larger Analog Speedometer & Rev Gauge with Digital Readout
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalGlass.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CharcoalGlassBorder),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnalogGaugeDial(
                            valueNorm = (engine.speedKmh / 360f).coerceIn(0f, 1f),
                            centerValue = "${engine.speedKmh.toInt()}",
                            unitLabel = "KM/H",
                            redlineStart = 0.85f,
                            valueFontSize = 16.sp,
                            modifier = Modifier.size(76.dp)
                        )
                        AnalogGaugeDial(
                            valueNorm = engine.rpmNorm.coerceIn(0f, 1f),
                            centerValue = "G${engine.currentGear}",
                            unitLabel = "RPM",
                            redlineStart = 0.78f,
                            valueFontSize = 15.sp,
                            modifier = Modifier.size(76.dp)
                        )
                        NitroCompactBar(
                            nitroCharge = engine.nitroCharge,
                            isNitroActive = engine.isNitroActive,
                            modifier = Modifier.width(66.dp)
                        )
                    }
                }

                // Right Control Cluster: Nitro Button directly above Gas Pedal
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NitroPedalButton(
                        nitroCharge = engine.nitroCharge,
                        isNitroActive = engine.isNitroActive,
                        isCrashed = engine.isCrashed,
                        onClick = { engine.activateNitro() },
                        width = 74.dp,
                        height = 48.dp
                    )
                    AcceleratorPedal(
                        enabled = controlsEnabled,
                        isPressed = engine.isGasPressed,
                        autoGasEnabled = uiState.autoGasEnabled,
                        onPressedChange = { engine.isGasPressed = it },
                        width = 74.dp,
                        height = 114.dp
                    )
                }
            }
        } else {
            // PORTRAIT COCKPIT: Larger Analog + Digital Instrument Cluster above Semi-Transparent Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalGlass.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CharcoalGlassBorder),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AnalogGaugeDial(
                            valueNorm = (engine.speedKmh / 360f).coerceIn(0f, 1f),
                            centerValue = "${engine.speedKmh.toInt()}",
                            unitLabel = "KM/H",
                            redlineStart = 0.85f,
                            valueFontSize = 16.sp,
                            modifier = Modifier.size(76.dp)
                        )
                        AnalogGaugeDial(
                            valueNorm = engine.rpmNorm.coerceIn(0f, 1f),
                            centerValue = "G${engine.currentGear}",
                            unitLabel = "RPM",
                            redlineStart = 0.78f,
                            valueFontSize = 15.sp,
                            modifier = Modifier.size(76.dp)
                        )
                        NitroCompactBar(
                            nitroCharge = engine.nitroCharge,
                            isNitroActive = engine.isNitroActive,
                            modifier = Modifier.width(84.dp)
                        )
                    }
                }

                // Bottom Ergonomic Row: Brake (Left) | Wheel/Tilt/Buttons (Center) | Nitro + Gas (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    BrakePedal(
                        enabled = controlsEnabled,
                        isPressed = engine.isBrakePressed,
                        onPressedChange = { engine.isBrakePressed = it },
                        width = 68.dp,
                        height = 76.dp
                    )

                    when (effectiveSteeringMode) {
                        SteeringMode.WHEEL -> {
                            SteeringWheelControl(
                                enabled = controlsEnabled,
                                onSteerChange = { engine.steerInput = it },
                                wheelSize = 136.dp
                            )
                        }
                        SteeringMode.TILT -> {
                            TiltHudIndicator(
                                steerValue = engine.steerInput,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }
                        SteeringMode.BUTTONS -> {
                            SimpleSteerButtons(
                                enabled = controlsEnabled,
                                onSteerChange = { engine.steerInput = it },
                                buttonSize = 60.dp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NitroPedalButton(
                            nitroCharge = engine.nitroCharge,
                            isNitroActive = engine.isNitroActive,
                            isCrashed = engine.isCrashed,
                            onClick = { engine.activateNitro() },
                            width = 68.dp,
                            height = 44.dp
                        )
                        AcceleratorPedal(
                            enabled = controlsEnabled,
                            isPressed = engine.isGasPressed,
                            autoGasEnabled = uiState.autoGasEnabled,
                            onPressedChange = { engine.isGasPressed = it },
                            width = 68.dp,
                            height = 102.dp
                        )
                    }
                }
            }
        }

        // First-use Motion Sensor Permission & Calibration Prompt for Tilt Mode
        if (needsTiltPermission) {
            AlertDialog(
                onDismissRequest = { tiltDeclinedToWheel = true },
                containerColor = CharcoalCard,
                icon = {
                    Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = RacingAccent)
                },
                title = { Text("Enable Motion Steering?", color = TextPrimary) },
                text = {
                    Text(
                        "Tilt steering uses your phone's motion sensor to steer left and right smoothly. Hold the phone comfortably and tap Allow & Calibrate to set your center angle.",
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { onGrantTiltPermissionAndCalibrate(latestRawTilt) },
                        colors = ButtonDefaults.textButtonColors(contentColor = RacingAccent)
                    ) {
                        Text("ALLOW & CALIBRATE")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { tiltDeclinedToWheel = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = PanelWhite)
                    ) {
                        Text("USE WHEEL INSTEAD")
                    }
                }
            )
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = isPaused && crashSummary == null,
            enter = fadeIn() + scaleIn(initialScale = 0.95f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalBg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CharcoalGlass,
                    border = BorderStroke(1.dp, CharcoalGlassBorder),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "RACE PAUSED",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Score: ${engine.score} • ${engine.distanceMeters.toInt()} m",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        RacingPrimaryButton(
                            onClick = { isPaused = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PanelWhite)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("RESUME", style = MaterialTheme.typography.labelLarge, color = PanelWhite)
                        }
                        if (uiState.steeringMode == SteeringMode.TILT && uiState.tiltPermissionGranted) {
                            Spacer(modifier = Modifier.height(10.dp))
                            RacingPrimaryButton(
                                onClick = { onCalibrateTilt(latestRawTilt) },
                                accentColor = CharcoalElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pause_calibrate_tilt_button")
                            ) {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = RacingAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("CALIBRATE TILT CENTER", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        RacingPrimaryButton(
                            onClick = { raceRunKey += 1 },
                            accentColor = CharcoalElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restart_pause_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = TextPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("RESTART", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onExitToMenu() }
                                .testTag("quit_to_menu_button"),
                            color = CharcoalBg,
                            border = BorderStroke(1.dp, CharcoalBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("MAIN MENU", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Run Ended Summary Modal (Landscape & Portrait safe with pinned always-visible action buttons)
        crashSummary?.let { summary ->
            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + scaleIn(initialScale = 0.94f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CharcoalBg.copy(alpha = 0.86f))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = if (isLandscape) 24.dp else 16.dp,
                            vertical = if (isLandscape) 8.dp else 18.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalGlass,
                        border = BorderStroke(1.dp, CharcoalGlassBorder),
                        shadowElevation = 18.dp,
                        modifier = Modifier
                            .widthIn(max = if (isLandscape) 640.dp else 440.dp)
                            .heightIn(max = screenMaxHeight - if (isLandscape) 16.dp else 36.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Scrollable Telemetry & Rewards Body
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        horizontal = if (isLandscape) 20.dp else 18.dp,
                                        vertical = if (isLandscape) 12.dp else 18.dp
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "RUN ENDED",
                                            fontFamily = Exo2ItalicFontFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = if (isLandscape) 22.sp else 26.sp,
                                            letterSpacing = (-0.4).sp,
                                            color = DangerRed
                                        )
                                        Text(
                                            text = trackSpec.name.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    if (summary.isNewBest) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = CoinAmber.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, CoinAmber.copy(alpha = 0.65f))
                                        ) {
                                            Text(
                                                text = "NEW PERSONAL BEST",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = CoinAmber,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

                                // Prominent Large Score Block
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = CharcoalBg,
                                    border = BorderStroke(1.dp, CharcoalBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(
                                            horizontal = 14.dp,
                                            vertical = if (isLandscape) 8.dp else 14.dp
                                        ),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "FINAL SCORE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = "${summary.score}",
                                            fontFamily = Exo2ItalicFontFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = if (isLandscape) 34.sp else 42.sp,
                                            lineHeight = if (isLandscape) 38.sp else 46.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 10.dp))

                                // Clean Stats Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryStatBox(
                                        label = "DISTANCE",
                                        value = "${summary.distanceMeters} m",
                                        accent = TextPrimary,
                                        compact = isLandscape,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryStatBox(
                                        label = "TOP SPEED",
                                        value = "${summary.topSpeedKmh} km/h",
                                        accent = RacingAccent,
                                        compact = isLandscape,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryStatBox(
                                        label = "NEAR MISS",
                                        value = "${summary.nearMisses}",
                                        accent = PositiveGreen,
                                        compact = isLandscape,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 10.dp))

                                // Rewards Banner with Custom Gold Coin & Faceted Gem Icons
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = PanelWhite
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = if (isLandscape) 8.dp else 12.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            GoldCoinIcon(modifier = Modifier.size(24.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "+${summary.coinsEarned} Coins",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = TextOnWhite
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            FacetedGemIcon(modifier = Modifier.size(24.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "+${summary.gemsEarned} Gems",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = TextOnWhite
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = CharcoalBorder, thickness = 1.dp)

                            // Pinned Always-Visible Action Buttons Footer
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CharcoalCard)
                                    .padding(
                                        horizontal = if (isLandscape) 20.dp else 18.dp,
                                        vertical = if (isLandscape) 10.dp else 14.dp
                                    ),
                                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
                            ) {
                                if (engine.revivesUsed < 2) {
                                    val reviveCost = if (engine.revivesUsed == 0) 15 else 30
                                    val canAffordRevive = uiState.gems >= reviveCost
                                    RacingPrimaryButton(
                                        onClick = {
                                            onReviveWithGems(reviveCost) { approved ->
                                                if (approved) {
                                                    crashSummary = null
                                                    engine.revive()
                                                    soundEngine.startEngine()
                                                }
                                            }
                                        },
                                        enabled = canAffordRevive,
                                        accentColor = GemSky,
                                        height = if (isLandscape) 44.dp else 48.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("revive_gems_button")
                                    ) {
                                        FacetedGemIcon(
                                            modifier = Modifier.size(18.dp),
                                            animateSparkle = canAffordRevive
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (canAffordRevive) "REVIVE • $reviveCost GEMS" else "NEED $reviveCost GEMS TO REVIVE",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (canAffordRevive) TextOnWhite else TextSecondary
                                        )
                                    }
                                }

                                if (isLandscape) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onExitToMenu() }
                                                .testTag("crash_menu_button"),
                                            color = CharcoalBg,
                                            border = BorderStroke(1.dp, CharcoalBorder),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "MAIN MENU",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = TextPrimary
                                                )
                                            }
                                        }
                                        RacingPrimaryButton(
                                            onClick = { raceRunKey += 1 },
                                            height = 48.dp,
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("race_again_button")
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = PanelWhite)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("RACE AGAIN", style = MaterialTheme.typography.labelLarge, color = PanelWhite)
                                        }
                                    }
                                } else {
                                    RacingPrimaryButton(
                                        onClick = { raceRunKey += 1 },
                                        height = 52.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("race_again_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = PanelWhite)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("RACE AGAIN", style = MaterialTheme.typography.labelLarge, color = PanelWhite)
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onExitToMenu() }
                                            .testTag("crash_menu_button"),
                                        color = CharcoalBg,
                                        border = BorderStroke(1.dp, CharcoalBorder),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "MAIN MENU",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Branded KING DRIFT Race Loading Overlay
        AnimatedVisibility(
            visible = isLoadingRace,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(260))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalBg)
                    .testTag("race_loading_screen"),
                contentAlignment = Alignment.Center
            ) {
                FullBleedPhotoBackdrop(
                    topScrimAlpha = 0.72f,
                    midScrimAlpha = 0.62f,
                    bottomScrimAlpha = 0.92f
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    KingDriftLogo(compact = false)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "${trackSpec.name.uppercase()} • ${carSpec.name.uppercase()}",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(CharcoalCard)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(raceLoadProgress.value.coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(RacingAccent, RacingAccentLight)
                                    )
                                )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "PREPARING GRID...",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun NitroCompactBar(
    nitroCharge: Float,
    isNitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "N2O",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextSecondary
            )
            Text(
                text = "${(nitroCharge * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (isNitroActive) RacingAccent else TextPrimary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(CharcoalElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(nitroCharge.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(RacingAccent)
            )
        }
    }
}

@Composable
private fun NitroPedalButton(
    nitroCharge: Float,
    isNitroActive: Boolean,
    isCrashed: Boolean,
    onClick: () -> Unit,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp
) {
    val nitroReady = nitroCharge >= 0.30f && !isNitroActive && !isCrashed
    RacingPrimaryButton(
        onClick = onClick,
        enabled = nitroReady,
        accentColor = RacingAccent,
        height = height,
        modifier = Modifier
            .width(width)
            .alpha(if (isNitroActive || nitroReady) 0.82f else 0.64f)
            .testTag("nitro_button")
    ) {
        NitroLineIcon(
            tint = if (nitroReady || isNitroActive) PanelWhite else TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = if (isNitroActive) "ON" else "N2O",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            ),
            color = if (nitroReady || isNitroActive) PanelWhite else TextSecondary
        )
    }
}

@Composable
private fun AnalogGaugeDial(
    valueNorm: Float,
    centerValue: String,
    unitLabel: String,
    redlineStart: Float,
    valueFontSize: androidx.compose.ui.unit.TextUnit = 15.sp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.45f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val startAngle = 135f
            val sweepTotal = 270f

            drawCircle(
                color = CharcoalCard.copy(alpha = 0.78f),
                radius = r,
                center = center
            )
            drawArc(
                color = CharcoalBorder,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = RacingAccent.copy(alpha = 0.88f),
                startAngle = startAngle + sweepTotal * redlineStart,
                sweepAngle = sweepTotal * (1f - redlineStart),
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )

            val tickCount = 10
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount
                val deg = startAngle + sweepTotal * frac
                val rad = deg * (PI / 180.0)
                val inner = r * 0.72f
                val outer = r * 0.90f
                val tickColor = if (frac >= redlineStart) RacingAccent else Color.White.copy(alpha = 0.65f)
                drawLine(
                    color = tickColor,
                    start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                    end = Offset(center.x + (cos(rad) * outer).toFloat(), center.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = 1.5.dp.toPx()
                )
            }

            val needleDeg = startAngle + sweepTotal * valueNorm.coerceIn(0f, 1f)
            val needleRad = needleDeg * (PI / 180.0)
            drawLine(
                color = RacingAccent,
                start = center,
                end = Offset(
                    center.x + (cos(needleRad) * (r * 0.82f)).toFloat(),
                    center.y + (sin(needleRad) * (r * 0.82f)).toFloat()
                ),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = PanelWhite,
                radius = 3.2.dp.toPx(),
                center = center
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = centerValue,
                fontFamily = Exo2ItalicFontFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.ExtraBold,
                fontSize = valueFontSize,
                lineHeight = valueFontSize,
                color = TextPrimary
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    accent: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CharcoalBg,
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(
            modifier = Modifier.padding(
                vertical = if (compact) 7.dp else 10.dp,
                horizontal = 6.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 10.sp else 11.sp),
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = if (compact) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                },
                color = accent,
                textAlign = TextAlign.Center
            )
        }
    }
}
