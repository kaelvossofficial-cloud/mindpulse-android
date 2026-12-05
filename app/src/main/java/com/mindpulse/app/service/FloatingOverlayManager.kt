package com.mindpulse.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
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

    private var pillContainer: LinearLayout? = null
    private var pillDot: View? = null
    private var pillLabel: TextView? = null
    private var pillLayoutParams: WindowManager.LayoutParams? = null

    private var speedBumpContainer: LinearLayout? = null
    private var speedBumpText: TextView? = null
    private val dismissSpeedBumpRunnable = Runnable { hideSpeedBumpBannerInternal() }

    fun showOrUpdatePill(count: Int, limit: Int, state: NeuroState) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            ensurePillAttached()
            updatePillAppearance(count, limit, state)
        }
    }

    fun hidePill() {
        mainHandler.post {
            pillContainer?.let { view ->
                runCatching { windowManager?.removeViewImmediate(view) }
            }
            pillContainer = null
            pillDot = null
            pillLabel = null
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
        hidePill()
        mainHandler.post { hideSpeedBumpBannerInternal() }
    }

    private fun hideSpeedBumpBannerInternal() {
        mainHandler.removeCallbacks(dismissSpeedBumpRunnable)
        speedBumpContainer?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        speedBumpContainer = null
        speedBumpText = null
    }

    private fun ensurePillAttached() {
        if (pillContainer != null) return
        val wm = windowManager ?: return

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
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(14), dp(8))
            elevation = dp(6).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#FFFFFF"))
                setStroke(dp(1), Color.parseColor("#E5E7EB"))
            }
            addView(dot)
            addView(label)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(16)
            y = dp(120)
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDrag = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDrag = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchStartX - event.rawX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) {
                        isDrag = true
                    }
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(dp(36))
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDrag) {
                        val intent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(intent)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, params)
            pillContainer = container
            pillDot = dot
            pillLabel = label
            pillLayoutParams = params
        }
    }

    private fun updatePillAppearance(count: Int, limit: Int, state: NeuroState) {
        pillLabel?.text = "$count / $limit"
        val dotColor = when (state) {
            NeuroState.FRESH -> Color.parseColor("#10B981")
            NeuroState.STRAINED -> Color.parseColor("#F59E0B")
            NeuroState.CRACKING -> Color.parseColor("#F97316")
            NeuroState.FRIED -> Color.parseColor("#EF4444")
        }
        pillDot?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotColor)
        }
    }

    private fun ensureSpeedBumpAttached() {
        if (speedBumpContainer != null) return
        val wm = windowManager ?: return

        val textView = TextView(context).apply {
            setTextColor(Color.parseColor("#111827"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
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
