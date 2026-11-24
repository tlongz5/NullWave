package com.example.nullwave.ui.screen.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.nullwave.R
import kotlin.math.abs
import kotlin.math.roundToInt

private const val COLOR_NAVY_FILL = 0xF21D263D.toInt() // OnboardingColors.Navy @ 95% alpha
private const val COLOR_GREEN = 0xFF94FF83.toInt()
private const val COLOR_BLUE = 0xFF79BAF2.toInt()
private const val COLOR_CORAL = 0xFFF6819D.toInt()

private const val ENTER_DURATION_MS = 320L
private const val EXIT_DURATION_MS = 240L
private const val BOUNCE_DURATION_MS = 260L
private const val FRAME_DELAY_MS = 16L

// Exact duration of ic_surprise.webp (30 frames = 2490ms) + small post-anim settle guard
private const val SURPRISE_ANIM_DURATION_MS = 2490L
private const val SURPRISE_COOLDOWN_AFTER_END_MS = 180L

@SuppressLint("ViewConstructor")
class ReelsCounterOverlayView(
    context: Context,
    private val onDragVertical: (Float) -> Unit = {},
    private val onExitFinished: () -> Unit = {},
    private val onTap: () -> Unit = {}
) : FrameLayout(context) {

    private val uiHandler = Handler(Looper.getMainLooper())
    private val enterInterpolator = DecelerateInterpolator(1.8f)
    private val exitInterpolator = LinearInterpolator()
    private val bounceInterpolator = OvershootInterpolator(2.2f)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // Pre-cached drawables to prevent repeated decoding/lag on main thread when user taps
    private val normalDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_reel_screen)
    private val surpriseDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_surprise)?.apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && this is AnimatedImageDrawable) {
            repeatCount = 0 // Play once per tap
        }
    }

    private val badgeBackground = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpF(999f)
        setColor(COLOR_NAVY_FILL)
        setStroke(dp(1.5f), COLOR_GREEN)
    }

    private val mascotView: ImageView
    private val badgeTextView: TextView

    private var enterProgress = 0f
    private var animStartProgress = 0f
    private var animTargetProgress = 1f
    private var animStartTimeMs = 0L
    private var animDurationMs = ENTER_DURATION_MS
    private var isAnimatingVisibility = false

    private var bounceStartTimeMs = 0L
    private var isAnimatingBounce = false

    // Surprise animation lock: blocks any new tap interaction until ic_surprise finishes playing
    private var isPlayingSurpriseAnim = false

    private var downRawY = 0f
    private var lastTouchRawY = 0f
    private var isDragging = false

    private val finishSurpriseRunnable = Runnable {
        completeSurpriseAnimation()
    }

    private val unlockSurpriseInteractionRunnable = Runnable {
        isPlayingSurpriseAnim = false
    }

    private val surpriseAnimCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        object : Animatable2.AnimationCallback() {
            override fun onAnimationEnd(drawable: Drawable?) {
                uiHandler.post { completeSurpriseAnimation() }
            }
        }
    } else {
        null
    }

    private val visibilityTickRunnable = object : Runnable {
        override fun run() {
            if (!isAnimatingVisibility) return
            val elapsed = (SystemClock.uptimeMillis() - animStartTimeMs).coerceAtLeast(0L)
            val rawFraction = if (animDurationMs <= 0L) 1f else (elapsed.toFloat() / animDurationMs).coerceIn(0f, 1f)
            val curved = if (animTargetProgress >= animStartProgress) {
                enterInterpolator.getInterpolation(rawFraction)
            } else {
                exitInterpolator.getInterpolation(rawFraction)
            }
            enterProgress = animStartProgress + (animTargetProgress - animStartProgress) * curved
            applyVisibilityTransform()

            if (rawFraction < 1f) {
                uiHandler.postDelayed(this, FRAME_DELAY_MS)
            } else {
                enterProgress = animTargetProgress
                isAnimatingVisibility = false
                applyVisibilityTransform()
                if (enterProgress <= 0f) {
                    onExitFinished()
                }
            }
        }
    }

    private val bounceTickRunnable = object : Runnable {
        override fun run() {
            if (!isAnimatingBounce) return
            val elapsed = (SystemClock.uptimeMillis() - bounceStartTimeMs).coerceAtLeast(0L)
            val fraction = (elapsed.toFloat() / BOUNCE_DURATION_MS).coerceIn(0f, 1f)
            val scale = 1.28f + (1.0f - 1.28f) * bounceInterpolator.getInterpolation(fraction)
            badgeTextView.scaleX = scale
            badgeTextView.scaleY = scale

            if (fraction < 1f) {
                uiHandler.postDelayed(this, FRAME_DELAY_MS)
            } else {
                isAnimatingBounce = false
                badgeTextView.scaleX = 1f
                badgeTextView.scaleY = 1f
            }
        }
    }

    init {
        clipChildren = false
        clipToPadding = false

        val containerWidth = dp(78f)
        val containerHeight = dp(86f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            surpriseDrawable is Animatable2 &&
            surpriseAnimCallback != null
        ) {
            surpriseDrawable.registerAnimationCallback(surpriseAnimCallback)
        }

        mascotView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(normalDrawable)
            translationX = dpF(4f)
            (drawable as? Animatable)?.start()
        }
        addView(
            mascotView,
            LayoutParams(containerWidth, containerHeight, Gravity.CENTER_VERTICAL or Gravity.END)
        )

        badgeTextView = TextView(context).apply {
            background = badgeBackground
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = dpF(6f)
            minWidth = dp(30f)
            minHeight = dp(30f)
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(null, 800, false)
            } else {
                Typeface.DEFAULT_BOLD
            }
            setTextColor(COLOR_GREEN)
            text = "0"
        }
        val badgeParams = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(4f)
            topMargin = dp(6f)
        }
        addView(badgeTextView, badgeParams)

        applyVisibilityTransform()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val exactW = MeasureSpec.makeMeasureSpec(dp(78f), MeasureSpec.EXACTLY)
        val exactH = MeasureSpec.makeMeasureSpec(dp(86f), MeasureSpec.EXACTLY)
        super.onMeasure(exactW, exactH)
    }

    fun updateState(viewed: Int, limit: Int, animateBounce: Boolean) {
        val safeLimit = limit.coerceAtLeast(1)
        val accentColor = when {
            viewed >= safeLimit * 0.9f -> COLOR_CORAL
            viewed >= safeLimit * 0.6f -> COLOR_BLUE
            else -> COLOR_GREEN
        }

        badgeTextView.text = viewed.toString()
        badgeTextView.setTextColor(accentColor)
        badgeBackground.setStroke(dp(1.5f), accentColor)
        badgeTextView.invalidate()

        if (animateBounce && viewed > 0) {
            startBounceAnimation()
        }
    }

    fun show() {
        (mascotView.drawable as? Animatable)?.start()
        wakeUpChoreographer()
        if (isAnimatingVisibility && animTargetProgress == 1f) return
        if (!isAnimatingVisibility && enterProgress >= 1f) {
            applyVisibilityTransform()
            return
        }
        startVisibilityAnimation(target = 1f, durationMs = ENTER_DURATION_MS)
    }

    fun hide() {
        if (isAnimatingVisibility && animTargetProgress == 0f) return
        if (!isAnimatingVisibility && enterProgress <= 0f) {
            onExitFinished()
            return
        }
        startVisibilityAnimation(target = 0f, durationMs = EXIT_DURATION_MS)
    }

    fun cleanup() {
        isAnimatingVisibility = false
        isAnimatingBounce = false
        isPlayingSurpriseAnim = false
        uiHandler.removeCallbacksAndMessages(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            surpriseDrawable is Animatable2 &&
            surpriseAnimCallback != null
        ) {
            surpriseDrawable.unregisterAnimationCallback(surpriseAnimCallback)
        }
        (normalDrawable as? Animatable)?.stop()
        (surpriseDrawable as? Animatable)?.stop()
    }

    /**
     * Plays ic_surprise.webp once and ignores all subsequent taps until the animation finishes
     * and returns to ic_reel_screen.webp.
     */
    private fun triggerSurpriseAnimation() {
        if (isPlayingSurpriseAnim || isAnimatingVisibility || surpriseDrawable == null) {
            return
        }
        isPlayingSurpriseAnim = true
        uiHandler.removeCallbacks(finishSurpriseRunnable)
        uiHandler.removeCallbacks(unlockSurpriseInteractionRunnable)

        (normalDrawable as? Animatable)?.stop()
        (surpriseDrawable as? Animatable)?.stop()

        mascotView.setImageDrawable(surpriseDrawable)
        (surpriseDrawable as? Animatable)?.start()
        wakeUpChoreographer()

        // Deterministic completion after the 30-frame WebP finishes (2490ms)
        uiHandler.postDelayed(finishSurpriseRunnable, SURPRISE_ANIM_DURATION_MS)
    }

    private fun completeSurpriseAnimation() {
        if (!isPlayingSurpriseAnim) return
        uiHandler.removeCallbacks(finishSurpriseRunnable)

        (surpriseDrawable as? Animatable)?.stop()
        if (normalDrawable != null && mascotView.drawable !== normalDrawable) {
            mascotView.setImageDrawable(normalDrawable)
        }
        (normalDrawable as? Animatable)?.start()
        wakeUpChoreographer()

        // Unlock tap interaction only after animation has fully finished and settled
        uiHandler.removeCallbacks(unlockSurpriseInteractionRunnable)
        uiHandler.postDelayed(unlockSurpriseInteractionRunnable, SURPRISE_COOLDOWN_AFTER_END_MS)
    }

    private fun startVisibilityAnimation(target: Float, durationMs: Long) {
        uiHandler.removeCallbacks(visibilityTickRunnable)
        animStartProgress = enterProgress
        animTargetProgress = target
        animStartTimeMs = SystemClock.uptimeMillis()
        animDurationMs = durationMs
        isAnimatingVisibility = true
        uiHandler.post(visibilityTickRunnable)
    }

    private fun startBounceAnimation() {
        uiHandler.removeCallbacks(bounceTickRunnable)
        bounceStartTimeMs = SystemClock.uptimeMillis()
        isAnimatingBounce = true
        uiHandler.post(bounceTickRunnable)
    }

    private fun applyVisibilityTransform() {
        val slideWidth = (if (width > 0) width else dp(78f)).toFloat()
        val clamped = enterProgress.coerceIn(0f, 1f)
        translationX = (1f - clamped) * slideWidth
        alpha = clamped
        invalidate()
    }

    private fun wakeUpChoreographer() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            post {
                if (isAttachedToWindow) {
                    runCatching {
                        viewTreeObserver.registerFrameCommitCallback {}
                    }
                    invalidate()
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawY = event.rawY
                lastTouchRawY = event.rawY
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val totalDeltaY = abs(event.rawY - downRawY)
                val stepDeltaY = event.rawY - lastTouchRawY
                if (isDragging || totalDeltaY > touchSlop) {
                    isDragging = true
                    if (abs(stepDeltaY) > 0.5f) {
                        lastTouchRawY = event.rawY
                        onDragVertical(stepDeltaY)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    // User tapped the counter view: play ic_surprise if not already locked in animation
                    triggerSurpriseAnimation()
                    onTap()
                }
                isDragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun dpF(value: Float): Float {
        return value * resources.displayMetrics.density
    }

    private fun dp(value: Float): Int {
        return dpF(value).roundToInt().coerceAtLeast(1)
    }
}
