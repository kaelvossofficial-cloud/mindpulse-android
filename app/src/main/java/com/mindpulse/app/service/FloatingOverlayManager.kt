package com.mindpulse.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.mindpulse.app.MainActivity
import com.mindpulse.app.domain.model.NeuroState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class FloatingOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager: WindowManager?
        get() = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var pillRoot: LinearLayout? = null
    private var pillDot: View? = null
    private var pillLabel: TextView? = null
    private var pillProgressFill: View? = null
    private var pillProgressTrack: FrameLayout? = null
    private var pillLayoutParams: WindowManager.LayoutParams? = null

    private var lastDisplayedCount: Int = -1
    private var savedX: Int? = null
    private var savedY: Int? = null

    private var speedBumpContainer: LinearLayout? = null
    private var speedBumpText: TextView? = null

    private val hidePillRunnable = Runnable { detachPillInternal() }
    private val dismissSpeedBumpRunnable = Runnable { hideSpeedBumpBannerInternal() }

    fun showOrUpdatePill(count: Int, limit: Int, state: NeuroState) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            val wasFreshlyAttached = ensurePillAttached()
            val countIncreased = !wasFreshlyAttached && lastDisplayedCount >= 0 && count > lastDisplayedCount
            lastDisplayedCount = count
            updatePillAppearance(count, limit, state, animatePop = countIncreased)
        }
    }

    fun showTestPill(count: Int, limit: Int, state: NeuroState, durationMs: Long = 10_000L) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            ensurePillAttached()
            lastDisplayedCount = count
            updatePillAppearance(count, limit, state, animatePop = true)
            mainHandler.postDelayed(hidePillRunnable, durationMs)
        }
    }

    fun scheduleHidePill(delayMs: Long = 1600L) {
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.postDelayed(hidePillRunnable, delayMs)
        }
    }

    fun hidePillImmediately() {
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            detachPillInternal()
        }
    }

    fun showSpeedBumpBanner(consecutiveReels: Int) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            mainHandler.removeCallbacks(dismissSpeedBumpRunnable)
            ensureSpeedBumpAttached()
            speedBumpText?.text = "$consecutiveReels reels in a row • Take a 5s breath"
            mainHandler.postDelayed(dismissSpeedBumpRunnable, 5000L)
        }
    }

    fun dismissAll() {
        hidePillImmediately()
        mainHandler.post { hideSpeedBumpBannerInternal() }
    }

    private fun detachPillInternal() {
        val view = pillRoot
        if (view != null) {
            if (view.isAttachedToWindow) {
                runCatching { windowManager?.removeViewImmediate(view) }
            }
        }
        pillRoot = null
        pillDot = null
        pillLabel = null
        pillProgressFill = null
        pillProgressTrack = null
        pillLayoutParams = null
        lastDisplayedCount = -1
    }

    private fun hideSpeedBumpBannerInternal() {
        mainHandler.removeCallbacks(dismissSpeedBumpRunnable)
        val view = speedBumpContainer
        if (view != null && view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        speedBumpContainer = null
        speedBumpText = null
    }

    private fun ensurePillAttached(): Boolean {
        val existing = pillRoot
        if (existing != null && existing.isAttachedToWindow) {
            return false
        }
        if (existing != null) {
            detachPillInternal()
        }
        val wm = windowManager ?: return false

        val metrics = context.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))

        val dot = View(context).apply {
            val size = dp(10)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(8)
            }
        }

        val label = TextView(context).apply {
            setTextColor(Color.parseColor("#111827"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(dot)
            addView(label)
        }

        val progressFill = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(8), dp(3))
        }

        val progressTrack = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3)
            ).apply {
                topMargin = dp(5)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(Color.parseColor("#E5E7EB"))
            }
            addView(progressFill)
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = dp(104)
            setPadding(dp(12), dp(8), dp(14), dp(7))
            elevation = dp(8).toFloat()
            background = pillBackground(Color.parseColor("#E5E7EB"))
            addView(topRow)
            addView(progressTrack)
        }

        val defaultX = (screenWidth - dp(124)).coerceAtLeast(dp(12))
        val defaultY = dp(128)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (savedX ?: defaultX).coerceIn(dp(8), (screenWidth - dp(112)).coerceAtLeast(dp(8)))
            y = (savedY ?: defaultY).coerceIn(dp(42), (screenHeight - dp(96)).coerceAtLeast(dp(42)))
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDrag = false

        container.setOnTouchListener { v, event ->
            val currentWidth = v.width.coerceAtLeast(dp(104))
            val currentHeight = v.height.coerceAtLeast(dp(44))
            val maxX = (screenWidth - currentWidth - dp(8)).coerceAtLeast(dp(8))
            val maxY = (screenHeight - currentHeight - dp(24)).coerceAtLeast(dp(42))

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDrag = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) {
                        isDrag = true
                    }
                    params.x = (initialX + dx).coerceIn(dp(8), maxX)
                    params.y = (initialY + dy).coerceIn(dp(42), maxY)
                    savedX = params.x
                    savedY = params.y
                    if (v.isAttachedToWindow) {
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDrag) {
                        val intent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(intent)
                    } else {
                        // Snap smoothly to nearest left or right horizontal edge
                        val centerX = params.x + currentWidth / 2
                        val targetX = if (centerX < screenWidth / 2) dp(12) else maxX
                        val startX = params.x
                        ValueAnimator.ofInt(startX, targetX).apply {
                            duration = 180L
                            addUpdateListener { anim ->
                                params.x = anim.animatedValue as Int
                                savedX = params.x
                                if (v.isAttachedToWindow) {
                                    runCatching { wm.updateViewLayout(v, params) }
                                }
                            }
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val attached = runCatching {
            wm.addView(container, params)
            pillRoot = container
            pillDot = dot
            pillLabel = label
            pillProgressFill = progressFill
            pillProgressTrack = progressTrack
            pillLayoutParams = params
        }.isSuccess

        return attached
    }

    private fun updatePillAppearance(
        count: Int,
        limit: Int,
        state: NeuroState,
        animatePop: Boolean
    ) {
        val stateColor = when (state) {
            NeuroState.FRESH -> Color.parseColor("#10B981")
            NeuroState.STRAINED -> Color.parseColor("#F59E0B")
            NeuroState.CRACKING -> Color.parseColor("#F97316")
            NeuroState.FRIED -> Color.parseColor("#EF4444")
        }

        pillLabel?.text = "$count / $limit"
        pillDot?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(stateColor)
        }
        pillRoot?.background = pillBackground(stateColor)

        val track = pillProgressTrack
        val fill = pillProgressFill
        if (track != null && fill != null) {
            val fraction = if (limit <= 0) 1f else (count.toFloat() / limit.toFloat()).coerceIn(0.06f, 1f)
            fill.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(stateColor)
            }
            val trackWidth = track.width.takeIf { it > 0 } ?: dp(78)
            val lp = fill.layoutParams
            lp.width = (trackWidth * fraction).toInt().coerceAtLeast(dp(6))
            fill.layoutParams = lp
        }

        val root = pillRoot
        if (animatePop && root != null && root.isAttachedToWindow) {
            root.animate().cancel()
            root.animate()
                .scaleX(1.12f)
                .scaleY(1.12f)
                .setDuration(110L)
                .setInterpolator(OvershootInterpolator(2f))
                .withEndAction {
                    if (root.isAttachedToWindow) {
                        root.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                    }
                }
                .start()
        }
    }

    private fun pillBackground(borderColor: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(22).toFloat()
            setColor(Color.parseColor("#FAFFFFFF"))
            setStroke(dp(1) + 1, borderColor)
        }

    private fun ensureSpeedBumpAttached() {
        val existing = speedBumpContainer
        if (existing != null && existing.isAttachedToWindow) return
        if (existing != null) hideSpeedBumpBannerInternal()
        val wm = windowManager ?: return

        val textView = TextView(context).apply {
            setTextColor(Color.parseColor("#111827"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            isSingleLine = true
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(12), dp(18), dp(12))
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#FFFBEB"))
                setStroke(dp(1), Color.parseColor("#F59E0B"))
            }
            addView(textView)
            setOnClickListener { hideSpeedBumpBannerInternal() }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(64)
        }

        runCatching {
            wm.addView(container, params)
            speedBumpContainer = container
            speedBumpText = textView
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
}
