package com.example.nullwave.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.GLES20
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors as C
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal enum class StreakFlameTier(val start: Int, val accent: Color, val edge: Color, val body: Color, val core: Color) {
    QUIET(0, C.Muted, C.Outline, C.Muted, C.White),
    MINT(1, C.Green, Color(0xFF18BFA2), C.Green, Color(0xFFE5FFF3)),
    BLUE(7, C.Blue, Color(0xFF427BEA), Color(0xFF65CAFF), Color(0xFFE0F8FF)),
    CORAL(30, C.Coral, Color(0xFFE46F91), Color(0xFFFFB995), Color(0xFFFFF1CB)),
    AURORA(90, Color(0xFFC7B8F5), Color(0xFF865EEA), Color(0xFFADBFFF), Color(0xFFFFDAF0));

    companion object {
        fun forDays(days: Int?): StreakFlameTier = entries.lastOrNull { it.start <= (days ?: 0) } ?: QUIET
    }
}

/** OpenGL ES 2 flame. TextureView keeps transparency and clipping inside Compose scrolling. */
@Composable
internal fun StreakFlame(tier: StreakFlameTier, modifier: Modifier = Modifier) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var visible by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    if (LocalInspectionMode.current || unavailable) {
        val preview = when (tier) {
            StreakFlameTier.BLUE -> R.drawable.streak_flame_blue
            StreakFlameTier.CORAL -> R.drawable.streak_flame_coral
            StreakFlameTier.AURORA -> R.drawable.streak_flame_aurora
            else -> R.drawable.streak_flame_preview
        }
        Image(painterResource(preview), null, modifier,
            colorFilter = if (tier == StreakFlameTier.QUIET) ColorFilter.tint(C.Muted) else null)
    } else {
        AndroidView(
            factory = { context -> FlameTextureView(context) { unavailable = true } },
            modifier = modifier.onGloballyPositioned {
                val bounds = it.boundsInWindow()
                visible = bounds.width > 0f && bounds.height > 0f
            },
            update = { it.configure(tier, visible && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && tier != StreakFlameTier.QUIET &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled())) },
            onReset = null,
            onRelease = { it.release() }
        )
    }
}

private class FlameTextureView(context: Context, private val onFailure: () -> Unit) : TextureView(context), TextureView.SurfaceTextureListener {
    private val shader = context.resources.openRawResource(R.raw.streak_flame).bufferedReader().use { it.readText() }
    private var renderer: FlameThread? = null
    private var tier = StreakFlameTier.QUIET
    private var running = false
    private var released = false

    init {
        isOpaque = false
        surfaceTextureListener = this
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun configure(tier: StreakFlameTier, running: Boolean) {
        if (released || (this.tier == tier && this.running == running)) return
        this.tier = tier
        this.running = running
        renderer?.configure(tier, running)
    }

    fun release() {
        released = true
        renderer?.close()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (released) return
        renderer = FlameThread(surface, width, height, shader) {
            post { if (!released) onFailure() }
        }.also { it.configure(tier, running); it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderer?.resize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        val thread = renderer ?: return true
        renderer = null
        thread.close()
        // The render thread releases this texture after tear-down to avoid EGL lifecycle leaks.
        return false
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
}

private class FlameThread(
    private val texture: SurfaceTexture,
    @Volatile private var width: Int,
    @Volatile private var height: Int,
    private val fragment: String,
    private val onFailure: () -> Unit
) : Thread("NullWaveFlameThread") {
    private val lock = Object()
    @Volatile private var running = false
    @Volatile private var alive = true
    @Volatile private var dirty = true
    @Volatile private var tier = StreakFlameTier.QUIET

    fun configure(tier: StreakFlameTier, running: Boolean) {
        synchronized(lock) {
            this.tier = tier
            this.running = running
            this.dirty = true
            lock.notifyAll()
        }
    }

    fun resize(width: Int, height: Int) {
        this.width = width
        this.height = height
        synchronized(lock) {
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
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            check(context != EGL14.EGL_NO_CONTEXT)
            surface = EGL14.eglCreateWindowSurface(display, configs[0], texture, intArrayOf(EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(display, surface, surface, context))
            EGL14.eglSwapInterval(display, 1)
            val vertex = compile(GLES20.GL_VERTEX_SHADER, "attribute vec2 aPosition; void main(){gl_Position=vec4(aPosition,0.0,1.0);}")
            val pixel = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertex)
            GLES20.glAttachShader(program, pixel)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(pixel)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { GLES20.glGetProgramInfoLog(program) }
            GLES20.glUseProgram(program)
            val vertices = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vertices.put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).position(0)
            val position = GLES20.glGetAttribLocation(program, "aPosition")
            GLES20.glEnableVertexAttribArray(position)
            GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, vertices)
            val resolution = GLES20.glGetUniformLocation(program, "uResolution")
            val time = GLES20.glGetUniformLocation(program, "uTime")
            val edge = GLES20.glGetUniformLocation(program, "uEdge")
            val body = GLES20.glGetUniformLocation(program, "uBody")
            val core = GLES20.glGetUniformLocation(program, "uCore")
            val power = GLES20.glGetUniformLocation(program, "uPower")
            val started = SystemClock.uptimeMillis()
            while (alive) {
                synchronized(lock) {
                    while (alive && !running && !dirty) lock.wait()
                    dirty = false
                }
                if (!alive) break
                val scale = minOf(1f, 384f / maxOf(width, height))
                val w = (width * scale).toInt().coerceAtLeast(1)
                val h = (height * scale).toInt().coerceAtLeast(1)
                texture.setDefaultBufferSize(w, h)
                GLES20.glViewport(0, 0, w, h)
                GLES20.glUniform2f(resolution, w.toFloat(), h.toFloat())
                GLES20.glUniform1f(time, (SystemClock.uptimeMillis() - started) / 1000f)
                val colors = tier
                GLES20.glUniform3f(edge, colors.edge.red, colors.edge.green, colors.edge.blue)
                GLES20.glUniform3f(body, colors.body.red, colors.body.green, colors.body.blue)
                GLES20.glUniform3f(core, colors.core.red, colors.core.green, colors.core.blue)
                GLES20.glUniform1f(power, if (colors == StreakFlameTier.QUIET) 0.35f else 1f + colors.ordinal * 0.12f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                check(EGL14.eglSwapBuffers(display, surface))
                synchronized(lock) { if (alive && running && !dirty) lock.wait(16L) }
            }
        } catch (e: RuntimeException) {
            if (alive) { Log.w("NullWaveFlame", "OpenGL flame unavailable", e); onFailure() }
        } finally {
            if (program != 0) GLES20.glDeleteProgram(program)
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            EGL14.eglReleaseThread()
            texture.release()
        }
    }

    private fun compile(type: Int, source: String): Int {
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
