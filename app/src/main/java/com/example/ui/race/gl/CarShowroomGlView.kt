package com.example.ui.race.gl

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.Matrix
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CarCustomization
import com.example.model.CarBodyStyle
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared 3D showroom TextureView rendering the exact same sculpted OpenGL ES 3.0 PBR car meshes
 * ([Car3DMeshFactory] + [RaceShaders.PBR_MESH_FRAG]) used in-race, ensuring 100% visual consistency
 * across Main Menu, Garage Showroom, and Race.
 */
@Composable
fun CarShowroomGlView(
    bodyStyle: CarBodyStyle,
    customization: CarCustomization,
    modifier: Modifier = Modifier,
    animateOrbit: Boolean = true,
    spinWheels: Boolean = false,
    cameraYawOffsetDeg: Float = 24f
) {
    val state = remember { ShowroomGlState() }
    state.bodyStyle = bodyStyle
    state.customization = customization
    state.animateOrbit = animateOrbit
    state.spinWheels = spinWheels
    state.cameraYawOffsetDeg = cameraYawOffsetDeg

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var renderThread: ShowroomRenderThread? = null

                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        renderThread = ShowroomRenderThread(st, w, h, state).also { it.start() }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        renderThread?.resize(w, h)
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        renderThread?.stopAndJoin()
                        renderThread = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier
    )
}

private class ShowroomGlState {
    @Volatile var bodyStyle: CarBodyStyle = CarBodyStyle.HATCH
    @Volatile var customization: CarCustomization = CarCustomization()
    @Volatile var animateOrbit: Boolean = true
    @Volatile var spinWheels: Boolean = false
    @Volatile var cameraYawOffsetDeg: Float = 24f
}

private class ShowroomRenderThread(
    private val surfaceTexture: SurfaceTexture,
    @Volatile private var width: Int,
    @Volatile private var height: Int,
    private val state: ShowroomGlState
) : Thread("ShowroomGlThread") {

    @Volatile private var running = true
    @Volatile private var sizeDirty = true

    fun resize(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        sizeDirty = true
    }

    fun stopAndJoin() {
        running = false
        runCatching { join(400) }
    }

    override fun run() {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var windowSurface: Surface? = null

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return

            val configSpec = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configSpec, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) return
            val config = configs[0] ?: return

            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0
            )
            if (context == EGL14.EGL_NO_CONTEXT) return

            windowSurface = Surface(surfaceTexture)
            eglSurface = EGL14.eglCreateWindowSurface(display, config, windowSurface, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return
            if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) return

            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glDepthFunc(GLES30.GL_LEQUAL)
            GLES30.glDisable(GLES30.GL_CULL_FACE)

            val prog = GlShaderCompiler.buildProgram(RaceShaders.PBR_MESH_VERT, RaceShaders.PBR_MESH_FRAG)
            val bodies = HashMap<CarBodyStyle, GlMesh>()
            val spoilers = HashMap<SpoilerStyle, GlMesh>()
            val wheelsL = HashMap<RimStyle, GlMesh>()
            val wheelsR = HashMap<RimStyle, GlMesh>()
            for (s in CarBodyStyle.entries) bodies[s] = Car3DMeshFactory.buildPlayerCarBody(s).uploadToGpu()
            for (sp in SpoilerStyle.entries) spoilers[sp] = Car3DMeshFactory.buildSpoilerMesh(sp, 0.97f).uploadToGpu()
            for (r in RimStyle.entries) {
                wheelsL[r] = Car3DMeshFactory.buildWheelMesh(r, rightSide = false).uploadToGpu()
                wheelsR[r] = Car3DMeshFactory.buildWheelMesh(r, rightSide = true).uploadToGpu()
            }

            val proj = FloatArray(16)
            val view = FloatArray(16)
            val vp = FloatArray(16)
            val carModel = FloatArray(16)
            val model = FloatArray(16)
            val mvp = FloatArray(16)
            val tmp = FloatArray(16)

            val startNs = System.nanoTime()
            while (running) {
                val frameStartNs = System.nanoTime()
                val elapsed = (frameStartNs - startNs) / 1_000_000_000f

                if (sizeDirty) {
                    sizeDirty = false
                    GLES30.glViewport(0, 0, width, height)
                }

                GLES30.glClearColor(0f, 0f, 0f, 0f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

                val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
                Matrix.perspectiveM(proj, 0, 38f, aspect, 0.2f, 40f)

                val baseAngle = if (state.animateOrbit) {
                    (state.cameraYawOffsetDeg + elapsed * 24f) * (Math.PI.toFloat() / 180f)
                } else {
                    state.cameraYawOffsetDeg * (Math.PI.toFloat() / 180f)
                }
                val camDist = if (aspect > 1.25f) 5.8f else 6.5f
                val camX = sin(baseAngle) * camDist
                val camZ = cos(baseAngle) * camDist
                val camY = 1.62f

                Matrix.setLookAtM(view, 0, camX, camY, camZ, 0f, 0.56f, 0f, 0f, 1f, 0f)
                Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

                val bodyStyle = state.bodyStyle
                val custom = state.customization
                val dim = Car3DMeshFactory.dimensionsFor(bodyStyle)

                GLES30.glUseProgram(prog)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uCamPos"), camX, camY, camZ)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uSunDir"), 0.55f, 0.78f, 0.45f)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uSunColor"), 1.0f, 0.98f, 0.94f)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uSkyTop"), 0.45f, 0.62f, 0.85f)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uSkyHorizon"), 0.85f, 0.89f, 0.94f)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uFogColor"), 0f, 0f, 0f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uFogDensity"), 0f)

                val paint = custom.paint.baseColor
                val rim = custom.rim.rimColor
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uBaseColor"), paint.red, paint.green, paint.blue)
                GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uRimColor"), rim.red, rim.green, rim.blue)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uIsMatte"), if (custom.paint.isMatte) 1f else 0f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uBrakeBoost"), 0.35f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uHeadlightOn"), 0.95f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uEmissiveMult"), 1.05f)
                GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uAlpha"), 1f)

                Matrix.setIdentityM(carModel, 0)
                if (!state.animateOrbit) {
                    Matrix.rotateM(carModel, 0, sin(elapsed * 1.4f) * 3.5f, 0f, 1f, 0f)
                }
                Matrix.multiplyMM(mvp, 0, vp, 0, carModel, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uModel"), 1, false, carModel, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
                bodies[bodyStyle]?.draw()

                spoilers[custom.spoiler]?.let { sp ->
                    Matrix.setIdentityM(tmp, 0)
                    Matrix.translateM(tmp, 0, 0f, dim.spoilerY, dim.spoilerZ)
                    Matrix.multiplyMM(model, 0, carModel, 0, tmp, 0)
                    Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uModel"), 1, false, model, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
                    sp.draw()
                }

                val spinDeg = if (state.spinWheels) (elapsed * 320f) % 360f else 0f
                val r = dim.wheelRadius
                val wPos = arrayOf(
                    floatArrayOf(-dim.trackHalfWidth, r, dim.wheelBaseFrontZ, -1f),
                    floatArrayOf(dim.trackHalfWidth, r, dim.wheelBaseFrontZ, 1f),
                    floatArrayOf(-dim.trackHalfWidth, r, dim.wheelBaseRearZ, -1f),
                    floatArrayOf(dim.trackHalfWidth, r, dim.wheelBaseRearZ, 1f)
                )
                for (wp in wPos) {
                    val isRight = wp[3] > 0f
                    val wm = (if (isRight) wheelsR[custom.rim] else wheelsL[custom.rim]) ?: continue
                    Matrix.setIdentityM(tmp, 0)
                    Matrix.translateM(tmp, 0, wp[0], wp[1], wp[2])
                    if (spinDeg != 0f) Matrix.rotateM(tmp, 0, spinDeg, 1f, 0f, 0f)
                    Matrix.scaleM(tmp, 0, r, r, r)
                    Matrix.multiplyMM(model, 0, carModel, 0, tmp, 0)
                    Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uModel"), 1, false, model, 0)
                    GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
                    wm?.draw()
                }

                EGL14.eglSwapBuffers(display, eglSurface)

                val elapsedMs = (System.nanoTime() - frameStartNs) / 1_000_000L
                val sleepMs = (16L - elapsedMs).coerceAtLeast(2L)
                sleep(sleepMs)
            }
        } catch (_: Throwable) {
            // Gracefully ignore EGL/thread shutdown issues
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
            windowSurface?.release()
        }
    }
}
