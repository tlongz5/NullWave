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
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors as C
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal enum class StreakFlameTier(
    val start: Int,
    @param:StringRes val labelRes: Int,
    val accent: Color,
    val edge: Color,
    val body: Color,
    val core: Color
) {
    QUIET(0, R.string.streak_tier_quiet, Color(0xFF9FB2D6), Color(0xFF485E88), Color(0xFF7D95C4), Color(0xFFE8F0FF)),
    MINT(1, R.string.streak_tier_mint, C.Green, Color(0xFF18BFA2), C.Green, Color(0xFFE5FFF3)),
    BLUE(7, R.string.streak_tier_blue, C.Blue, Color(0xFF427BEA), Color(0xFF65CAFF), Color(0xFFE0F8FF)),
    CORAL(30, R.string.streak_tier_coral, C.Coral, Color(0xFFE46F91), Color(0xFFFFB995), Color(0xFFFFF1CB)),
    AURORA(90, R.string.streak_tier_aurora, Color(0xFFC7B8F5), Color(0xFF865EEA), Color(0xFFADBFFF), Color(0xFFFFDAF0));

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
            colorFilter = if (tier == StreakFlameTier.QUIET) ColorFilter.tint(tier.accent) else null)
    } else {
        AndroidView(
            factory = { context -> FlameTextureView(context) { unavailable = true } },
            modifier = modifier.onGloballyPositioned {
                val bounds = it.boundsInWindow()
                visible = bounds.width > 0f && bounds.height > 0f
            },
            update = { it.configure(tier, visible && lifecycle.isAtLeast(Lifecycle.State.RESUMED) &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled())) },
            onReset = null,
            onRelease = { it.release() }
        )
    }
}

@Composable
internal fun StreakFlamePreviewDialog(
    currentDays: Int,
    onDismiss: () -> Unit
) {
    val safeCurrentDays = currentDays.coerceAtLeast(0)
    var previewDays by remember { mutableIntStateOf(safeCurrentDays) }
    val tier = StreakFlameTier.forDays(previewDays)
    val unlocked = safeCurrentDays >= tier.start

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = C.Surface,
            contentColor = C.White,
            border = BorderStroke(1.dp, tier.accent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.streak_preview_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = C.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.streak_preview_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = C.Muted
                    )
                }

                // Live dark showcase stage showing both large & top-bar flame sizes
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = C.Navy,
                    border = BorderStroke(1.dp, C.Outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StreakFlame(
                            tier = tier,
                            modifier = Modifier.size(width = 104.dp, height = 140.dp)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = tier.edge.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, tier.accent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = stringResource(tier.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tier.accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (unlocked) C.Green else C.Muted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (unlocked) {
                                        stringResource(R.string.streak_preview_unlocked)
                                    } else {
                                        stringResource(R.string.streak_preview_locked_remaining, tier.start - safeCurrentDays)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) C.Green else C.Muted
                                )
                            }

                            Text(
                                text = stringResource(R.string.streak_preview_top_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = C.Muted.copy(alpha = 0.75f)
                            )

                            Surface(
                                shape = CircleShape,
                                color = tier.edge.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tier.accent.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    StreakFlame(
                                        tier = tier,
                                        modifier = Modifier.size(width = 24.dp, height = 32.dp)
                                    )
                                    Text(
                                        text = previewDays.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tier.core,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Tier milestone selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StreakFlameTier.entries.forEach { preset ->
                        val selected = tier == preset
                        val tierUnlocked = safeCurrentDays >= preset.start
                        Surface(
                            onClick = { previewDays = preset.start },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) preset.accent.copy(alpha = 0.22f) else C.Navy.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) preset.accent else C.Outline.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (preset.start == 0) "0" else "${preset.start}+",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) preset.accent else if (tierUnlocked) C.White else C.Muted,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(preset.labelRes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (selected) preset.accent else C.Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Interactive day scrubber
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FilledTonalIconButton(
                        onClick = { previewDays = (previewDays - 1).coerceAtLeast(0) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = C.Navy,
                            contentColor = C.White
                        )
                    ) {
                        Icon(Icons.Outlined.Remove, contentDescription = null)
                    }
                    Text(
                        text = stringResource(R.string.streak_preview_days_label, previewDays),
                        style = MaterialTheme.typography.titleMedium,
                        color = tier.accent,
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalIconButton(
                        onClick = { previewDays = (previewDays + 1).coerceAtMost(365) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = C.Navy,
                            contentColor = C.White
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                    }
                }

                Slider(
                    value = previewDays.coerceAtMost(120).toFloat(),
                    onValueChange = { previewDays = it.toInt() },
                    valueRange = 0f..120f,
                    colors = SliderDefaults.colors(
                        thumbColor = tier.accent,
                        activeTrackColor = tier.accent,
                        inactiveTrackColor = C.Outline.copy(alpha = 0.5f)
                    )
                )

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tier.accent,
                        contentColor = C.Navy
                    )
                ) {
                    Text(
                        text = stringResource(R.string.streak_preview_close),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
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
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_BLEND)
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
            var lastW = -1
            var lastH = -1
            while (alive) {
                synchronized(lock) {
                    while (alive && !running && !dirty) lock.wait()
                    dirty = false
                }
                if (!alive) break
                val frameStart = SystemClock.uptimeMillis()
                val scale = minOf(1f, 512f / maxOf(width, height).coerceAtLeast(1))
                val w = (width * scale).toInt().coerceAtLeast(1)
                val h = (height * scale).toInt().coerceAtLeast(1)
                if (w != lastW || h != lastH) {
                    texture.setDefaultBufferSize(w, h)
                    GLES20.glViewport(0, 0, w, h)
                    lastW = w
                    lastH = h
                }
                GLES20.glUniform2f(resolution, w.toFloat(), h.toFloat())
                GLES20.glUniform1f(time, (frameStart - started) / 1000f)
                val colors = tier
                GLES20.glUniform3f(edge, colors.edge.red, colors.edge.green, colors.edge.blue)
                GLES20.glUniform3f(body, colors.body.red, colors.body.green, colors.body.blue)
                GLES20.glUniform3f(core, colors.core.red, colors.core.green, colors.core.blue)
                GLES20.glUniform1f(power, if (colors == StreakFlameTier.QUIET) 0.65f else 1f + colors.ordinal * 0.14f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                check(EGL14.eglSwapBuffers(display, surface))
                val elapsed = SystemClock.uptimeMillis() - frameStart
                val sleepMs = (16L - elapsed).coerceAtLeast(0L)
                if (sleepMs > 0L) {
                    synchronized(lock) { if (alive && running && !dirty) lock.wait(sleepMs) }
                }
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
