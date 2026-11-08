package com.example.nullwave.ui.screen.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nullwave.R
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Screenshot of the screen behind the overlay, pre-blurred on the CPU by progressive halving.
 * [mid] (~1/4 res) is used for the lightly blurred outside area and the refracted glass rim,
 * [low] (~1/16 res) for the frosted glass body.
 */
class GlassBackdrop private constructor(val mid: Bitmap, val low: Bitmap) {
    companion object {
        private const val MID_MAX_WIDTH = 280
        private const val LOW_MAX_WIDTH = 72

        fun from(source: Bitmap): GlassBackdrop? {
            if (source.width <= 1 || source.height <= 1) return null
            // Halving with bilinear filtering averages 2x2 blocks, which gives a smooth blur without aliasing
            fun halveUntil(start: Bitmap, maxWidth: Int, keep: Bitmap): Bitmap {
                var current = start
                while (current.width > maxWidth && current.width > 2 && current.height > 2) {
                    val next = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
                    if (current !== keep && next !== current) current.recycle()
                    current = next
                }
                return current
            }
            val midCandidate = halveUntil(source, MID_MAX_WIDTH, keep = source)
            val mid = if (midCandidate === source) source.copy(Bitmap.Config.ARGB_8888, false) else midCandidate
            val low = halveUntil(mid, LOW_MAX_WIDTH, keep = mid)
            return GlassBackdrop(mid, low)
        }
    }
}

@Immutable
data class GlassShapeSpec(
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val halfWidth: Float = 0f,
    val halfHeight: Float = 0f,
    val cornerRadiusPx: Float = 0f,
    /** Tint mixed into the glass; alpha is the mix amount (0 = clear light glass) */
    val tint: Color = Color.Transparent
) {
    companion object {
        val Empty = GlassShapeSpec()

        fun fromRect(rect: Rect, cornerRadiusPx: Float, tint: Color = Color.Transparent): GlassShapeSpec {
            if (rect.width <= 1f || rect.height <= 1f) return Empty
            return GlassShapeSpec(
                centerX = rect.center.x,
                centerY = rect.center.y,
                halfWidth = rect.width * 0.5f,
                halfHeight = rect.height * 0.5f,
                cornerRadiusPx = cornerRadiusPx,
                tint = tint
            )
        }
    }
}

/**
 * OpenGL ES 2.0 light "liquid glass" renderer for [ReelsBlockOverlay]:
 * blurred backdrop outside, one refractive glass card with two nested glass buttons,
 * and a round glass bubble behind the mascot.
 * Renders only when its inputs change (no continuous loop).
 */
@Composable
internal fun LiquidGlassBackdrop(
    backdrop: GlassBackdrop?,
    displayWidth: Int,
    displayHeight: Int,
    progress: Float,
    card: GlassShapeSpec,
    button0: GlassShapeSpec,
    button1: GlassShapeSpec,
    avatar: GlassShapeSpec = GlassShapeSpec.Empty,
    modifier: Modifier = Modifier,
    onGlUnavailable: () -> Unit = {}
) {
    if (LocalInspectionMode.current) return
    AndroidView(
        factory = { context -> LiquidGlassTextureView(context, onGlUnavailable) },
        modifier = modifier,
        update = { view ->
            view.updateState(
                GlassFrame(
                    backdrop = backdrop,
                    displayWidth = displayWidth.toFloat(),
                    displayHeight = displayHeight.toFloat(),
                    progress = progress,
                    card = card,
                    button0 = button0,
                    button1 = button1,
                    avatar = avatar
                )
            )
        },
        onReset = null,
        onRelease = { it.release() }
    )
}

private data class GlassFrame(
    val backdrop: GlassBackdrop?,
    val displayWidth: Float,
    val displayHeight: Float,
    val progress: Float,
    val card: GlassShapeSpec,
    val button0: GlassShapeSpec,
    val button1: GlassShapeSpec,
    val avatar: GlassShapeSpec,
    val viewOffsetX: Float = 0f,
    val viewOffsetY: Float = 0f
)

private class LiquidGlassTextureView(
    context: Context,
    private val onFailure: () -> Unit
) : TextureView(context), TextureView.SurfaceTextureListener {

    private val fragmentShaderSource = context.resources
        .openRawResource(R.raw.liquid_glass)
        .bufferedReader()
        .use { it.readText() }

    private val density = context.resources.displayMetrics.density
    private val screenLoc = IntArray(2)
    private var renderer: LiquidGlassThread? = null
    private var released = false
    private var frame: GlassFrame? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun updateState(newFrame: GlassFrame) {
        if (released) return
        getLocationOnScreen(screenLoc)
        val positioned = newFrame.copy(viewOffsetX = screenLoc[0].toFloat(), viewOffsetY = screenLoc[1].toFloat())
        frame = positioned
        renderer?.submit(positioned)
    }

    fun release() {
        released = true
        renderer?.close()
        renderer = null
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (released) return
        renderer = LiquidGlassThread(surface, width, height, density, fragmentShaderSource) {
            post { if (!released) onFailure() }
        }.also { thread ->
            frame?.let { current ->
                getLocationOnScreen(screenLoc)
                thread.submit(current.copy(viewOffsetX = screenLoc[0].toFloat(), viewOffsetY = screenLoc[1].toFloat()))
            }
            thread.start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderer?.resize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        val thread = renderer ?: return true
        renderer = null
        thread.close()
        // The render thread releases the SurfaceTexture after EGL tear-down
        return false
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
}

private class LiquidGlassThread(
    private val texture: SurfaceTexture,
    @Volatile private var viewWidth: Int,
    @Volatile private var viewHeight: Int,
    private val density: Float,
    private val fragmentShader: String,
    private val onFailure: () -> Unit
) : Thread("NullWaveLiquidGlassGL") {

    private val lock = Object()
    private var alive = true
    private var dirty = false
    private var pending: GlassFrame? = null

    fun submit(frame: GlassFrame) {
        synchronized(lock) {
            pending = frame
            dirty = true
            lock.notifyAll()
        }
    }

    fun resize(width: Int, height: Int) {
        synchronized(lock) {
            viewWidth = width
            viewHeight = height
            dirty = true
            lock.notifyAll()
        }
    }

    fun close() {
        synchronized(lock) {
            alive = false
            lock.notifyAll()
        }
    }

    override fun run() {
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        var program = 0
        val textures = IntArray(2)

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }
            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize failed" }

            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val attributes = intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0, EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_NONE
            )
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0)
            context = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            check(context != EGL14.EGL_NO_CONTEXT)
            surface = EGL14.eglCreateWindowSurface(display, configs[0], texture, intArrayOf(EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(display, surface, surface, context))
            EGL14.eglSwapInterval(display, 1)

            val vertexShader = compileShader(
                GLES20.GL_VERTEX_SHADER,
                "attribute vec2 aPosition; void main(){ gl_Position = vec4(aPosition, 0.0, 1.0); }"
            )
            val pixelShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertexShader)
            GLES20.glAttachShader(program, pixelShader)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vertexShader)
            GLES20.glDeleteShader(pixelShader)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
            check(linkStatus[0] != 0) { GLES20.glGetProgramInfoLog(program) }
            GLES20.glUseProgram(program)

            val vertices = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vertices.put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).position(0)
            val aPosition = GLES20.glGetAttribLocation(program, "aPosition")
            GLES20.glEnableVertexAttribArray(aPosition)
            GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, vertices)

            GLES20.glGenTextures(2, textures, 0)
            for (id in textures) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }

            fun loc(name: String) = GLES20.glGetUniformLocation(program, name)
            val uResolution = loc("uResolution")
            val uViewSize = loc("uViewSize")
            val uViewOffset = loc("uViewOffset")
            val uDisplaySize = loc("uDisplaySize")
            val uDensity = loc("uDensity")
            val uProgress = loc("uProgress")
            val uHasBackdrop = loc("uHasBackdrop")
            val uTexMid = loc("uTexMid")
            val uTexLow = loc("uTexLow")
            val uMidTexel = loc("uMidTexel")
            val uLowTexel = loc("uLowTexel")
            val uCard = loc("uCard")
            val uCardRadius = loc("uCardRadius")
            val uBtn0 = loc("uBtn0")
            val uBtn0Radius = loc("uBtn0Radius")
            val uBtn0Tint = loc("uBtn0Tint")
            val uBtn1 = loc("uBtn1")
            val uBtn1Radius = loc("uBtn1Radius")
            val uBtn1Tint = loc("uBtn1Tint")
            val uAvatar = loc("uAvatar")
            val uAvatarTint = loc("uAvatarTint")

            GLES20.glUniform1i(uTexMid, 0)
            GLES20.glUniform1i(uTexLow, 1)

            var uploadedBackdrop: GlassBackdrop? = null
            var hasBackdrop = false

            while (true) {
                var nextFrame: GlassFrame? = null
                var vw = 1
                var vh = 1
                synchronized(lock) {
                    while (alive && (!dirty || pending == null)) lock.wait()
                    if (alive) {
                        dirty = false
                        vw = viewWidth.coerceAtLeast(1)
                        vh = viewHeight.coerceAtLeast(1)
                        nextFrame = pending
                    }
                }
                val frame = nextFrame ?: break

                if (frame.backdrop !== uploadedBackdrop) {
                    uploadedBackdrop = frame.backdrop
                    val bd = frame.backdrop
                    hasBackdrop = bd != null && !bd.mid.isRecycled && !bd.low.isRecycled
                    if (bd != null && hasBackdrop) {
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bd.mid, 0)
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[1])
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bd.low, 0)
                        GLES20.glUniform2f(uMidTexel, 1f / bd.mid.width, 1f / bd.mid.height)
                        GLES20.glUniform2f(uLowTexel, 1f / bd.low.width, 1f / bd.low.height)
                    }
                }

                // Render at up to 1080px on the longest edge; the glass is mostly low-frequency
                val scale = minOf(1f, 1080f / maxOf(vw, vh).toFloat())
                val renderW = (vw * scale).toInt().coerceAtLeast(1)
                val renderH = (vh * scale).toInt().coerceAtLeast(1)
                texture.setDefaultBufferSize(renderW, renderH)
                GLES20.glViewport(0, 0, renderW, renderH)
                GLES20.glClearColor(0f, 0f, 0f, 0f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[1])

                GLES20.glUniform2f(uResolution, renderW.toFloat(), renderH.toFloat())
                GLES20.glUniform2f(uViewSize, vw.toFloat(), vh.toFloat())
                GLES20.glUniform2f(uViewOffset, frame.viewOffsetX, frame.viewOffsetY)
                GLES20.glUniform2f(uDisplaySize, frame.displayWidth, frame.displayHeight)
                GLES20.glUniform1f(uDensity, density)
                GLES20.glUniform1f(uProgress, frame.progress.coerceIn(0f, 1f))
                GLES20.glUniform1i(uHasBackdrop, if (hasBackdrop) 1 else 0)

                setShape(uCard, uCardRadius, null, frame.card)
                setShape(uBtn0, uBtn0Radius, uBtn0Tint, frame.button0)
                setShape(uBtn1, uBtn1Radius, uBtn1Tint, frame.button1)
                val avatar = frame.avatar
                GLES20.glUniform4f(uAvatar, avatar.centerX, avatar.centerY, minOf(avatar.halfWidth, avatar.halfHeight), 0f)
                GLES20.glUniform4f(uAvatarTint, avatar.tint.red, avatar.tint.green, avatar.tint.blue, avatar.tint.alpha)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                check(EGL14.eglSwapBuffers(display, surface))
            }
        } catch (e: RuntimeException) {
            if (alive) {
                Log.w("LiquidGlassGL", "OpenGL liquid glass unavailable, using Compose fallback", e)
                onFailure()
            }
        } catch (_: InterruptedException) {
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                if (textures[0] != 0) GLES20.glDeleteTextures(2, textures, 0)
                if (program != 0) GLES20.glDeleteProgram(program)
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
            EGL14.eglReleaseThread()
            texture.release()
        }
    }

    private fun setShape(shapeLoc: Int, radiusLoc: Int, tintLoc: Int?, spec: GlassShapeSpec) {
        GLES20.glUniform4f(shapeLoc, spec.centerX, spec.centerY, spec.halfWidth, spec.halfHeight)
        GLES20.glUniform1f(radiusLoc, spec.cornerRadiusPx)
        if (tintLoc != null) {
            GLES20.glUniform4f(tintLoc, spec.tint.red, spec.tint.green, spec.tint.blue, spec.tint.alpha)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val message = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error(message)
        }
        return shader
    }
}
