package com.example.ui.race

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.CarCustomization
import com.example.model.CarBodyStyle
import com.example.model.CarPaintColor
import com.example.model.CarProgress
import com.example.model.CarSpec
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.TrackSpec
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.GemSky
import com.example.ui.theme.RacingAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

enum class TrafficKind(
    val baseSpeedRatio: Float,
    val widthScale: Float,
    val heightScale: Float,
    val bodyColor: Color,
    val shadowColor: Color,
    val highlightColor: Color
) {
    SEDAN(0.44f, 0.93f, 0.92f, Color(0xFF36455E), Color(0xFF1E2738), Color(0xFF8CA2C4)),
    TAXI(0.47f, 0.94f, 0.94f, Color(0xFFEAB308), Color(0xFFA16207), Color(0xFFFEF08A)),
    COUPE(0.56f, 0.98f, 0.90f, Color(0xFF881337), Color(0xFF4C0519), Color(0xFFFDA4AF)),
    TRUCK(0.34f, 1.14f, 1.36f, Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFFFFFFFF)),
    SUV(0.50f, 1.04f, 1.08f, Color(0xFF374151), Color(0xFF1F2937), Color(0xFF9CA3AF)),
    VAN(0.40f, 1.06f, 1.18f, Color(0xFFCBD5E1), Color(0xFF475569), Color(0xFFF8FAFC))
}

private data class TrafficPaintVariant(
    val base: Color,
    val shadow: Color,
    val highlight: Color
)

private val trafficPaintPalette = listOf(
    TrafficPaintVariant(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF94A3B8)), // Slate Metallic
    TrafficPaintVariant(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFFFFFFF)), // Pearl White
    TrafficPaintVariant(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFFFCA5A5)), // Burgundy Red
    TrafficPaintVariant(Color(0xFF1E3A8A), Color(0xFF172554), Color(0xFF93C5FD)), // Deep Navy
    TrafficPaintVariant(Color(0xFF1F2937), Color(0xFF0B0F17), Color(0xFF6B7280)), // Obsidian Charcoal
    TrafficPaintVariant(Color(0xFF3F6212), Color(0xFF1A2E05), Color(0xFFA3E635)), // Olive Green
    TrafficPaintVariant(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFFF1F5F9))  // Liquid Silver
)

enum class PickupKind {
    COIN, GEM, NITRO_CELL
}

enum class ParticleKind {
    SMOKE, DUST, SPARK, NITRO_FLAME, CRASH_SMOKE, WATER_SPRAY
}

data class TrafficVehicle(
    val id: Int,
    var lane: Int,
    var z: Float,
    val kind: TrafficKind,
    var nearMissAwarded: Boolean = false,
    val bodyColor: Color = kind.bodyColor,
    val shadowColor: Color = kind.shadowColor,
    val highlightColor: Color = kind.highlightColor,
    var wheelAngleRad: Float = 0f
)

data class RoadPickup(
    val id: Int,
    val lane: Int,
    var z: Float,
    val kind: PickupKind,
    val spinPhase: Float = Random.nextFloat() * 6.28f
)

data class SkidMark(
    var xNorm: Float = 0f,
    var z: Float = 0f,
    var alpha: Float = 0f
)

data class Particle(
    var xNorm: Float = 0f,
    var yNorm: Float = 0f,
    var zWorld: Float = 0f,
    var xWorld: Float = 0f,
    var heightWorld: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var sizeDp: Float = 4f,
    var color: Color = Color.White,
    var kind: ParticleKind = ParticleKind.SMOKE
)

data class DebrisPiece(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var rotX: Float = 0f,
    var rotY: Float = 0f,
    var rotZ: Float = 0f,
    var vRotX: Float = 0f,
    var vRotY: Float = 0f,
    var scale: Float = 1f,
    var color: Color = Color.DarkGray
)

data class FloatingCallout(
    val id: Int,
    val text: String,
    val color: Color,
    var life: Float,
    val xNorm: Float,
    var yNorm: Float
)

data class RaceSummary(
    val score: Int,
    val distanceMeters: Int,
    val coinsEarned: Int,
    val gemsEarned: Int,
    val nearMisses: Int,
    val topSpeedKmh: Int,
    val isNewBest: Boolean
)

/**
 * Lock-free pooled render snapshot consumed by the OpenGL ES 3.0 GLThread at 60 FPS
 * without touching Compose snapshot state or allocating per-frame memory.
 */
class RaceRenderSnapshot {
    var carBodyStyle: CarBodyStyle = CarBodyStyle.HATCH
    var paintColor: CarPaintColor = CarPaintColor.WHITE
    var rimStyle: RimStyle = RimStyle.SILVER_5
    var spoilerStyle: SpoilerStyle = SpoilerStyle.STOCK
    var trackId: com.example.model.TrackId = com.example.model.TrackId.COASTAL_HIGHWAY
    var rainActive: Boolean = false

    var playerX: Float = 0f
    var cameraLagX: Float = 0f
    var cameraFovDeg: Float = 58f
    var carTiltDeg: Float = 0f
    var carPitchDeg: Float = 0f
    var carYawDeg: Float = 0f
    var suspensionBounceY: Float = 0f
    var frontWheelSteerDeg: Float = 0f
    var wheelSpinAngleRad: Float = 0f

    var speedKmh: Float = 95f
    var rpmNorm: Float = 0.35f
    var currentGear: Int = 2
    var nitroZoom: Float = 0f
    var isNitroActive: Boolean = false
    var isBraking: Boolean = false
    var isDrifting: Boolean = false
    var isOnCurb: Boolean = false
    var isCrashed: Boolean = false
    var invulnerableTimer: Float = 0f
    var screenShake: Float = 0f
    var elapsedSeconds: Float = 0f
    var distanceMeters: Float = 0f
    var roadScroll: Float = 0f
    var sceneryScroll: Float = 0f
    var bridgeScroll: Float = 0f
    var steerInput: Float = 0f
    var timeScale: Float = 1f

    // Pre-allocated fixed pools for GLThread rendering
    val maxTraffic = 28
    val trafficCount: Int get() = _trafficCount
    var _trafficCount = 0
    val trafficX = FloatArray(maxTraffic)
    val trafficZ = FloatArray(maxTraffic)
    val trafficKind = IntArray(maxTraffic)
    val trafficColor = IntArray(maxTraffic)
    val trafficWheelAngle = FloatArray(maxTraffic)

    val maxPickups = 28
    var pickupCount = 0
    val pickupX = FloatArray(maxPickups)
    val pickupZ = FloatArray(maxPickups)
    val pickupKind = IntArray(maxPickups)
    val pickupSpin = FloatArray(maxPickups)

    val maxSkids = 120
    var skidCount = 0
    val skidX = FloatArray(maxSkids)
    val skidZ = FloatArray(maxSkids)
    val skidAlpha = FloatArray(maxSkids)

    val maxParticles = 160
    var particleCount = 0
    val particleX = FloatArray(maxParticles)
    val particleY = FloatArray(maxParticles)
    val particleZ = FloatArray(maxParticles)
    val particleSize = FloatArray(maxParticles)
    val particleAlpha = FloatArray(maxParticles)
    val particleColor = IntArray(maxParticles)
    val particleKind = IntArray(maxParticles)

    val maxDebris = 32
    var debrisCount = 0
    val debrisX = FloatArray(maxDebris)
    val debrisY = FloatArray(maxDebris)
    val debrisZ = FloatArray(maxDebris)
    val debrisRotX = FloatArray(maxDebris)
    val debrisRotY = FloatArray(maxDebris)
    val debrisRotZ = FloatArray(maxDebris)
    val debrisScale = FloatArray(maxDebris)
    val debrisColor = IntArray(maxDebris)
}

class RaceEngine(
    val carSpec: CarSpec,
    val carProgress: CarProgress,
    val carCustomization: CarCustomization,
    val trackSpec: TrackSpec,
    val rainActive: Boolean,
    val autoGasEnabled: Boolean,
    val steeringSensitivity: Float,
    private val previousBestScore: Int,
    private val onCoinPickup: () -> Unit,
    private val onGemPickup: () -> Unit,
    private val onNitroStart: () -> Unit,
    private val onNearMiss: () -> Unit,
    private val onCurbHit: () -> Unit,
    private val onCrash: (RaceSummary) -> Unit
) {
    // Continuous analog lateral road position (-1.0f left edge .. +1.0f right edge)
    var playerX by mutableFloatStateOf(-0.25f)
        private set
    private var lateralVelocity = 0f

    // Analog inputs (-1f..1f) and pedals
    var steerInput by mutableFloatStateOf(0f)
    var isGasPressed by mutableStateOf(false)
    var isBrakePressed by mutableStateOf(false)

    // Visual vehicle dynamics (body roll, pitch, drift yaw, suspension, wheel spin/steer)
    var carTiltDeg by mutableFloatStateOf(0f)
        private set
    var carPitchDeg by mutableFloatStateOf(0f)
        private set
    var carYawDeg by mutableFloatStateOf(0f)
        private set
    var suspensionBounceY by mutableFloatStateOf(0f)
        private set
    private var suspensionVelocity = 0f
    var frontWheelSteerDeg by mutableFloatStateOf(0f)
        private set
    var wheelSpinAngleRad by mutableFloatStateOf(0f)
        private set

    // Dynamic chase camera state
    var cameraLagX by mutableFloatStateOf(-0.25f)
        private set
    var cameraFovDeg by mutableFloatStateOf(58f)
        private set

    var isDrifting by mutableStateOf(false)
        private set
    var isOnCurb by mutableStateOf(false)
        private set

    var speedKmh by mutableFloatStateOf(95f)
        private set
    var rpmNorm by mutableFloatStateOf(0.35f)
        private set
    var currentGear by mutableIntStateOf(2)
        private set

    var nitroCharge by mutableFloatStateOf(0.55f)
        private set
    var isNitroActive by mutableStateOf(false)
        private set
    private var nitroTimer = 0f

    var score by mutableIntStateOf(0)
        private set
    var distanceMeters by mutableFloatStateOf(0f)
        private set
    var runCoins by mutableIntStateOf(0)
        private set
    var runGems by mutableIntStateOf(0)
        private set
    var nearMissCount by mutableIntStateOf(0)
        private set
    var topSpeedReachedKmh by mutableIntStateOf(95)
        private set

    var roadScroll by mutableFloatStateOf(0f)
        private set
    var sceneryScroll by mutableFloatStateOf(0f)
        private set
    var bridgeScroll by mutableFloatStateOf(0f)
        private set
    var screenShake by mutableFloatStateOf(0f)
        private set
    var nitroZoom by mutableFloatStateOf(0f)
        private set
    var elapsedSeconds by mutableFloatStateOf(0f)
        private set
    var timeScale by mutableFloatStateOf(1f)
        private set

    var isCrashed by mutableStateOf(false)
        private set
    var crashShowModal by mutableStateOf(false)
        private set
    var invulnerableTimer by mutableFloatStateOf(0f)
        private set
    var revivesUsed by mutableIntStateOf(0)
        private set
    private var crashDelayTimer = 0f

    val traffic = mutableStateListOf<TrafficVehicle>()
    val pickups = mutableStateListOf<RoadPickup>()
    val skidMarks = mutableStateListOf<SkidMark>()
    val particles = mutableStateListOf<Particle>()
    val callouts = mutableStateListOf<FloatingCallout>()

    // Pre-allocated object pools to avoid GC spikes during 60 FPS racing
    private val particlePool = ArrayDeque<Particle>(160)
    private val skidPool = ArrayDeque<SkidMark>(120)
    private val debrisList = Array(32) { DebrisPiece() }

    private val snapshotLock = Any()
    private val renderSnapshot = RaceRenderSnapshot()

    private var nextId = 1
    private var trafficSpawnTimer = 0.7f
    private var pickupSpawnTimer = 0.5f
    private var particleEmitTimer = 0f
    private var skidEmitTimer = 0f
    private var lastMilestoneGemKm = 0

    // Car-specific physics derived from mass, grip, agility & upgrades
    private val maxNormalSpeedKmh = carSpec.effectiveSpeedKmh(carProgress.engineLevel).toFloat()
    private val massInertiaFactor = (1420f / carSpec.massKg.toFloat()).coerceIn(0.75f, 1.25f)
    private val effectiveGrip = (carSpec.gripRating + carProgress.tiresLevel * 0.045f).coerceIn(0.6f, 1.2f)
    private val effectiveAgility = (carSpec.turnAgility + carProgress.handlingLevel * 0.055f).coerceIn(0.65f, 1.3f)
    private val nitroDurationSec = 3.2f + carProgress.nitroLevel * 0.45f
    private val nitroBonusKmh = 75f + carProgress.nitroLevel * 12f
    private val nitroRechargeRate = 0.065f + carProgress.nitroLevel * 0.012f
    private val nearMissCoinBonus = 15 + carProgress.tiresLevel * 4
    private val magnetMargin = 0.14f + carProgress.tiresLevel * 0.015f

    companion object {
        const val LANE_COUNT = 4
        const val PLAYER_Z = 0.855f
        const val CURB_THRESHOLD = 0.86f
        const val GUARDRAIL_LIMIT = 0.94f
        const val ROAD_WORLD_HALF_WIDTH = 7.4f
        const val VIEW_DISTANCE_M = 185f

        /**
         * Continuous smooth horizontal S-curve centerline at [aheadMeters] in front of the player
         * given current [baseDistanceM]. Guaranteed C1-continuous at aheadMeters = 0 (offset=0, slope=0)
         * so the car faces tangent to the lane while the highway ahead gently curves left and right.
         */
        fun roadCurveOffsetX(baseDistanceM: Float, aheadMeters: Float): Float {
            fun rawX(d: Float): Float =
                sin(d * 0.0078f) * 8.5f + sin(d * 0.0034f + 1.05f) * 5.2f

            fun rawSlopeX(d: Float): Float =
                cos(d * 0.0078f) * (8.5f * 0.0078f) + cos(d * 0.0034f + 1.05f) * (5.2f * 0.0034f)

            val x0 = rawX(baseDistanceM)
            val s0 = rawSlopeX(baseDistanceM)
            return rawX(baseDistanceM + aheadMeters) - x0 - s0 * aheadMeters
        }

        /**
         * Smooth rolling hill vertical profile at [aheadMeters] ahead of the player.
         * Starts tangent at 0 under the car and gently rises/dips ahead over crests and valleys.
         */
        fun roadHillOffsetY(baseDistanceM: Float, aheadMeters: Float): Float {
            fun rawY(d: Float): Float =
                sin(d * 0.0105f) * 2.8f + cos(d * 0.0046f) * 1.9f

            fun rawSlopeY(d: Float): Float =
                cos(d * 0.0105f) * (2.8f * 0.0105f) - sin(d * 0.0046f) * (1.9f * 0.0046f)

            val y0 = rawY(baseDistanceM)
            val s0 = rawSlopeY(baseDistanceM)
            return (rawY(baseDistanceM + aheadMeters) - y0 - s0 * aheadMeters).coerceIn(-4.2f, 6.2f)
        }
    }

    init {
        syncSnapshot()
    }

    fun activateNitro() {
        if (isCrashed || isNitroActive) return
        if (nitroCharge >= 0.30f) {
            isNitroActive = true
            nitroTimer = nitroDurationSec * nitroCharge.coerceIn(0.45f, 1f)
            suspensionVelocity += 0.35f
            onNitroStart()
            addCallout("BOOST ENGAGED", RacingAccent, 0.5f, 0.56f)
        }
    }

    fun revive() {
        if (!isCrashed) return
        isCrashed = false
        crashShowModal = false
        crashDelayTimer = 0f
        timeScale = 1f
        isNitroActive = false
        isBrakePressed = false
        steerInput = 0f
        lateralVelocity = 0f
        invulnerableTimer = 2.4f
        revivesUsed += 1
        speedKmh = maxOf(speedKmh * 0.65f, 115f)
        traffic.removeAll { it.z > 0.30f }
        for (d in debrisList) d.active = false
        addCallout("REVIVED • SHIELD ACTIVE", GemSky, 0.5f, 0.45f)
        syncSnapshot()
    }

    fun step(dtRaw: Float) {
        val realDt = dtRaw.coerceIn(0.001f, 0.05f)
        elapsedSeconds += realDt

        if (invulnerableTimer > 0f) {
            invulnerableTimer = (invulnerableTimer - realDt).coerceAtLeast(0f)
        }

        val simDt = realDt * timeScale
        updateParticles(simDt)
        updateDebris(simDt)
        updateCallouts(realDt)

        if (screenShake > 0f) {
            screenShake = (screenShake - realDt * 2.4f).coerceAtLeast(0f)
        }

        if (isCrashed) {
            rpmNorm = (rpmNorm - realDt * 2f).coerceAtLeast(0f)
            // Dramatic slow-motion impact easing
            timeScale = (0.22f + (crashDelayTimer / 0.85f) * 0.35f).coerceIn(0.22f, 0.58f)
            if (!crashShowModal) {
                crashDelayTimer += realDt
                if (crashDelayTimer >= 0.85f) {
                    crashShowModal = true
                    timeScale = 1f
                    onCrash(buildSummary())
                }
            }
            syncSnapshot()
            return
        }
        timeScale = 1f

        // 1. Longitudinal Speed (Gas pedal / Auto Gas / Brake / Coasting + Progression)
        val progressionRatio = (elapsedSeconds / 75f).coerceIn(0f, 1f)
        val ceilingKmh = (maxNormalSpeedKmh * (0.72f + 0.28f * progressionRatio) +
            (elapsedSeconds - 75f).coerceAtLeast(0f) * 0.7f).coerceAtMost(maxNormalSpeedKmh + 55f)
        val throttleActive = (isGasPressed || autoGasEnabled || isNitroActive) && !isBrakePressed

        when {
            isBrakePressed -> {
                speedKmh = (speedKmh - 210f * realDt).coerceAtLeast(45f)
            }
            throttleActive -> {
                val targetSpeed = ceilingKmh + if (isNitroActive) nitroBonusKmh else 0f
                val accelGain = (if (isNitroActive) 4.8f else 1.45f) * massInertiaFactor
                speedKmh += (targetSpeed - speedKmh) * (accelGain * realDt).coerceAtMost(1f)
            }
            else -> {
                speedKmh = (speedKmh - 32f * realDt).coerceAtLeast(52f)
            }
        }
        if (isOnCurb && speedKmh > 90f) {
            speedKmh = (speedKmh - 22f * realDt).coerceAtLeast(90f)
        }
        if (speedKmh.toInt() > topSpeedReachedKmh) {
            topSpeedReachedKmh = speedKmh.toInt()
        }

        // Wheel spin accumulation (radius ~0.34m)
        val metersDelta = (speedKmh / 3.6f) * realDt
        wheelSpinAngleRad = (wheelSpinAngleRad + metersDelta / 0.34f) % (PI.toFloat() * 2f)

        // 2. Realistic 6-speed gearbox & RPM simulation
        val gearSpan = 58f
        val gearFloat = (speedKmh / gearSpan).coerceIn(0.5f, 5.95f)
        currentGear = gearFloat.toInt().coerceIn(1, 6)
        val gearFraction = gearFloat - gearFloat.toInt()
        val targetRpm = when {
            isBrakePressed -> (0.28f + gearFraction * 0.3f)
            throttleActive -> (0.45f + gearFraction * 0.50f + if (isNitroActive) 0.1f else 0f)
            else -> (0.30f + gearFraction * 0.28f)
        }.coerceIn(0.22f, 0.98f)
        rpmNorm += (targetRpm - rpmNorm) * (10f * realDt).coerceAtMost(1f)

        // 3. Nitro state & recharge
        if (isNitroActive) {
            nitroTimer -= realDt
            nitroCharge = (nitroCharge - realDt / nitroDurationSec).coerceAtLeast(0f)
            nitroZoom = (nitroZoom + realDt * 4f).coerceAtMost(1f)
            if (screenShake < 0.07f) screenShake = 0.07f
            if (nitroTimer <= 0f || nitroCharge <= 0f) {
                isNitroActive = false
            }
        } else {
            nitroCharge = (nitroCharge + nitroRechargeRate * realDt).coerceAtMost(1f)
            nitroZoom = (nitroZoom - realDt * 3f).coerceAtLeast(0f)
        }

        // 4. Smooth Analog Steering, Weight Transfer, Pitch, Suspension & High-Speed Drift Physics
        val clampedSteer = (steerInput * steeringSensitivity).coerceIn(-1.25f, 1.25f)
        val speedTurnFactor = (speedKmh / 180f).coerceIn(0.45f, 1.35f)
        val targetLateralVel = clampedSteer * 1.65f * effectiveAgility * speedTurnFactor
        val responseRate = (5.8f * massInertiaFactor * effectiveGrip).coerceIn(3.5f, 10.5f)
        lateralVelocity += (targetLateralVel - lateralVelocity) * (responseRate * realDt).coerceAtMost(1f)

        playerX += lateralVelocity * realDt

        // Front wheels turn with steering input
        val targetWheelSteer = (clampedSteer * 24f).coerceIn(-28f, 28f)
        frontWheelSteerDeg += (targetWheelSteer - frontWheelSteerDeg) * (14f * realDt).coerceAtMost(1f)

        // Subtle longitudinal nose dive on brake / squat on nitro & throttle
        val targetPitch = when {
            isBrakePressed -> -2.8f
            isNitroActive -> 2.4f
            throttleActive -> 1.1f
            else -> -0.3f
        }
        carPitchDeg += (targetPitch - carPitchDeg) * (9f * realDt).coerceAtMost(1f)

        // Curb hit check & guardrail bounce
        val hittingCurb = abs(playerX) >= CURB_THRESHOLD
        isOnCurb = hittingCurb
        if (hittingCurb) {
            onCurbHit()
            if (screenShake < 0.11f) screenShake = 0.11f
            // Rumble suspension impulse on curb strips
            suspensionVelocity += (sin(distanceMeters * 2.4f) * 1.1f) * realDt * 18f
            if (abs(playerX) > GUARDRAIL_LIMIT) {
                playerX = sign(playerX) * GUARDRAIL_LIMIT
                lateralVelocity *= -0.25f
            }
        } else if (speedKmh > 190f) {
            // Subtle high-speed camera micro-shake + road micro-bump suspension response
            if (screenShake < 0.025f) {
                screenShake = ((speedKmh - 190f) / 220f).coerceIn(0f, 0.035f)
            }
            suspensionVelocity += sin(distanceMeters * 0.45f) * 0.09f * realDt * 12f
        }

        // Damped spring suspension bounce
        val springForce = -110f * suspensionBounceY - 11.5f * suspensionVelocity
        suspensionVelocity += springForce * realDt
        suspensionBounceY = (suspensionBounceY + suspensionVelocity * realDt).coerceIn(-0.08f, 0.08f)

        // Drifting occurs when turning hard at high speed exceeding tire grip
        val lateralDemand = abs(lateralVelocity) * (speedKmh / 160f)
        val gripLimit = 1.15f * effectiveGrip * if (rainActive) 0.85f else 1.0f
        isDrifting = speedKmh > 155f && lateralDemand > gripLimit && abs(clampedSteer) > 0.35f

        val driftBonusAngle = if (isDrifting) sign(lateralVelocity) * 9.5f else 0f
        val targetTilt = (lateralVelocity * 11f + driftBonusAngle).coerceIn(-22f, 22f)
        carTiltDeg += (targetTilt - carTiltDeg) * (10f * realDt).coerceAtMost(1f)

        val targetYaw = (lateralVelocity * 4.5f + if (isDrifting) sign(lateralVelocity) * 7.5f else 0f).coerceIn(-14f, 14f)
        carYawDeg += (targetYaw - carYawDeg) * (9f * realDt).coerceAtMost(1f)

        // Dynamic Chase Camera smooth lag & speed-reactive FOV
        cameraLagX += (playerX - cameraLagX) * (6.2f * realDt).coerceAtMost(1f)
        val speedFovBoost = ((speedKmh - 70f) / 260f).coerceIn(0f, 1f) * 14f
        val targetFov = 58f + speedFovBoost + nitroZoom * 9.5f
        cameraFovDeg += (targetFov - cameraFovDeg) * (6.5f * realDt).coerceAtMost(1f)

        // 5. World Scroll, Skid Marks & Distance
        val worldSpeed = speedKmh / 165f
        roadScroll = (roadScroll + worldSpeed * realDt * 2.2f) % 1f
        sceneryScroll = (sceneryScroll + worldSpeed * realDt * 1.15f) % 1f
        bridgeScroll = (bridgeScroll + worldSpeed * realDt * 0.24f) % 1f

        val skidIter = skidMarks.iterator()
        while (skidIter.hasNext()) {
            val s = skidIter.next()
            s.z += worldSpeed * realDt * 0.58f
            if (s.z > 1.08f) {
                skidIter.remove()
                recycleSkid(s)
            }
        }
        if (isDrifting) {
            skidEmitTimer += realDt
            if (skidEmitTimer >= 0.025f) {
                skidEmitTimer = 0f
                skidMarks.add(acquireSkid(playerX - 0.09f, PLAYER_Z + 0.01f, 0.62f))
                skidMarks.add(acquireSkid(playerX + 0.09f, PLAYER_Z + 0.01f, 0.62f))
            }
        }

        distanceMeters += metersDelta
        val scoreMult = trackSpec.rewardMultiplier * (if (isNitroActive) 2.0f else 1.0f)
        score += (metersDelta * 2.2f * scoreMult).toInt().coerceAtLeast(1)

        val currentKm = (distanceMeters / 1000f).toInt()
        if (currentKm > lastMilestoneGemKm) {
            lastMilestoneGemKm = currentKm
            runGems += 2
            onGemPickup()
            addCallout("${currentKm}KM BONUS +2 GEMS", GemSky, 0.5f, 0.40f)
        }

        // 6. Emit realistic drift smoke, curb dust & sparks, rain spray & nitro exhaust
        particleEmitTimer += realDt
        val emitInterval = if (isNitroActive || isDrifting || isOnCurb) 0.022f else 0.06f
        if (particleEmitTimer >= emitInterval) {
            particleEmitTimer = 0f
            emitCarParticles()
        }

        // 7. Traffic & Pickups
        trafficSpawnTimer -= realDt
        if (trafficSpawnTimer <= 0f) {
            spawnTrafficWave()
            val difficultyFactor = (1f - progressionRatio * 0.46f).coerceAtLeast(0.48f)
            trafficSpawnTimer = (0.95f * difficultyFactor / trackSpec.trafficDensityFactor) +
                Random.nextFloat() * 0.35f
        }

        pickupSpawnTimer -= realDt
        if (pickupSpawnTimer <= 0f) {
            spawnPickup()
            pickupSpawnTimer = 0.55f + Random.nextFloat() * 0.45f
        }

        val trafficToRemove = mutableListOf<TrafficVehicle>()
        for (car in traffic) {
            val relativeAdvance = (worldSpeed - car.kind.baseSpeedRatio * 0.85f).coerceAtLeast(0.26f)
            car.z += relativeAdvance * realDt * 0.55f
            car.wheelAngleRad = (car.wheelAngleRad + (car.kind.baseSpeedRatio * 24f) * realDt) % (PI.toFloat() * 2f)

            if (car.z > 1.18f) {
                trafficToRemove.add(car)
                continue
            }

            val trafficX = laneToX(car.lane)
            val zDist = abs(car.z - PLAYER_Z)
            val xDist = abs(trafficX - playerX)
            val hitHalfWidth = 0.23f * car.kind.widthScale

            if (invulnerableTimer <= 0f && zDist < 0.066f && xDist < hitHalfWidth) {
                triggerCrash()
                syncSnapshot()
                return
            }

            if (!car.nearMissAwarded && car.z > PLAYER_Z + 0.04f && xDist in hitHalfWidth..(hitHalfWidth + 0.24f)) {
                car.nearMissAwarded = true
                nearMissCount += 1
                val bonusCoins = (nearMissCoinBonus * trackSpec.rewardMultiplier).toInt()
                runCoins += bonusCoins
                score += (150 * trackSpec.rewardMultiplier).toInt()
                nitroCharge = (nitroCharge + 0.14f).coerceAtMost(1f)
                onNearMiss()
                addCallout("NEAR MISS +$bonusCoins", CoinAmber, 0.5f, 0.52f)
            }
        }
        traffic.removeAll(trafficToRemove)

        val pickupsToRemove = mutableListOf<RoadPickup>()
        for (item in pickups) {
            item.z += worldSpeed * realDt * 0.58f
            if (item.z > 1.15f) {
                pickupsToRemove.add(item)
                continue
            }
            val itemX = laneToX(item.lane)
            val zDist = abs(item.z - PLAYER_Z)
            val xDist = abs(itemX - playerX)
            if (zDist < 0.085f && xDist < (0.20f + magnetMargin)) {
                pickupsToRemove.add(item)
                val xEffect = 0.5f + itemX * 0.34f
                when (item.kind) {
                    PickupKind.COIN -> {
                        val value = (10 * trackSpec.rewardMultiplier).toInt()
                        runCoins += value
                        score += 40
                        onCoinPickup()
                        emitBurst(itemX, 0.35f, 0.0f, CoinAmber, 7, ParticleKind.SPARK)
                    }
                    PickupKind.GEM -> {
                        runGems += 1
                        score += 200
                        onGemPickup()
                        emitBurst(itemX, 0.45f, 0.0f, GemSky, 10, ParticleKind.SPARK)
                        addCallout("+1 GEM", GemSky, xEffect, 0.62f)
                    }
                    PickupKind.NITRO_CELL -> {
                        nitroCharge = (nitroCharge + 0.35f).coerceAtMost(1f)
                        score += 80
                        onCoinPickup()
                        emitBurst(itemX, 0.40f, 0.0f, RacingAccent, 9, ParticleKind.SPARK)
                        addCallout("+NITRO", RacingAccent, xEffect, 0.64f)
                    }
                }
            }
        }
        pickups.removeAll(pickupsToRemove)
        syncSnapshot()
    }

    fun copyRenderSnapshot(out: RaceRenderSnapshot) {
        synchronized(snapshotLock) {
            out.carBodyStyle = renderSnapshot.carBodyStyle
            out.paintColor = renderSnapshot.paintColor
            out.rimStyle = renderSnapshot.rimStyle
            out.spoilerStyle = renderSnapshot.spoilerStyle
            out.trackId = renderSnapshot.trackId
            out.rainActive = renderSnapshot.rainActive

            out.playerX = renderSnapshot.playerX
            out.cameraLagX = renderSnapshot.cameraLagX
            out.cameraFovDeg = renderSnapshot.cameraFovDeg
            out.carTiltDeg = renderSnapshot.carTiltDeg
            out.carPitchDeg = renderSnapshot.carPitchDeg
            out.carYawDeg = renderSnapshot.carYawDeg
            out.suspensionBounceY = renderSnapshot.suspensionBounceY
            out.frontWheelSteerDeg = renderSnapshot.frontWheelSteerDeg
            out.wheelSpinAngleRad = renderSnapshot.wheelSpinAngleRad

            out.speedKmh = renderSnapshot.speedKmh
            out.rpmNorm = renderSnapshot.rpmNorm
            out.currentGear = renderSnapshot.currentGear
            out.nitroZoom = renderSnapshot.nitroZoom
            out.isNitroActive = renderSnapshot.isNitroActive
            out.isBraking = renderSnapshot.isBraking
            out.isDrifting = renderSnapshot.isDrifting
            out.isOnCurb = renderSnapshot.isOnCurb
            out.isCrashed = renderSnapshot.isCrashed
            out.invulnerableTimer = renderSnapshot.invulnerableTimer
            out.screenShake = renderSnapshot.screenShake
            out.elapsedSeconds = renderSnapshot.elapsedSeconds
            out.distanceMeters = renderSnapshot.distanceMeters
            out.roadScroll = renderSnapshot.roadScroll
            out.sceneryScroll = renderSnapshot.sceneryScroll
            out.bridgeScroll = renderSnapshot.bridgeScroll
            out.steerInput = renderSnapshot.steerInput
            out.timeScale = renderSnapshot.timeScale

            out._trafficCount = renderSnapshot._trafficCount
            System.arraycopy(renderSnapshot.trafficX, 0, out.trafficX, 0, out._trafficCount)
            System.arraycopy(renderSnapshot.trafficZ, 0, out.trafficZ, 0, out._trafficCount)
            System.arraycopy(renderSnapshot.trafficKind, 0, out.trafficKind, 0, out._trafficCount)
            System.arraycopy(renderSnapshot.trafficColor, 0, out.trafficColor, 0, out._trafficCount)
            System.arraycopy(renderSnapshot.trafficWheelAngle, 0, out.trafficWheelAngle, 0, out._trafficCount)

            out.pickupCount = renderSnapshot.pickupCount
            System.arraycopy(renderSnapshot.pickupX, 0, out.pickupX, 0, out.pickupCount)
            System.arraycopy(renderSnapshot.pickupZ, 0, out.pickupZ, 0, out.pickupCount)
            System.arraycopy(renderSnapshot.pickupKind, 0, out.pickupKind, 0, out.pickupCount)
            System.arraycopy(renderSnapshot.pickupSpin, 0, out.pickupSpin, 0, out.pickupCount)

            out.skidCount = renderSnapshot.skidCount
            System.arraycopy(renderSnapshot.skidX, 0, out.skidX, 0, out.skidCount)
            System.arraycopy(renderSnapshot.skidZ, 0, out.skidZ, 0, out.skidCount)
            System.arraycopy(renderSnapshot.skidAlpha, 0, out.skidAlpha, 0, out.skidCount)

            out.particleCount = renderSnapshot.particleCount
            System.arraycopy(renderSnapshot.particleX, 0, out.particleX, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleY, 0, out.particleY, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleZ, 0, out.particleZ, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleSize, 0, out.particleSize, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleAlpha, 0, out.particleAlpha, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleColor, 0, out.particleColor, 0, out.particleCount)
            System.arraycopy(renderSnapshot.particleKind, 0, out.particleKind, 0, out.particleCount)

            out.debrisCount = renderSnapshot.debrisCount
            System.arraycopy(renderSnapshot.debrisX, 0, out.debrisX, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisY, 0, out.debrisY, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisZ, 0, out.debrisZ, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisRotX, 0, out.debrisRotX, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisRotY, 0, out.debrisRotY, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisRotZ, 0, out.debrisRotZ, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisScale, 0, out.debrisScale, 0, out.debrisCount)
            System.arraycopy(renderSnapshot.debrisColor, 0, out.debrisColor, 0, out.debrisCount)
        }
    }

    private fun syncSnapshot() {
        synchronized(snapshotLock) {
            renderSnapshot.carBodyStyle = carSpec.bodyStyle
            renderSnapshot.paintColor = carCustomization.paint
            renderSnapshot.rimStyle = carCustomization.rim
            renderSnapshot.spoilerStyle = carCustomization.spoiler
            renderSnapshot.trackId = trackSpec.id
            renderSnapshot.rainActive = rainActive

            renderSnapshot.playerX = playerX
            renderSnapshot.cameraLagX = cameraLagX
            renderSnapshot.cameraFovDeg = cameraFovDeg
            renderSnapshot.carTiltDeg = carTiltDeg
            renderSnapshot.carPitchDeg = carPitchDeg
            renderSnapshot.carYawDeg = carYawDeg
            renderSnapshot.suspensionBounceY = suspensionBounceY
            renderSnapshot.frontWheelSteerDeg = frontWheelSteerDeg
            renderSnapshot.wheelSpinAngleRad = wheelSpinAngleRad

            renderSnapshot.speedKmh = speedKmh
            renderSnapshot.rpmNorm = rpmNorm
            renderSnapshot.currentGear = currentGear
            renderSnapshot.nitroZoom = nitroZoom
            renderSnapshot.isNitroActive = isNitroActive
            renderSnapshot.isBraking = isBrakePressed
            renderSnapshot.isDrifting = isDrifting
            renderSnapshot.isOnCurb = isOnCurb
            renderSnapshot.isCrashed = isCrashed
            renderSnapshot.invulnerableTimer = invulnerableTimer
            renderSnapshot.screenShake = screenShake
            renderSnapshot.elapsedSeconds = elapsedSeconds
            renderSnapshot.distanceMeters = distanceMeters
            renderSnapshot.roadScroll = roadScroll
            renderSnapshot.sceneryScroll = sceneryScroll
            renderSnapshot.bridgeScroll = bridgeScroll
            renderSnapshot.steerInput = steerInput
            renderSnapshot.timeScale = timeScale

            val tc = minOf(traffic.size, renderSnapshot.maxTraffic)
            renderSnapshot._trafficCount = tc
            for (i in 0 until tc) {
                val c = traffic[i]
                renderSnapshot.trafficX[i] = laneToX(c.lane)
                renderSnapshot.trafficZ[i] = c.z
                renderSnapshot.trafficKind[i] = c.kind.ordinal
                renderSnapshot.trafficColor[i] = colorToArgb(c.bodyColor)
                renderSnapshot.trafficWheelAngle[i] = c.wheelAngleRad
            }

            val pc = minOf(pickups.size, renderSnapshot.maxPickups)
            renderSnapshot.pickupCount = pc
            for (i in 0 until pc) {
                val item = pickups[i]
                renderSnapshot.pickupX[i] = laneToX(item.lane)
                renderSnapshot.pickupZ[i] = item.z
                renderSnapshot.pickupKind[i] = item.kind.ordinal
                renderSnapshot.pickupSpin[i] = item.spinPhase
            }

            val sc = minOf(skidMarks.size, renderSnapshot.maxSkids)
            renderSnapshot.skidCount = sc
            for (i in 0 until sc) {
                val s = skidMarks[i]
                renderSnapshot.skidX[i] = s.xNorm
                renderSnapshot.skidZ[i] = s.z
                renderSnapshot.skidAlpha[i] = s.alpha
            }

            val ptc = minOf(particles.size, renderSnapshot.maxParticles)
            renderSnapshot.particleCount = ptc
            for (i in 0 until ptc) {
                val p = particles[i]
                renderSnapshot.particleX[i] = p.xWorld
                renderSnapshot.particleY[i] = p.heightWorld
                renderSnapshot.particleZ[i] = p.zWorld
                renderSnapshot.particleSize[i] = p.sizeDp
                renderSnapshot.particleAlpha[i] = (p.life / p.maxLife).coerceIn(0f, 1f)
                renderSnapshot.particleColor[i] = colorToArgb(p.color)
                renderSnapshot.particleKind[i] = p.kind.ordinal
            }

            var dc = 0
            for (d in debrisList) {
                if (!d.active) continue
                if (dc >= renderSnapshot.maxDebris) break
                renderSnapshot.debrisX[dc] = d.x
                renderSnapshot.debrisY[dc] = d.y
                renderSnapshot.debrisZ[dc] = d.z
                renderSnapshot.debrisRotX[dc] = d.rotX
                renderSnapshot.debrisRotY[dc] = d.rotY
                renderSnapshot.debrisRotZ[dc] = d.rotZ
                renderSnapshot.debrisScale[dc] = d.scale
                renderSnapshot.debrisColor[dc] = colorToArgb(d.color)
                dc++
            }
            renderSnapshot.debrisCount = dc
        }
    }

    private fun colorToArgb(color: Color): Int {
        val a = (color.alpha * 255f).toInt().coerceIn(0, 255)
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun acquireSkid(xNorm: Float, z: Float, alpha: Float): SkidMark {
        val s = skidPool.removeLastOrNull() ?: SkidMark()
        s.xNorm = xNorm
        s.z = z
        s.alpha = alpha
        return s
    }

    private fun recycleSkid(s: SkidMark) {
        if (skidPool.size < 120) skidPool.addLast(s)
    }

    private fun acquireParticle(): Particle =
        particlePool.removeLastOrNull() ?: Particle()

    private fun recycleParticle(p: Particle) {
        if (particlePool.size < 160) particlePool.addLast(p)
    }

    private fun spawnTrafficWave() {
        val occupiedNearHorizon = traffic.filter { it.z < 0.25f }.map { it.lane }.toSet()
        val availableLanes = (0 until LANE_COUNT).filter { it !in occupiedNearHorizon }
        if (availableLanes.size <= 1) return

        val spawnCount = if (availableLanes.size >= 3 && Random.nextFloat() < 0.35f) 2 else 1
        val chosenLanes = availableLanes.shuffled().take(spawnCount)
        for (lane in chosenLanes) {
            val nearCount = traffic.count { it.z < 0.28f }
            if (nearCount >= LANE_COUNT - 1) break
            val kind = TrafficKind.entries[Random.nextInt(TrafficKind.entries.size)]
            val variant = if (kind == TrafficKind.TAXI) {
                TrafficPaintVariant(kind.bodyColor, kind.shadowColor, kind.highlightColor)
            } else {
                trafficPaintPalette[Random.nextInt(trafficPaintPalette.size)]
            }
            traffic.add(
                TrafficVehicle(
                    id = nextId++,
                    lane = lane,
                    z = 0.02f + Random.nextFloat() * 0.04f,
                    kind = kind,
                    bodyColor = variant.base,
                    shadowColor = variant.shadow,
                    highlightColor = variant.highlight
                )
            )
        }
    }

    private fun spawnPickup() {
        val blockedLanes = traffic.filter { it.z < 0.22f }.map { it.lane }.toSet()
        val safeLanes = (0 until LANE_COUNT).filter { it !in blockedLanes }
        if (safeLanes.isEmpty()) return
        val lane = safeLanes.random()
        val roll = Random.nextFloat()
        val kind = when {
            roll < 0.09f -> PickupKind.GEM
            roll < 0.22f -> PickupKind.NITRO_CELL
            else -> PickupKind.COIN
        }
        pickups.add(RoadPickup(id = nextId++, lane = lane, z = 0.03f, kind = kind))
    }

    private fun emitCarParticles() {
        val xNorm = 0.5f + playerX * 0.31f
        val yNorm = 0.855f
        val playerWorldX = playerX * ROAD_WORLD_HALF_WIDTH

        if (isNitroActive) {
            repeat(3) {
                val spread = (Random.nextFloat() - 0.5f) * 0.35f
                val color = when (Random.nextInt(3)) {
                    0 -> Color(0xFFFF7A18)
                    1 -> Color(0xFFFDE047)
                    else -> Color(0xFF93C5FD)
                }
                val p = acquireParticle().apply {
                    this.xNorm = xNorm + spread * 0.05f
                    this.yNorm = yNorm
                    this.xWorld = playerWorldX + (if (it % 2 == 0) -0.45f else 0.45f) + spread * 0.2f
                    this.heightWorld = 0.28f + Random.nextFloat() * 0.10f
                    this.zWorld = -2.35f
                    this.vx = spread * 0.9f
                    this.vy = 0.32f + Random.nextFloat() * 0.2f
                    this.vz = -14f - Random.nextFloat() * 8f
                    this.life = 0.22f
                    this.maxLife = 0.22f
                    this.sizeDp = 6f + Random.nextFloat() * 4f
                    this.color = color
                    this.kind = ParticleKind.NITRO_FLAME
                }
                particles.add(p)
            }
        }
        if (isDrifting || isOnCurb || rainActive) {
            val sideSign = if (isOnCurb) sign(playerX) else 0f
            val color = when {
                isOnCurb -> Color(0xFFB5A58A).copy(alpha = 0.72f)
                isDrifting -> Color(0xFFE2E8F0).copy(alpha = 0.65f)
                else -> Color(0xFFCBD5E1).copy(alpha = 0.40f)
            }
            val pKind = when {
                isOnCurb -> ParticleKind.DUST
                isDrifting -> ParticleKind.SMOKE
                else -> ParticleKind.WATER_SPRAY
            }
            for (wheelOff in listOf(-0.82f, 0.82f)) {
                val p = acquireParticle().apply {
                    this.xNorm = xNorm + wheelOff * 0.05f + (Random.nextFloat() - 0.5f) * 0.012f
                    this.yNorm = yNorm
                    this.xWorld = playerWorldX + wheelOff + (Random.nextFloat() - 0.5f) * 0.16f
                    this.heightWorld = 0.14f + Random.nextFloat() * 0.12f
                    this.zWorld = -1.6f
                    this.vx = (Random.nextFloat() - 0.5f) * 0.9f - sideSign * 0.6f
                    this.vy = 0.75f + Random.nextFloat() * 0.7f
                    this.vz = -7f - Random.nextFloat() * 4f
                    this.life = if (isDrifting) 0.42f else 0.26f
                    this.maxLife = this.life
                    this.sizeDp = if (isDrifting) 9f else 5.5f
                    this.color = color
                    this.kind = pKind
                }
                particles.add(p)
            }

            // Bright metallic sparks when scraping the curb guardrail at speed
            if (isOnCurb && speedKmh > 105f) {
                repeat(3) {
                    val sparkCol = if (Random.nextBoolean()) Color(0xFFFBBF24) else Color(0xFFFF6B18)
                    val spark = acquireParticle().apply {
                        this.xNorm = xNorm + sideSign * 0.05f
                        this.yNorm = yNorm
                        this.xWorld = playerWorldX + sideSign * 0.98f
                        this.heightWorld = 0.24f + Random.nextFloat() * 0.15f
                        this.zWorld = (Random.nextFloat() - 0.5f) * 1.4f
                        this.vx = -sideSign * (1.8f + Random.nextFloat() * 2.5f)
                        this.vy = 1.6f + Random.nextFloat() * 2.4f
                        this.vz = -8f - Random.nextFloat() * 6f
                        this.life = 0.28f
                        this.maxLife = 0.28f
                        this.sizeDp = 3.2f + Random.nextFloat() * 2f
                        this.color = sparkCol
                        this.kind = ParticleKind.SPARK
                    }
                    particles.add(spark)
                }
            }
        }
    }

    private fun emitBurst(
        laneXNorm: Float,
        heightW: Float,
        zW: Float,
        color: Color,
        count: Int,
        kind: ParticleKind
    ) {
        val xEffect = 0.5f + laneXNorm * 0.34f
        val worldX = laneXNorm * ROAD_WORLD_HALF_WIDTH
        repeat(count) {
            val angle = Random.nextFloat() * 6.283f
            val spd = 1.4f + Random.nextFloat() * 2.8f
            val p = acquireParticle().apply {
                this.xNorm = xEffect
                this.yNorm = 0.78f
                this.xWorld = worldX
                this.heightWorld = heightW
                this.zWorld = zW
                this.vx = cos(angle) * spd
                this.vy = 1.2f + sin(angle).let { abs(it) } * spd
                this.vz = sin(angle) * spd
                this.life = 0.32f
                this.maxLife = 0.32f
                this.sizeDp = 4f + Random.nextFloat() * 3f
                this.color = color
                this.kind = kind
            }
            particles.add(p)
        }
    }

    private fun triggerCrash() {
        isCrashed = true
        isNitroActive = false
        isDrifting = false
        screenShake = 1f
        timeScale = 0.22f
        crashDelayTimer = 0f
        val xCenter = 0.5f + playerX * 0.31f
        val worldX = playerX * ROAD_WORLD_HALF_WIDTH

        repeat(20) {
            val angle = Random.nextFloat() * 6.283f
            val spd = 1.2f + Random.nextFloat() * 3.8f
            particles.add(
                acquireParticle().apply {
                    this.xNorm = xCenter
                    this.yNorm = 0.80f
                    this.xWorld = worldX + (Random.nextFloat() - 0.5f) * 1.1f
                    this.heightWorld = 0.5f + Random.nextFloat() * 0.5f
                    this.zWorld = (Random.nextFloat() - 0.5f) * 1.4f
                    this.vx = cos(angle) * spd
                    this.vy = 2.0f + Random.nextFloat() * 3.2f
                    this.vz = sin(angle) * spd
                    this.life = 0.95f
                    this.maxLife = 0.95f
                    this.sizeDp = 12f + Random.nextFloat() * 12f
                    this.color = Color(0xFF374151)
                    this.kind = ParticleKind.CRASH_SMOKE
                }
            )
        }
        repeat(28) {
            val angle = Random.nextFloat() * 6.283f
            val spd = 2.6f + Random.nextFloat() * 6.4f
            val col = listOf(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFFEF08A), Color(0xFF9CA3AF)).random()
            particles.add(
                acquireParticle().apply {
                    this.xNorm = xCenter
                    this.yNorm = 0.80f
                    this.xWorld = worldX
                    this.heightWorld = 0.55f
                    this.zWorld = 0.2f
                    this.vx = cos(angle) * spd
                    this.vy = 2.4f + Random.nextFloat() * 4.5f
                    this.vz = sin(angle) * spd
                    this.life = 0.72f
                    this.maxLife = 0.72f
                    this.sizeDp = 4f + Random.nextFloat() * 4f
                    this.color = col
                    this.kind = ParticleKind.SPARK
                }
            )
        }

        // Launch 3D tumbling debris pieces matching player paint + carbon fiber
        val paint = carCustomization.paint.baseColor
        for (i in debrisList.indices) {
            val d = debrisList[i]
            val ang = Random.nextFloat() * 6.283f
            val hSpd = 2.4f + Random.nextFloat() * 7.5f
            d.active = true
            d.x = worldX + (Random.nextFloat() - 0.5f) * 0.9f
            d.y = 0.45f + Random.nextFloat() * 0.55f
            d.z = (Random.nextFloat() - 0.3f) * 1.4f
            d.vx = cos(ang) * hSpd
            d.vy = 3.2f + Random.nextFloat() * 5.8f
            d.vz = sin(ang) * hSpd + 3.5f
            d.rotX = Random.nextFloat() * 6.28f
            d.rotY = Random.nextFloat() * 6.28f
            d.rotZ = Random.nextFloat() * 6.28f
            d.vRotX = (Random.nextFloat() - 0.5f) * 16f
            d.vRotY = (Random.nextFloat() - 0.5f) * 16f
            d.scale = 0.5f + Random.nextFloat() * 0.9f
            d.color = when (i % 4) {
                0, 1 -> paint
                2 -> Color(0xFF1E222A)
                else -> Color(0xFFD1D5DB)
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.xNorm += p.vx * dt * 0.08f
            p.yNorm += p.vy * dt * 0.08f
            p.xWorld += p.vx * dt
            p.heightWorld = (p.heightWorld + p.vy * dt).coerceAtLeast(0.05f)
            p.zWorld += p.vz * dt
            if (p.kind == ParticleKind.SPARK) {
                p.vy -= 9.5f * dt
            }
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                recycleParticle(p)
            }
        }
    }

    private fun updateDebris(dt: Float) {
        for (d in debrisList) {
            if (!d.active) continue
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.z += d.vz * dt
            d.vy -= 14.5f * dt
            d.rotX += d.vRotX * dt
            d.rotY += d.vRotY * dt
            if (d.y <= 0.08f) {
                d.y = 0.08f
                if (abs(d.vy) > 0.8f) {
                    d.vy = -d.vy * 0.42f
                    d.vx *= 0.72f
                    d.vz *= 0.72f
                } else {
                    d.vy = 0f
                    d.vx *= 0.88f
                    d.vz *= 0.88f
                }
            }
        }
    }

    private fun addCallout(text: String, color: Color, xNorm: Float, yNorm: Float) {
        callouts.add(
            FloatingCallout(
                id = nextId++,
                text = text,
                color = color,
                life = 0.95f,
                xNorm = xNorm,
                yNorm = yNorm
            )
        )
    }

    private fun updateCallouts(dt: Float) {
        val iter = callouts.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.yNorm -= dt * 0.08f
            c.life -= dt
            if (c.life <= 0f) {
                iter.remove()
            }
        }
    }

    fun laneToX(lane: Int): Float =
        ((lane + 0.5f) / LANE_COUNT.toFloat()) * 2f - 1f

    fun buildSummary(): RaceSummary {
        val distanceCoinBonus = (distanceMeters / 120f).toInt()
        val totalCoins = runCoins + distanceCoinBonus
        return RaceSummary(
            score = score,
            distanceMeters = distanceMeters.toInt(),
            coinsEarned = totalCoins,
            gemsEarned = runGems,
            nearMisses = nearMissCount,
            topSpeedKmh = topSpeedReachedKmh,
            isNewBest = score > previousBestScore
        )
    }
}
