package com.example.ui.race.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.CameraMode
import com.example.model.CarBodyStyle
import com.example.model.GraphicsQuality
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.example.ui.race.ParticleKind
import com.example.ui.race.PickupKind
import com.example.ui.race.RaceEngine
import com.example.ui.race.RaceRenderSnapshot
import com.example.ui.race.TrafficKind
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full 60 FPS OpenGL ES 3.0 3D racing renderer featuring:
 * - Sculpted multi-material PBR vehicles (clear-coat paint, tinted glass, chrome, treads, headlights, brake glow)
 * - 3 camera modes (Dynamic Chase with speed FOV & lag, Hood View, Interior Cockpit with live steering wheel)
 * - Curved & hilly normal-mapped asphalt road with wet rain reflections & projected headlight pools
 * - Animated ocean waves with sky reflections & sun glint (Coastal Highway)
 * - Pooled 3D roadside props (palm trees, pine trees, street lights, signs, rocks, bushes, guardrails, gantries)
 * - Volumetric sky dome, clouds, horizon mountains, sun lens flare & radial nitro speed streaks
 * - Slow-motion crash debris & particle effects (drift smoke, curb dust & sparks, rain)
 * - FBO post-processing (soft bloom, ACES color grading, heat haze, radial nitro blur, vignette, FXAA)
 * - GraphicsQuality scaling (LOW / MEDIUM / HIGH) & LOD0/LOD1 traffic switching
 */
class RaceGlRenderer(
    private val engine: RaceEngine
) : GLSurfaceView.Renderer {

    @Volatile
    var cameraMode: CameraMode = CameraMode.CHASE

    @Volatile
    var graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH

    private val snap = RaceRenderSnapshot()

    // Pre-allocated matrices (zero per-frame allocations)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val vpNoTransMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val playerCarModel = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    private var viewWidth = 1
    private var viewHeight = 1

    // Shader Programs
    private var pbrProg = 0
    private var roadProg = 0
    private var oceanProg = 0
    private var skyProg = 0
    private var spriteProg = 0
    private var blurProg = 0
    private var compositeProg = 0

    // Textures
    private var textures: ProceduralTextureSet? = null

    // Cached 3D Meshes
    private val playerBodies = HashMap<CarBodyStyle, GlMesh>()
    private val spoilerMeshes = HashMap<SpoilerStyle, GlMesh>()
    private val wheelLeftMeshes = HashMap<RimStyle, GlMesh>()
    private val wheelRightMeshes = HashMap<RimStyle, GlMesh>()
    private val trafficLod0 = HashMap<TrafficKind, GlMesh>()
    private val trafficLod1 = HashMap<TrafficKind, GlMesh>()

    private var palmMesh: GlMesh? = null
    private var pineMesh: GlMesh? = null
    private var lampMesh: GlMesh? = null
    private var signMesh: GlMesh? = null
    private var rockMesh: GlMesh? = null
    private var bushMesh: GlMesh? = null
    private var guardrailPostMesh: GlMesh? = null
    private var gantryMesh: GlMesh? = null
    private var coinMesh: GlMesh? = null
    private var gemMesh: GlMesh? = null
    private var nitroMesh: GlMesh? = null
    private var debrisMesh: GlMesh? = null
    private var mountainMesh: GlMesh? = null
    private var unitQuadMesh: GlMesh? = null
    private var headlightConeMesh: GlMesh? = null
    private var cockpitDashMesh: GlMesh? = null
    private var cockpitWheelMesh: GlMesh? = null
    private var skyCubeVao = 0
    private var skyCubeVbo = 0
    private var quadVao = 0
    private var quadVbo = 0

    // Dynamic curved road & guardrail streaming buffers
    private val roadSlices = 42
    private val vertsPerSlice = 10 // LeftGroundOut, LeftGroundIn, LeftCurbOut, LeftCurbIn, RoadL, RoadR, RightCurbIn, RightCurbOut, RightGroundIn, RightGroundOut
    private val roadVertData = FloatArray((roadSlices + 1) * vertsPerSlice * VERTEX_STRIDE_FLOATS)
    private var roadVertBuf: FloatBuffer = ByteBuffer
        .allocateDirect(roadVertData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var roadVao = 0
    private var roadVbo = 0
    private var roadEbo = 0
    private var roadIndexCount = 0

    // Dynamic curved guardrail ribbon (left & right W-beams)
    private val railVertData = FloatArray((roadSlices + 1) * 4 * VERTEX_STRIDE_FLOATS)
    private var railVertBuf: FloatBuffer = ByteBuffer
        .allocateDirect(railVertData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var railVao = 0
    private var railVbo = 0
    private var railEbo = 0
    private var railIndexCount = 0

    // Static ocean plane
    private var oceanVao = 0
    private var oceanVbo = 0
    private var oceanEbo = 0
    private var oceanIndexCount = 0

    // Post-processing FBOs
    private var sceneFbo = 0
    private var sceneColorTex = 0
    private var sceneDepthRb = 0
    private var bloomFboA = 0
    private var bloomTexA = 0
    private var bloomFboB = 0
    private var bloomTexB = 0
    private var fboWidth = 0
    private var fboHeight = 0
    private var bloomW = 0
    private var bloomH = 0
    private var lastQualityAllocated: GraphicsQuality? = null

    // Reusable track environment parameters
    private val sunDir = FloatArray(3)
    private val sunColor = FloatArray(3)
    private val skyTop = FloatArray(3)
    private val skyHorizon = FloatArray(3)
    private val fogColor = FloatArray(3)
    private val roadTint = FloatArray(3)
    private val shoulderColor = FloatArray(3)
    private val colorGradeTint = FloatArray(3)
    private var fogDensity = 0.0085f

    private val camPos = FloatArray(3)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        pbrProg = GlShaderCompiler.buildProgram(RaceShaders.PBR_MESH_VERT, RaceShaders.PBR_MESH_FRAG)
        roadProg = GlShaderCompiler.buildProgram(RaceShaders.ROAD_VERT, RaceShaders.ROAD_FRAG)
        oceanProg = GlShaderCompiler.buildProgram(RaceShaders.ROAD_VERT, RaceShaders.OCEAN_FRAG)
        skyProg = GlShaderCompiler.buildProgram(RaceShaders.SKY_VERT, RaceShaders.SKY_FRAG)
        spriteProg = GlShaderCompiler.buildProgram(RaceShaders.SPRITE_VERT, RaceShaders.SPRITE_FRAG)
        blurProg = GlShaderCompiler.buildProgram(RaceShaders.QUAD_VERT, RaceShaders.BRIGHT_BLUR_FRAG)
        compositeProg = GlShaderCompiler.buildProgram(RaceShaders.QUAD_VERT, RaceShaders.COMPOSITE_FXAA_FRAG)

        textures = ProceduralTextureSet()

        // Upload all 6 distinct car meshes, 4 spoilers, 4 rim styles (L/R), 6 traffic LOD0/LOD1
        for (style in CarBodyStyle.entries) {
            playerBodies[style] = Car3DMeshFactory.buildPlayerCarBody(style).uploadToGpu()
        }
        val refHalfW = 0.97f
        for (sp in SpoilerStyle.entries) {
            spoilerMeshes[sp] = Car3DMeshFactory.buildSpoilerMesh(sp, refHalfW).uploadToGpu()
        }
        for (rim in RimStyle.entries) {
            wheelLeftMeshes[rim] = Car3DMeshFactory.buildWheelMesh(rim, rightSide = false).uploadToGpu()
            wheelRightMeshes[rim] = Car3DMeshFactory.buildWheelMesh(rim, rightSide = true).uploadToGpu()
        }
        for (tk in TrafficKind.entries) {
            trafficLod0[tk] = Car3DMeshFactory.buildTrafficMesh(tk, lodLow = false).uploadToGpu()
            trafficLod1[tk] = Car3DMeshFactory.buildTrafficMesh(tk, lodLow = true).uploadToGpu()
        }

        palmMesh = Environment3DMeshFactory.buildPalmTreeMesh().uploadToGpu()
        pineMesh = Environment3DMeshFactory.buildPineTreeMesh().uploadToGpu()
        lampMesh = Environment3DMeshFactory.buildStreetLampMesh().uploadToGpu()
        signMesh = Environment3DMeshFactory.buildRoadSignMesh().uploadToGpu()
        rockMesh = Environment3DMeshFactory.buildRockMesh().uploadToGpu()
        bushMesh = Environment3DMeshFactory.buildBushMesh().uploadToGpu()
        guardrailPostMesh = Environment3DMeshFactory.buildGuardrailPostMesh().uploadToGpu()
        gantryMesh = Environment3DMeshFactory.buildHighwayGantryMesh().uploadToGpu()
        coinMesh = Environment3DMeshFactory.buildCoinMesh().uploadToGpu()
        gemMesh = Environment3DMeshFactory.buildGemMesh().uploadToGpu()
        nitroMesh = Environment3DMeshFactory.buildNitroCanisterMesh().uploadToGpu()
        debrisMesh = Environment3DMeshFactory.buildDebrisShardMesh().uploadToGpu()
        mountainMesh = Environment3DMeshFactory.buildMountainRangeMesh().uploadToGpu()
        unitQuadMesh = Environment3DMeshFactory.buildUnitQuadMesh().uploadToGpu()
        headlightConeMesh = Environment3DMeshFactory.buildHeadlightConeMesh().uploadToGpu()
        cockpitDashMesh = Car3DMeshFactory.buildCockpitDashboardMesh().uploadToGpu()
        cockpitWheelMesh = Car3DMeshFactory.buildCockpitSteeringWheelMesh().uploadToGpu()

        initSkyCube()
        initFullscreenQuad()
        initDynamicRoadBuffers()
        initDynamicRailBuffers()
        initOceanMesh()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        rebuildPostProcessFbos(graphicsQuality)
    }

    private fun rebuildPostProcessFbos(quality: GraphicsQuality) {
        releasePostProcessFbos()
        lastQualityAllocated = quality
        if (quality == GraphicsQuality.LOW) return

        val scale = if (quality == GraphicsQuality.HIGH) 1.0f else 0.78f
        fboWidth = (viewWidth * scale).toInt().coerceAtLeast(64)
        fboHeight = (viewHeight * scale).toInt().coerceAtLeast(64)
        bloomW = (fboWidth / 4).coerceAtLeast(32)
        bloomH = (fboHeight / 4).coerceAtLeast(32)

        val fbos = IntArray(3)
        val texs = IntArray(3)
        val rbs = IntArray(1)
        GLES30.glGenFramebuffers(3, fbos, 0)
        GLES30.glGenTextures(3, texs, 0)
        GLES30.glGenRenderbuffers(1, rbs, 0)

        sceneFbo = fbos[0]; sceneColorTex = texs[0]; sceneDepthRb = rbs[0]
        bloomFboA = fbos[1]; bloomTexA = texs[1]
        bloomFboB = fbos[2]; bloomTexB = texs[2]

        fun setupColorTex(tex: Int, w: Int, h: Int) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }

        setupColorTex(sceneColorTex, fboWidth, fboHeight)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepthRb)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, fboWidth, fboHeight)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, sceneColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, sceneDepthRb)

        setupColorTex(bloomTexA, bloomW, bloomH)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bloomTexA, 0)

        setupColorTex(bloomTexB, bloomW, bloomH)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bloomTexB, 0)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun releasePostProcessFbos() {
        if (sceneFbo != 0) {
            GLES30.glDeleteFramebuffers(3, intArrayOf(sceneFbo, bloomFboA, bloomFboB), 0)
            GLES30.glDeleteTextures(3, intArrayOf(sceneColorTex, bloomTexA, bloomTexB), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
            sceneFbo = 0; bloomFboA = 0; bloomFboB = 0
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        engine.copyRenderSnapshot(snap)
        val quality = graphicsQuality
        if (quality != lastQualityAllocated) {
            rebuildPostProcessFbos(quality)
        }

        configureTrackAtmosphere(snap.trackId)
        updateCameraMatrices(quality)
        updateDynamicRoadGeometry()
        updateDynamicRailGeometry()

        val usePost = quality != GraphicsQuality.LOW && sceneFbo != 0
        if (usePost) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
            GLES30.glViewport(0, 0, fboWidth, fboHeight)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewWidth, viewHeight)
        }

        GLES30.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome
        renderSkyDome()

        // 2. Distant 3D Horizon Mountains
        renderMountains()

        // 3. Animated Ocean Water (Coastal Highway)
        if (snap.trackId == TrackId.COASTAL_HIGHWAY) {
            renderOcean()
        }

        // 4. Curved & Hilly Asphalt Road + Guardrails
        renderRoad(useNormalMap = quality != GraphicsQuality.LOW)
        renderGuardrails()

        // 5. Roadside Recycled 3D Props (Trees, Poles, Signs, Rocks, Bushes, Posts, Gantry)
        renderRoadsideProps(quality)

        // 6. Pickups (Coins, Gems, Nitro Canisters)
        renderPickups()

        // 7. Traffic Cars (LOD0 / LOD1) + Soft Ground Shadows
        renderTraffic(quality)

        // 8. Player Car OR Cockpit Interior + Headlight Beam Cones
        renderPlayerAndCockpit(quality)

        // 9. Skid Marks, Volumetric Clouds, Particles, Crash Debris, Rain, Lens Flare & Nitro Streaks
        renderAlphaEffects(quality)

        // 10. Post-Processing Pipeline (Bloom + ACES Grading + Heat Haze + Radial Blur + Vignette + FXAA)
        if (usePost) {
            runPostProcessing(quality)
        }
    }

    private fun configureTrackAtmosphere(trackId: TrackId) {
        when (trackId) {
            TrackId.COASTAL_HIGHWAY -> {
                sunDir[0] = 0.52f; sunDir[1] = 0.48f; sunDir[2] = 0.71f
                sunColor[0] = 1.00f; sunColor[1] = 0.96f; sunColor[2] = 0.86f
                skyTop[0] = 0.14f; skyTop[1] = 0.42f; skyTop[2] = 0.86f
                skyHorizon[0] = 0.62f; skyHorizon[1] = 0.80f; skyHorizon[2] = 0.96f
                fogColor[0] = 0.65f; fogColor[1] = 0.81f; fogColor[2] = 0.94f
                roadTint[0] = 1.02f; roadTint[1] = 1.02f; roadTint[2] = 1.05f
                shoulderColor[0] = 0.56f; shoulderColor[1] = 0.52f; shoulderColor[2] = 0.39f
                colorGradeTint[0] = 1.02f; colorGradeTint[1] = 1.01f; colorGradeTint[2] = 0.98f
                fogDensity = 0.0055f
            }
            TrackId.MOUNTAIN_ROAD -> {
                sunDir[0] = 0.24f; sunDir[1] = 0.18f; sunDir[2] = 0.95f
                sunColor[0] = 1.05f; sunColor[1] = 0.78f; sunColor[2] = 0.46f
                skyTop[0] = 0.18f; skyTop[1] = 0.24f; skyTop[2] = 0.36f
                skyHorizon[0] = 0.92f; skyHorizon[1] = 0.56f; skyHorizon[2] = 0.22f
                fogColor[0] = 0.86f; fogColor[1] = 0.55f; fogColor[2] = 0.28f
                roadTint[0] = 0.96f; roadTint[1] = 0.92f; roadTint[2] = 0.88f
                shoulderColor[0] = 0.30f; shoulderColor[1] = 0.26f; shoulderColor[2] = 0.20f
                colorGradeTint[0] = 1.06f; colorGradeTint[1] = 0.98f; colorGradeTint[2] = 0.90f
                fogDensity = 0.0068f
            }
            TrackId.CITY_EXPRESSWAY -> {
                sunDir[0] = -0.35f; sunDir[1] = 0.34f; sunDir[2] = 0.87f
                sunColor[0] = 0.72f; sunColor[1] = 0.78f; sunColor[2] = 0.86f
                skyTop[0] = 0.10f; skyTop[1] = 0.13f; skyTop[2] = 0.19f
                skyHorizon[0] = 0.31f; skyHorizon[1] = 0.36f; skyHorizon[2] = 0.44f
                fogColor[0] = 0.28f; fogColor[1] = 0.33f; fogColor[2] = 0.41f
                roadTint[0] = 0.84f; roadTint[1] = 0.87f; roadTint[2] = 0.92f
                shoulderColor[0] = 0.18f; shoulderColor[1] = 0.20f; shoulderColor[2] = 0.24f
                colorGradeTint[0] = 0.94f; colorGradeTint[1] = 0.98f; colorGradeTint[2] = 1.05f
                fogDensity = 0.0088f
            }
        }
    }

    private fun updateCameraMatrices(quality: GraphicsQuality) {
        val aspect = viewWidth.toFloat() / viewHeight.toFloat().coerceAtLeast(1f)
        val dim = Car3DMeshFactory.dimensionsFor(snap.carBodyStyle)
        val playerWorldX = snap.playerX * RaceEngine.ROAD_WORLD_HALF_WIDTH
        val lagWorldX = snap.cameraLagX * RaceEngine.ROAD_WORLD_HALF_WIDTH

        val shakeMag = snap.screenShake * 0.26f
        val sx = if (shakeMag > 0f) sin(snap.elapsedSeconds * 58f) * shakeMag else 0f
        val sy = if (shakeMag > 0f) cos(snap.elapsedSeconds * 47f) * shakeMag else 0f

        val farView = if (quality == GraphicsQuality.LOW) 165f else 320f
        val fov = snap.cameraFovDeg.coerceIn(54f, 84f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.12f, farView)

        val curve24 = RaceEngine.roadCurveOffsetX(snap.distanceMeters, 24f)
        val hill24 = RaceEngine.roadHillOffsetY(snap.distanceMeters, 24f)

        var lookX = 0f
        var lookY = 0f
        var lookZ = 24f

        when (cameraMode) {
            CameraMode.CHASE -> {
                val followX = lagWorldX * 0.84f
                camPos[0] = followX + sx
                camPos[1] = 2.42f + snap.suspensionBounceY * 0.35f + sy
                camPos[2] = -5.65f - snap.nitroZoom * 0.55f

                lookX = playerWorldX * 0.65f + curve24 * 0.58f
                lookY = 0.98f + hill24 * 0.62f
                lookZ = 24f
            }
            CameraMode.HOOD -> {
                camPos[0] = playerWorldX + sx * 0.5f
                camPos[1] = dim.bodyTopY + 0.36f + snap.suspensionBounceY * 0.7f + sy * 0.5f
                camPos[2] = 0.35f

                lookX = playerWorldX + curve24 * 0.75f + sin(snap.carYawDeg * 0.01745f) * 8f
                lookY = dim.bodyTopY + 0.15f + hill24 * 0.75f
                lookZ = 26f
            }
            CameraMode.COCKPIT -> {
                camPos[0] = playerWorldX - 0.30f + sx * 0.4f
                camPos[1] = dim.roofY - 0.12f + snap.suspensionBounceY * 0.8f + sy * 0.4f
                camPos[2] = 0.12f

                lookX = playerWorldX - 0.25f + curve24 * 0.75f + sin(snap.carYawDeg * 0.01745f) * 9f
                lookY = dim.roofY - 0.26f + hill24 * 0.75f
                lookZ = 26f
            }
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos[0], camPos[1], camPos[2],
            lookX, lookY, lookZ,
            0f, 1f, 0f
        )

        // Subtle camera roll banking with steering in Chase/Hood view
        val camRollDeg = (snap.carTiltDeg * -0.14f).coerceIn(-3f, 3f)
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.rotateM(tempMatrix, 0, camRollDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(vpMatrix, 0, tempMatrix, 0, projMatrix, 0)
        Matrix.multiplyMM(vpMatrix, 0, vpMatrix, 0, viewMatrix, 0)

        // View-Projection without translation for infinite sky dome
        System.arraycopy(viewMatrix, 0, tempMatrix, 0, 16)
        tempMatrix[12] = 0f; tempMatrix[13] = 0f; tempMatrix[14] = 0f
        Matrix.multiplyMM(vpNoTransMatrix, 0, projMatrix, 0, tempMatrix, 0)
    }

    private fun updateDynamicRoadGeometry() {
        val hw = RaceEngine.ROAD_WORLD_HALF_WIDTH
        val curbW = 0.55f
        val groundOuter = 78f
        val baseD = snap.distanceMeters
        val uvTileLength = 22f

        var ptr = 0
        for (s in 0..roadSlices) {
            val t = s.toFloat() / roadSlices
            // Non-linear distribution gives crisp curvature detail near car and long horizon reach
            val aheadM = -8f + (t * t) * 195f
            val cx = RaceEngine.roadCurveOffsetX(baseD, aheadM.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(baseD, aheadM.coerceAtLeast(0f))
            val vTex = (baseD + aheadM) / uvTileLength

            fun putVert(x: Float, y: Float, z: Float, u: Float, v: Float, mat: Float) {
                roadVertData[ptr++] = x
                roadVertData[ptr++] = y
                roadVertData[ptr++] = z
                roadVertData[ptr++] = 0f
                roadVertData[ptr++] = 1f
                roadVertData[ptr++] = 0f
                roadVertData[ptr++] = u
                roadVertData[ptr++] = v
                roadVertData[ptr++] = mat
            }

            // 10 vertices per cross-section slice
            putVert(cx - groundOuter, cy - 0.14f, aheadM, 0f, vTex, 2f)          // 0: far left ground
            putVert(cx - hw - curbW, cy - 0.04f, aheadM, 0f, vTex, 2f)           // 1: inner left ground
            putVert(cx - hw - curbW, cy + 0.02f, aheadM, 0f, vTex * 2.5f, 1f)    // 2: outer left curb
            putVert(cx - hw, cy + 0.01f, aheadM, 0.2f, vTex * 2.5f, 1f)          // 3: inner left curb
            putVert(cx - hw, cy, aheadM, 0f, vTex, 0f)                           // 4: road left edge
            putVert(cx + hw, cy, aheadM, 1f, vTex, 0f)                           // 5: road right edge
            putVert(cx + hw, cy + 0.01f, aheadM, 0f, vTex * 2.5f, 1f)            // 6: inner right curb
            putVert(cx + hw + curbW, cy + 0.02f, aheadM, 0.2f, vTex * 2.5f, 1f)  // 7: outer right curb
            putVert(cx + hw + curbW, cy - 0.04f, aheadM, 0f, vTex, 2f)           // 8: inner right ground
            putVert(cx + groundOuter, cy - 0.14f, aheadM, 1f, vTex, 2f)          // 9: far right ground
        }

        roadVertBuf.position(0)
        roadVertBuf.put(roadVertData)
        roadVertBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, roadVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, roadVertData.size * 4, roadVertBuf)
    }

    private fun updateDynamicRailGeometry() {
        val railOffX = RaceEngine.ROAD_WORLD_HALF_WIDTH + 0.85f
        val baseD = snap.distanceMeters
        var ptr = 0
        for (s in 0..roadSlices) {
            val t = s.toFloat() / roadSlices
            val aheadM = -8f + (t * t) * 195f
            val cx = RaceEngine.roadCurveOffsetX(baseD, aheadM.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(baseD, aheadM.coerceAtLeast(0f))

            fun putRail(x: Float, y: Float, z: Float, nx: Float, v: Float) {
                railVertData[ptr++] = x
                railVertData[ptr++] = y
                railVertData[ptr++] = z
                railVertData[ptr++] = nx
                railVertData[ptr++] = 0.25f
                railVertData[ptr++] = 0f
                railVertData[ptr++] = 0f
                railVertData[ptr++] = v
                railVertData[ptr++] = MAT_CHROME
            }

            // Left W-beam (bottom & top) + Right W-beam (bottom & top)
            putRail(cx - railOffX, cy + 0.36f, aheadM, 1f, t * 20f)
            putRail(cx - railOffX, cy + 0.68f, aheadM, 1f, t * 20f)
            putRail(cx + railOffX, cy + 0.36f, aheadM, -1f, t * 20f)
            putRail(cx + railOffX, cy + 0.68f, aheadM, -1f, t * 20f)
        }
        railVertBuf.position(0)
        railVertBuf.put(railVertData)
        railVertBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, railVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, railVertData.size * 4, railVertBuf)
    }

    private fun renderSkyDome() {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProg)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(skyProg, "uViewProjNoTrans"), 1, false, vpNoTransMatrix, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(skyProg, "uSkyTop"), 1, skyTop, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(skyProg, "uSkyHorizon"), 1, skyHorizon, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(skyProg, "uSunColor"), 1, sunColor, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(skyProg, "uSunDir"), 1, sunDir, 0)
        val sunIntensity = if (snap.trackId == TrackId.CITY_EXPRESSWAY) 0.28f else 1.0f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProg, "uSunIntensity"), sunIntensity)

        GLES30.glBindVertexArray(skyCubeVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        GLES30.glDepthMask(true)
    }

    private fun renderMountains() {
        val m = mountainMesh ?: return
        GLES30.glUseProgram(pbrProg)
        setSharedLightingUniforms(pbrProg)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos[0], -2f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
        when (snap.trackId) {
            TrackId.COASTAL_HIGHWAY -> GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), 0.30f, 0.42f, 0.50f)
            TrackId.MOUNTAIN_ROAD -> GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), 0.25f, 0.21f, 0.20f)
            TrackId.CITY_EXPRESSWAY -> GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), 0.14f, 0.17f, 0.22f)
        }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)
        m.draw()
    }

    private fun renderOcean() {
        val tex = textures ?: return
        GLES30.glUseProgram(oceanProg)
        setSharedLightingUniforms(oceanProg)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(oceanProg, "uTime"), snap.elapsedSeconds)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.waterNormalTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(oceanProg, "uWaveNormalTex"), 0)

        Matrix.setIdentityM(modelMatrix, 0)
        val cx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, 95f) * 0.35f
        Matrix.translateM(modelMatrix, 0, cx, -0.35f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(oceanProg, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(oceanProg, "uMvp"), 1, false, mvpMatrix, 0)

        GLES30.glBindVertexArray(oceanVao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, oceanIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun renderRoad(useNormalMap: Boolean) {
        val tex = textures ?: return
        GLES30.glUseProgram(roadProg)
        setSharedLightingUniforms(roadProg)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.asphaltAlbedoTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(roadProg, "uAlbedoTex"), 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.asphaltNormalTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(roadProg, "uNormalTex"), 1)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(roadProg, "uUseNormalMap"), if (useNormalMap) 1f else 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(roadProg, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(roadProg, "uMvp"), 1, false, vpMatrix, 0)

        GLES30.glUniform3fv(GLES30.glGetUniformLocation(roadProg, "uRoadTint"), 1, roadTint, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(roadProg, "uShoulderColor"), 1, shoulderColor, 0)
        val wetness = if (snap.trackId == TrackId.CITY_EXPRESSWAY && snap.rainActive) 0.9f else 0.14f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(roadProg, "uWetness"), wetness)
        val headStrength = when (snap.trackId) {
            TrackId.CITY_EXPRESSWAY -> 1.0f
            TrackId.MOUNTAIN_ROAD -> 0.55f
            TrackId.COASTAL_HIGHWAY -> 0.18f
        }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(roadProg, "uHeadlightStrength"), if (snap.isCrashed) 0f else headStrength)
        GLES30.glUniform3f(
            GLES30.glGetUniformLocation(roadProg, "uPlayerHeadlightPos"),
            snap.playerX * RaceEngine.ROAD_WORLD_HALF_WIDTH,
            0.4f,
            2.1f
        )

        GLES30.glBindVertexArray(roadVao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, roadIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun renderGuardrails() {
        GLES30.glUseProgram(pbrProg)
        setSharedLightingUniforms(pbrProg)
        Matrix.setIdentityM(modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, vpMatrix, 0)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.72f, 0.75f, 0.80f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)

        GLES30.glBindVertexArray(railVao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, railIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun renderRoadsideProps(quality: GraphicsQuality) {
        GLES30.glUseProgram(pbrProg)
        setSharedLightingUniforms(pbrProg)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.75f, 0.78f, 0.82f)

        val propCount = if (quality == GraphicsQuality.LOW) 10 else 16
        val spacingM = 11.5f
        val offsetMod = snap.distanceMeters % spacingM
        val baseSlot = (snap.distanceMeters / spacingM).toInt()
        val railOffX = RaceEngine.ROAD_WORLD_HALF_WIDTH + 0.90f

        for (i in 0 until propCount) {
            val zAhead = i * spacingM - offsetMod
            if (zAhead < -4f || zAhead > 175f) continue
            val worldSlot = baseSlot + i
            val cx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, zAhead.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(snap.distanceMeters, zAhead.coerceAtLeast(0f))

            // Guardrail posts on both sides
            guardrailPostMesh?.let { post ->
                for (side in listOf(-1f, 1f)) {
                    drawMeshAt(post, cx + side * railOffX, cy, zAhead, 0f, 1f, 0.65f, 0.68f, 0.72f)
                }
            }

            // Track-specific recycled roadside 3D props (trees, signs, rocks, bushes, light poles)
            when (snap.trackId) {
                TrackId.COASTAL_HIGHWAY -> {
                    palmMesh?.let { palm ->
                        drawMeshAt(palm, cx - 10.6f, cy, zAhead, (worldSlot * 47 % 360).toFloat(), 1.05f, 0.18f, 0.45f, 0.22f)
                    }
                    if (worldSlot % 2 == 0) {
                        palmMesh?.let { palm ->
                            drawMeshAt(palm, cx + 10.2f, cy, zAhead, (worldSlot * 83 % 360).toFloat(), 0.95f, 0.20f, 0.48f, 0.24f)
                        }
                    } else if (worldSlot % 5 == 0) {
                        signMesh?.let { sign ->
                            drawMeshAt(sign, cx + 9.4f, cy, zAhead, 180f, 1f, 0.12f, 0.44f, 0.24f)
                        }
                    }
                    if (quality != GraphicsQuality.LOW && worldSlot % 3 == 0) {
                        bushMesh?.let { bush ->
                            drawMeshAt(bush, cx - 9.8f, cy, zAhead + 3.2f, 0f, 1.1f, 0.24f, 0.46f, 0.22f)
                        }
                    }
                }
                TrackId.MOUNTAIN_ROAD -> {
                    pineMesh?.let { pine ->
                        drawMeshAt(pine, cx - 11.2f, cy, zAhead, (worldSlot * 31 % 360).toFloat(), 1.15f, 0.12f, 0.30f, 0.18f)
                        drawMeshAt(pine, cx + 11.2f, cy, zAhead + 2.5f, (worldSlot * 61 % 360).toFloat(), 1.05f, 0.14f, 0.32f, 0.20f)
                    }
                    if (worldSlot % 2 == 1) {
                        rockMesh?.let { rock ->
                            val side = if (worldSlot % 4 == 1) -1f else 1f
                            drawMeshAt(rock, cx + side * 9.8f, cy, zAhead, (worldSlot * 53 % 360).toFloat(), 1.25f, 0.42f, 0.38f, 0.34f)
                        }
                    }
                }
                TrackId.CITY_EXPRESSWAY -> {
                    lampMesh?.let { lamp ->
                        drawMeshAt(lamp, cx - 9.2f, cy, zAhead, 0f, 1f, 0.36f, 0.42f, 0.48f)
                        drawMeshAt(lamp, cx + 9.2f, cy, zAhead, 180f, 1f, 0.36f, 0.42f, 0.48f)
                    }
                }
            }
        }

        // City Expressway Overhead Gantry Signboards
        if (snap.trackId == TrackId.CITY_EXPRESSWAY) {
            val gSpacing = 95f
            val gMod = snap.distanceMeters % gSpacing
            val gz = gSpacing - gMod
            if (gz in 4f..170f) {
                val gx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, gz)
                val gy = RaceEngine.roadHillOffsetY(snap.distanceMeters, gz)
                gantryMesh?.let { gantry ->
                    drawMeshAt(gantry, gx, gy, gz, 0f, 1f, 0.09f, 0.39f, 0.22f)
                }
            }
        }
    }

    private fun renderPickups() {
        GLES30.glUseProgram(pbrProg)
        setSharedLightingUniforms(pbrProg)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1.25f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.96f, 0.88f, 0.50f)

        for (i in 0 until snap.pickupCount) {
            val zNorm = snap.pickupZ[i]
            val zM = engineZToMeters(zNorm)
            if (zM < -2f || zM > 175f) continue
            val cx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, zM.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(snap.distanceMeters, zM.coerceAtLeast(0f))
            val px = cx + snap.pickupX[i] * RaceEngine.ROAD_WORLD_HALF_WIDTH
            val spinDeg = (snap.elapsedSeconds * 190f + snap.pickupSpin[i] * 57f) % 360f
            val bobY = 0.65f + sin(snap.elapsedSeconds * 4.5f + snap.pickupSpin[i]) * 0.12f

            when (PickupKind.entries[snap.pickupKind[i]]) {
                PickupKind.COIN -> {
                    coinMesh?.let { drawMeshAt(it, px, cy + bobY, zM, spinDeg, 1.0f, 0.94f, 0.72f, 0.10f) }
                }
                PickupKind.GEM -> {
                    GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.70f, 0.92f, 1.0f)
                    gemMesh?.let { drawMeshAt(it, px, cy + bobY + 0.1f, zM, spinDeg, 1.08f, 0.18f, 0.74f, 0.98f) }
                }
                PickupKind.NITRO_CELL -> {
                    GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.85f, 0.87f, 0.90f)
                    nitroMesh?.let { drawMeshAt(it, px, cy + bobY, zM, spinDeg * 0.6f, 1.15f, 1.0f, 0.27f, 0.09f) }
                }
            }
        }
    }

    private fun renderTraffic(quality: GraphicsQuality) {
        val lodCutoff = if (quality == GraphicsQuality.LOW) 48f else 92f
        val duskMode = snap.trackId != TrackId.COASTAL_HIGHWAY

        for (i in 0 until snap.trafficCount) {
            val zNorm = snap.trafficZ[i]
            val zM = engineZToMeters(zNorm)
            if (zM < -4f || zM > 175f) continue

            val kind = TrafficKind.entries[snap.trafficKind[i].coerceIn(0, TrafficKind.entries.lastIndex)]
            val cx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, zM.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(snap.distanceMeters, zM.coerceAtLeast(0f))
            val tx = cx + snap.trafficX[i] * RaceEngine.ROAD_WORLD_HALF_WIDTH

            // Soft ground shadow oval
            drawGroundShadow(tx, cy + 0.02f, zM, 1.25f * kind.widthScale, 2.55f)

            val mesh = if (zM > lodCutoff) trafficLod1[kind] else trafficLod0[kind]
            if (mesh != null) {
                GLES30.glUseProgram(pbrProg)
                setSharedLightingUniforms(pbrProg)
                val argb = snap.trafficColor[i]
                val r = ((argb shr 16) and 0xFF) / 255f
                val g = ((argb shr 8) and 0xFF) / 255f
                val b = (argb and 0xFF) / 255f
                GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), r, g, b)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.78f, 0.81f, 0.85f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 0f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uBrakeBoost"), if (duskMode) 0.55f else 0.15f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uHeadlightOn"), if (duskMode) 0.9f else 0.3f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)

                // Match curve tangent yaw slightly
                val nextCx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, (zM + 4f).coerceAtLeast(0f))
                val tangentYaw = kotlin.math.atan2((nextCx - cx).toDouble(), 4.0).toFloat() * 57.2958f
                drawMeshAt(mesh, tx, cy, zM, tangentYaw, 1f, r, g, b)
            }
        }
    }

    private fun renderPlayerAndCockpit(quality: GraphicsQuality) {
        if (snap.isCrashed) return
        val px = snap.playerX * RaceEngine.ROAD_WORLD_HALF_WIDTH
        val py = snap.suspensionBounceY
        val dim = Car3DMeshFactory.dimensionsFor(snap.carBodyStyle)
        val duskMode = snap.trackId != TrackId.COASTAL_HIGHWAY

        // Projected Volumetric Headlight Cones on Asphalt
        if (duskMode && headlightConeMesh != null) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            GLES30.glUseProgram(pbrProg)
            setSharedLightingUniforms(pbrProg)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, 0.02f, dim.length * 0.45f)
            Matrix.rotateM(modelMatrix, 0, snap.carYawDeg * 0.8f, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uHeadlightOn"), 1f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 0.55f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), if (snap.trackId == TrackId.CITY_EXPRESSWAY) 0.24f else 0.14f)
            headlightConeMesh?.draw()
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        if (cameraMode == CameraMode.COCKPIT) {
            // Render Sculpted Cockpit Dashboard + Live Rotating Steering Wheel + Hood Glimpse
            GLES30.glUseProgram(pbrProg)
            setSharedLightingUniforms(pbrProg)
            val paint = snap.paintColor.baseColor
            GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), paint.red, paint.green, paint.blue)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), 0.78f, 0.81f, 0.85f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), if (snap.paintColor.isMatte) 1f else 0f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)

            cockpitDashMesh?.let { dash ->
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, px, py, 0f)
                Matrix.rotateM(modelMatrix, 0, -snap.carYawDeg * 0.4f, 0f, 1f, 0f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
                dash.draw()
            }
            cockpitWheelMesh?.let { wheel ->
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, px - 0.30f, py + 0.76f, 0.45f)
                Matrix.rotateM(modelMatrix, 0, -14f, 1f, 0f, 0f)
                Matrix.rotateM(modelMatrix, 0, -snap.steerInput * 125f, 0f, 0f, 1f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
                wheel.draw()
            }
            return
        }

        // Soft ambient occlusion & directional shadow under player car (Chase & Hood)
        if (cameraMode == CameraMode.CHASE) {
            drawGroundShadow(px, 0.02f, 0f, dim.halfWidth * 1.32f, dim.length * 0.56f)
        }

        // Player Car PBR Chassis + Spoiler + 4 Spinning/Steering Wheels
        GLES30.glUseProgram(pbrProg)
        setSharedLightingUniforms(pbrProg)
        val paint = snap.paintColor.baseColor
        val rimC = snap.rimStyle.rimColor
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), paint.red, paint.green, paint.blue)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uRimColor"), rimC.red, rimC.green, rimC.blue)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), if (snap.paintColor.isMatte) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uBrakeBoost"), if (snap.isBraking) 1f else if (duskMode) 0.4f else 0.1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uHeadlightOn"), if (duskMode) 1f else 0.35f)
        val invulAlpha = if (snap.invulnerableTimer > 0f && ((snap.elapsedSeconds * 12f).toInt() % 2 == 0)) 0.55f else 1f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), invulAlpha)

        // Car body transform with suspension bounce, steering roll, braking/accel pitch & drift yaw
        val carModel = playerCarModel
        Matrix.setIdentityM(carModel, 0)
        Matrix.translateM(carModel, 0, px, py, 0f)
        Matrix.rotateM(carModel, 0, snap.carYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(carModel, 0, snap.carPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(carModel, 0, -snap.carTiltDeg * 0.25f, 0f, 0f, 1f)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, carModel, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, carModel, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
        playerBodies[snap.carBodyStyle]?.draw()

        // Rear Spoiler matching Garage selection
        spoilerMeshes[snap.spoilerStyle]?.let { spMesh ->
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, 0f, dim.spoilerY, dim.spoilerZ)
            Matrix.multiplyMM(modelMatrix, 0, carModel, 0, tempMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
            spMesh.draw()
        }

        // 4 Rotating Wheels (Front pair also turns with frontWheelSteerDeg)
        if (cameraMode == CameraMode.CHASE) {
            val spinDeg = snap.wheelSpinAngleRad * 57.2958f
            val r = dim.wheelRadius
            val leftWheel = wheelLeftMeshes[snap.rimStyle]
            val rightWheel = wheelRightMeshes[snap.rimStyle]

            val wheelPositions = arrayOf(
                floatArrayOf(-dim.trackHalfWidth, r, dim.wheelBaseFrontZ, 1f, -1f),
                floatArrayOf(dim.trackHalfWidth, r, dim.wheelBaseFrontZ, 1f, 1f),
                floatArrayOf(-dim.trackHalfWidth, r, dim.wheelBaseRearZ, 0f, -1f),
                floatArrayOf(dim.trackHalfWidth, r, dim.wheelBaseRearZ, 0f, 1f)
            )
            for (wp in wheelPositions) {
                val isFront = wp[3] > 0.5f
                val isRight = wp[4] > 0f
                val wMesh = (if (isRight) rightWheel else leftWheel) ?: continue
                Matrix.setIdentityM(tempMatrix, 0)
                Matrix.translateM(tempMatrix, 0, wp[0], wp[1] - py * 0.4f, wp[2])
                if (isFront) {
                    Matrix.rotateM(tempMatrix, 0, -snap.frontWheelSteerDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(tempMatrix, 0, spinDeg, 1f, 0f, 0f)
                Matrix.scaleM(tempMatrix, 0, r, r, r)
                Matrix.multiplyMM(modelMatrix, 0, carModel, 0, tempMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
                wMesh?.draw()
            }
        }
    }

    private fun drawGroundShadow(x: Float, y: Float, z: Float, scaleX: Float, scaleZ: Float) {
        val quad = unitQuadMesh ?: return
        val tex = textures ?: return
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(spriteProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.softSpriteTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(spriteProg, "uSpriteTex"), 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), 0.02f, 0.03f, 0.04f, 0.72f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, scaleX * 2.1f, scaleZ * 2.1f, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(spriteProg, "uMvp"), 1, false, mvpMatrix, 0)
        quad.draw()

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderAlphaEffects(quality: GraphicsQuality) {
        val quad = unitQuadMesh ?: return
        val tex = textures ?: return

        // 1. Tumbling 3D Crash Debris Shards
        if (snap.debrisCount > 0) {
            val dMesh = debrisMesh
            if (dMesh != null) {
                GLES30.glUseProgram(pbrProg)
                setSharedLightingUniforms(pbrProg)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uIsMatte"), 0f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uEmissiveMult"), 1f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(pbrProg, "uAlpha"), 1f)
                for (i in 0 until snap.debrisCount) {
                    val c = snap.debrisColor[i]
                    val r = ((c shr 16) and 0xFF) / 255f
                    val g = ((c shr 8) and 0xFF) / 255f
                    val b = (c and 0xFF) / 255f
                    GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), r, g, b)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, snap.debrisX[i], snap.debrisY[i], snap.debrisZ[i])
                    Matrix.rotateM(modelMatrix, 0, snap.debrisRotX[i] * 57.3f, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, snap.debrisRotY[i] * 57.3f, 0f, 1f, 0f)
                    val s = snap.debrisScale[i]
                    Matrix.scaleM(modelMatrix, 0, s, s, s)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
                    dMesh.draw()
                }
            }
        }

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(spriteProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.softSpriteTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(spriteProg, "uSpriteTex"), 0)

        // 2. Volumetric Sky Clouds
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        val cloudCount = if (quality == GraphicsQuality.LOW) 4 else 8
        for (i in 0 until cloudCount) {
            val drift = ((snap.elapsedSeconds * 1.4f + i * 38f) % 280f) - 140f
            val cx = drift
            val cy = 26f + (i % 3) * 8f
            val cz = 140f + (i % 2) * 35f
            val tint = if (snap.trackId == TrackId.CITY_EXPRESSWAY) 0.42f else if (snap.trackId == TrackId.MOUNTAIN_ROAD) 0.96f else 0.98f
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), tint, tint * 0.97f, tint * 0.95f, 0.46f)
            drawBillboardAt(quad, cx, cy, cz, 44f + (i % 3) * 14f, 12f + (i % 2) * 4f)
        }

        // 3. Drift Skid Marks on Curved Asphalt
        for (i in 0 until snap.skidCount) {
            val zM = engineZToMeters(snap.skidZ[i])
            if (zM < -4f || zM > 140f) continue
            val cx = RaceEngine.roadCurveOffsetX(snap.distanceMeters, zM.coerceAtLeast(0f))
            val cy = RaceEngine.roadHillOffsetY(snap.distanceMeters, zM.coerceAtLeast(0f))
            val sx = cx + snap.skidX[i] * RaceEngine.ROAD_WORLD_HALF_WIDTH
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), 0.04f, 0.04f, 0.05f, snap.skidAlpha[i] * 0.85f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sx, cy + 0.03f, zM)
            Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.36f, 0.95f, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(spriteProg, "uMvp"), 1, false, mvpMatrix, 0)
            quad.draw()
        }

        // 4. Particles (Smoke, Dust, Curb Sparks, Nitro Afterburner, Crash Fire/Smoke)
        for (i in 0 until snap.particleCount) {
            val kind = ParticleKind.entries[snap.particleKind[i].coerceIn(0, ParticleKind.entries.lastIndex)]
            val isAdditive = kind == ParticleKind.SPARK || kind == ParticleKind.NITRO_FLAME
            if (isAdditive) {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            } else {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            }
            val c = snap.particleColor[i]
            val r = ((c shr 16) and 0xFF) / 255f
            val g = ((c shr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            val a = snap.particleAlpha[i] * if (isAdditive) 0.95f else 0.65f
            val sz = (snap.particleSize[i] * 0.085f).coerceIn(0.18f, 2.2f) * (1.35f - snap.particleAlpha[i] * 0.35f)
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), r, g, b, a)
            drawBillboardAt(quad, snap.particleX[i], snap.particleY[i], snap.particleZ[i], sz, sz)
        }

        // 5. Light Rain Streaks (City Expressway)
        if (snap.trackId == TrackId.CITY_EXPRESSWAY && snap.rainActive) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            val drops = if (quality == GraphicsQuality.LOW) 18 else 36
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), 0.78f, 0.84f, 0.92f, 0.35f)
            for (i in 0 until drops) {
                val rx = (((i * 73 + (snap.elapsedSeconds * 35f).toInt()) % 100) / 100f * 2f - 1f) * 1.15f
                val ry = 1f - (((i * 41 + (snap.elapsedSeconds * 165f).toInt()) % 100) / 100f * 2f)
                Matrix.setIdentityM(mvpMatrix, 0)
                Matrix.translateM(mvpMatrix, 0, rx, ry, 0f)
                Matrix.rotateM(mvpMatrix, 0, -10f, 0f, 0f, 1f)
                Matrix.scaleM(mvpMatrix, 0, 0.008f, 0.09f, 1f)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(spriteProg, "uMvp"), 1, false, mvpMatrix, 0)
                quad.draw()
            }
        }

        // 6. Sun Lens Flare & Radial Speed Lines on Nitro/High Speed
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        if (snap.trackId != TrackId.CITY_EXPRESSWAY && quality != GraphicsQuality.LOW) {
            val sx = if (snap.trackId == TrackId.MOUNTAIN_ROAD) 0.18f else 0.42f
            val sy = if (snap.trackId == TrackId.MOUNTAIN_ROAD) 0.38f else 0.56f
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), sunColor[0], sunColor[1], sunColor[2], 0.22f)
            drawScreenQuad(quad, sx, sy, 0.48f, 0.48f, 0f)
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), 1f, 0.85f, 0.55f, 0.12f)
            drawScreenQuad(quad, sx * 0.35f, sy * 0.35f, 0.16f, 0.16f, 0f)
            drawScreenQuad(quad, -sx * 0.28f, -sy * 0.22f, 0.24f, 0.24f, 0f)
        }

        if (snap.nitroZoom > 0.05f || snap.speedKmh > 225f) {
            val streakAlpha = (snap.nitroZoom * 0.45f + ((snap.speedKmh - 225f) / 180f).coerceIn(0f, 0.22f)).coerceIn(0f, 0.55f)
            val lines = if (quality == GraphicsQuality.LOW) 8 else 16
            GLES30.glUniform4f(GLES30.glGetUniformLocation(spriteProg, "uColor"), 0.92f, 0.96f, 1.0f, streakAlpha)
            for (i in 0 until lines) {
                val ang = (i.toFloat() / lines) * 360f + (snap.elapsedSeconds * 18f % 22.5f)
                val rad = ang * (PI.toFloat() / 180f)
                val dist = 0.68f + ((i * 37 + (snap.elapsedSeconds * 12f).toInt()) % 10) * 0.03f
                val px = cos(rad) * dist
                val py = sin(rad) * dist
                drawScreenQuad(quad, px, py, 0.012f, 0.36f, ang - 90f)
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun runPostProcessing(quality: GraphicsQuality) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glBindVertexArray(quadVao)

        // Pass 1 & 2: Separable Bright-Pass Gaussian Blur for Soft Bloom
        GLES30.glUseProgram(blurProg)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboA)
        GLES30.glViewport(0, 0, bloomW, bloomH)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(blurProg, "uSourceTex"), 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(blurProg, "uTexelOffset"), 1.6f / bloomW, 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(blurProg, "uIsFirstPass"), 1f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFboB)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexA)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(blurProg, "uTexelOffset"), 0f, 1.6f / bloomH)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(blurProg, "uIsFirstPass"), 0f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // Pass 3: Final Composite to Screen (Bloom + ACES Grading + Heat Haze + Radial Nitro Blur + Vignette + FXAA)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)
        GLES30.glUseProgram(compositeProg)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(compositeProg, "uSceneTex"), 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTexB)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(compositeProg, "uBloomTex"), 1)

        GLES30.glUniform2f(GLES30.glGetUniformLocation(compositeProg, "uTexelSize"), 1f / fboWidth, 1f / fboHeight)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uTime"), snap.elapsedSeconds)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uBloomStrength"), if (quality == GraphicsQuality.HIGH) 0.55f else 0.35f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uNitroBlur"), snap.nitroZoom)
        val heatHaze = if (snap.trackId != TrackId.CITY_EXPRESSWAY && snap.speedKmh > 195f && quality == GraphicsQuality.HIGH) {
            ((snap.speedKmh - 195f) / 140f).coerceIn(0f, 1f)
        } else 0f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uHeatHaze"), heatHaze)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uSaturation"), if (snap.trackId == TrackId.CITY_EXPRESSWAY) 0.94f else 1.08f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uContrast"), 1.05f)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(compositeProg, "uColorGradeTint"), 1, colorGradeTint, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(compositeProg, "uVignetteStrength"), 0.34f + snap.nitroZoom * 0.22f)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawMeshAt(
        mesh: GlMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float, scale: Float,
        r: Float, g: Float, b: Float
    ) {
        GLES30.glUniform3f(GLES30.glGetUniformLocation(pbrProg, "uBaseColor"), r, g, b)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (abs(yawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (abs(scale - 1f) > 0.001f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pbrProg, "uMvp"), 1, false, mvpMatrix, 0)
        mesh.draw()
    }

    private fun drawBillboardAt(quad: GlMesh, x: Float, y: Float, z: Float, w: Float, h: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, w, h, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(spriteProg, "uMvp"), 1, false, mvpMatrix, 0)
        quad.draw()
    }

    private fun drawScreenQuad(quad: GlMesh, ndcX: Float, ndcY: Float, w: Float, h: Float, rotDeg: Float) {
        Matrix.setIdentityM(mvpMatrix, 0)
        Matrix.translateM(mvpMatrix, 0, ndcX, ndcY, 0f)
        if (abs(rotDeg) > 0.01f) Matrix.rotateM(mvpMatrix, 0, rotDeg, 0f, 0f, 1f)
        Matrix.scaleM(mvpMatrix, 0, w, h, 1f)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(spriteProg, "uMvp"), 1, false, mvpMatrix, 0)
        quad.draw()
    }

    private fun setSharedLightingUniforms(prog: Int) {
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uCamPos"), 1, camPos, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uSunDir"), 1, sunDir, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uSunColor"), 1, sunColor, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uSkyTop"), 1, skyTop, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uSkyHorizon"), 1, skyHorizon, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(prog, "uFogColor"), 1, fogColor, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uFogDensity"), fogDensity)
    }

    private fun engineZToMeters(zNorm: Float): Float {
        // Maps normalized RaceEngine depth [0..PLAYER_Z..1.18] cleanly to 3D meters [165m .. 0m .. -20m]
        return (RaceEngine.PLAYER_Z - zNorm) * 192f
    }

    private fun initSkyCube() {
        val verts = floatArrayOf(
            -1f,  1f, -1f, -1f, -1f, -1f,  1f, -1f, -1f,  1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f, -1f,
            -1f, -1f,  1f, -1f, -1f, -1f, -1f,  1f, -1f, -1f,  1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f,
             1f, -1f, -1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f, -1f, -1f,
            -1f, -1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f, -1f, -1f,  1f,
            -1f,  1f, -1f,  1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f,  1f, -1f,  1f, -1f,
            -1f, -1f, -1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f, -1f, -1f, -1f, -1f,  1f,  1f, -1f,  1f
        )
        val vaos = IntArray(1); val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        skyCubeVao = vaos[0]; skyCubeVbo = vbos[0]
        val buf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(verts)
        buf.position(0)
        GLES30.glBindVertexArray(skyCubeVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyCubeVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun initFullscreenQuad() {
        val verts = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )
        val vaos = IntArray(1); val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        quadVao = vaos[0]; quadVbo = vbos[0]
        val buf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(verts)
        buf.position(0)
        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
        GLES30.glBindVertexArray(0)
    }

    private fun initDynamicRoadBuffers() {
        val stripPairs = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9) // 5 ribbons across slice (left ground, left curb, road, right curb, right ground)
        val idxList = ArrayList<Short>(roadSlices * 5 * 6)
        for (s in 0 until roadSlices) {
            val base0 = s * vertsPerSlice
            val base1 = (s + 1) * vertsPerSlice
            for (r in 0 until 5) {
                val c0 = stripPairs[r * 2]
                val c1 = stripPairs[r * 2 + 1]
                val a = (base0 + c0).toShort()
                val b = (base0 + c1).toShort()
                val c = (base1 + c1).toShort()
                val d = (base1 + c0).toShort()
                idxList.add(a); idxList.add(b); idxList.add(c)
                idxList.add(a); idxList.add(c); idxList.add(d)
            }
        }
        val idxArr = ShortArray(idxList.size) { idxList[it] }
        roadIndexCount = idxArr.size
        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(idxArr.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(idxArr)
        iBuf.position(0)

        val vaos = IntArray(1); val vbos = IntArray(1); val ebos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0); GLES30.glGenBuffers(1, vbos, 0); GLES30.glGenBuffers(1, ebos, 0)
        roadVao = vaos[0]; roadVbo = vbos[0]; roadEbo = ebos[0]

        GLES30.glBindVertexArray(roadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, roadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, roadVertData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, roadEbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxArr.size * 2, iBuf, GLES30.GL_STATIC_DRAW)
        bindInterleavedAttributes()
        GLES30.glBindVertexArray(0)
    }

    private fun initDynamicRailBuffers() {
        val idxList = ArrayList<Short>(roadSlices * 2 * 6)
        for (s in 0 until roadSlices) {
            val b0 = s * 4
            val b1 = (s + 1) * 4
            // Left rail (0..1) and Right rail (2..3)
            for (r in 0..1) {
                val o = r * 2
                idxList.add((b0 + o).toShort()); idxList.add((b0 + o + 1).toShort()); idxList.add((b1 + o + 1).toShort())
                idxList.add((b0 + o).toShort()); idxList.add((b1 + o + 1).toShort()); idxList.add((b1 + o).toShort())
            }
        }
        val idxArr = ShortArray(idxList.size) { idxList[it] }
        railIndexCount = idxArr.size
        val iBuf = ByteBuffer.allocateDirect(idxArr.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(idxArr)
        iBuf.position(0)

        val vaos = IntArray(1); val vbos = IntArray(1); val ebos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0); GLES30.glGenBuffers(1, vbos, 0); GLES30.glGenBuffers(1, ebos, 0)
        railVao = vaos[0]; railVbo = vbos[0]; railEbo = ebos[0]

        GLES30.glBindVertexArray(railVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, railVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, railVertData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, railEbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxArr.size * 2, iBuf, GLES30.GL_STATIC_DRAW)
        bindInterleavedAttributes()
        GLES30.glBindVertexArray(0)
    }

    private fun initOceanMesh() {
        val mb = MeshBuilder(64)
        val x0 = 9.5f; val x1 = 220f
        val z0 = -12f; val z1 = 230f
        val a = mb.addVertex(x0, 0f, z0, 0f, 1f, 0f, 0f, 0f, 0f)
        val b = mb.addVertex(x1, 0f, z0, 0f, 1f, 0f, 16f, 0f, 0f)
        val c = mb.addVertex(x1, 0f, z1, 0f, 1f, 0f, 16f, 20f, 0f)
        val d = mb.addVertex(x0, 0f, z1, 0f, 1f, 0f, 0f, 20f, 0f)
        mb.addQuad(a, b, c, d)
        val cpu = mb.buildCpuMesh()
        oceanIndexCount = cpu.indices.size

        val vBuf = ByteBuffer.allocateDirect(cpu.vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(cpu.vertices)
        vBuf.position(0)
        val iBuf = ByteBuffer.allocateDirect(cpu.indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(cpu.indices)
        iBuf.position(0)

        val vaos = IntArray(1); val vbos = IntArray(1); val ebos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0); GLES30.glGenBuffers(1, vbos, 0); GLES30.glGenBuffers(1, ebos, 0)
        oceanVao = vaos[0]; oceanVbo = vbos[0]; oceanEbo = ebos[0]

        GLES30.glBindVertexArray(oceanVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, oceanVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, cpu.vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, oceanEbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, cpu.indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)
        bindInterleavedAttributes()
        GLES30.glBindVertexArray(0)
    }

    private fun bindInterleavedAttributes() {
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 8 * 4)
    }
}
