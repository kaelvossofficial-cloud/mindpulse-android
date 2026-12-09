package com.mindpulse.app.service

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.mindpulse.app.MainActivity
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.toDrawableRes
import com.mindpulse.app.widget.AvatarBitmapRenderer
import com.mindpulse.app.widget.NeuroCoreBitmapRenderer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.EnumMap
import java.util.Locale
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class PillHudData(
    val todayCount: Int,
    val dailyLimit: Int,
    val neuroState: NeuroState,
    val displayName: String,
    val userAvatarId: AvatarId,
    val inviteCode: String,
    val friends: List<FriendRival> = emptyList(),
    val platformLabel: String = "Reels & Shorts",
    val todaySummary: DailySummary = DailySummary.empty(LocalDate.now().toString(), dailyLimit),
    val streakDays: Int = 1,
    val focusScore: Int = 100,
    val tomorrowLocked: Boolean = false,
    val freezeActive: Boolean = false
)

interface PillActionCallbacks {
    fun onSnoozePillHours(hours: Int)
    fun onOpenApp(startTab: String?)
    fun onShareInvite(inviteCode: String)
    fun onShareReceipt(summary: DailySummary)
    fun onToggleTomorrowLock(enable: Boolean)
    fun onToggleInstantFreeze()
}

private enum class PopupKind {
    HUB,
    HIDE_SHEET
}

private enum class PopupTab(val title: String) {
    METRICS("Metrics"),
    RECEIPT("Receipt"),
    BATTLES("Battles")
}

private data class LeaderboardRowData(
    val isYou: Boolean,
    val name: String,
    val avatarId: AvatarId,
    val count: Int
)

@Singleton
class FloatingOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var accessibilityServiceRef: WeakReference<AccessibilityService> = WeakReference(null)
    private val viewWindowManagers = WeakHashMap<View, WindowManager>()

    private fun activeOverlayContext(): Context = accessibilityServiceRef.get() ?: context

    private fun activeWindowManager(): WindowManager? =
        (accessibilityServiceRef.get()?.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)

    private fun overlayWindowType(): Int =
        if (accessibilityServiceRef.get() != null) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

    fun canShowLiveOverlay(): Boolean =
        accessibilityServiceRef.get() != null || Settings.canDrawOverlays(context)

    fun attachAccessibilityServiceContext(service: AccessibilityService) {
        mainHandler.post {
            val previous = accessibilityServiceRef.get()
            accessibilityServiceRef = WeakReference(service)
            if (previous != service && pillRoot != null) {
                detachPopupInternal()
                detachPillInternal()
                livePillActive = false
            }
        }
    }

    fun detachAccessibilityServiceContext(service: AccessibilityService) {
        mainHandler.post {
            if (accessibilityServiceRef.get() === service || accessibilityServiceRef.get() == null) {
                mainHandler.removeCallbacks(hidePillRunnable)
                mainHandler.removeCallbacks(previewReminderRunnable)
                detachPopupInternal()
                detachPillInternal()
                hideSpeedBumpBannerInternal()
                livePillActive = false
                isPreviewMode = false
                accessibilityServiceRef = WeakReference(null)
            }
        }
    }

    private val trackedPillViews = LinkedHashSet<View>()
    private val trackedPopupViews = LinkedHashSet<View>()
    private val trackedBannerViews = LinkedHashSet<View>()
    private val trackedReminderViews = LinkedHashSet<View>()

    private val neuroBitmapCache = EnumMap<NeuroState, Bitmap>(NeuroState::class.java)
    private val avatarBitmapCache = EnumMap<AvatarId, Bitmap>(AvatarId::class.java)

    private var pillRoot: FrameLayout? = null
    private var pillOrbFrame: FrameLayout? = null
    private var pillMascotImage: ImageView? = null
    private var pillCountBadge: TextView? = null
    private var pillLayoutParams: WindowManager.LayoutParams? = null
    private var idlePulseAnimator: ValueAnimator? = null
    private var isIncrementAnimating: Boolean = false
    private var lastRenderedNeuroState: NeuroState? = null

    private var popupRoot: View? = null
    private var speedBumpContainer: LinearLayout? = null
    private var speedBumpText: TextView? = null

    private var callbacks: PillActionCallbacks? = null
    private var currentHudData: PillHudData? = null
    private var lastDisplayedCount: Int = -1
    private var savedX: Int? = null
    private var savedY: Int? = null
    private var previewDurationMs: Long = DEFAULT_PREVIEW_DURATION_MS

    @Volatile
    private var livePillActive: Boolean = false

    @Volatile
    private var popupActive: Boolean = false

    private var isPreviewMode: Boolean = false
    private var activePopupKind: PopupKind? = null
    private var activeHubTab: PopupTab = PopupTab.METRICS

    private val hidePillRunnable = Runnable {
        detachPillInternal()
        if (!popupActive) {
            livePillActive = false
            isPreviewMode = false
        }
        Log.d(DETECTOR_LOG_TAG, "overlay=HIDDEN (reason=exit_debounce_or_preview_end)")
    }

    private val hideReminderRunnable = Runnable { hideReminderInternal() }
    private val previewReminderRunnable = Runnable {
        if (pillRoot != null && !popupActive) {
            showPillReminderInternal("Tap orb for Metrics & Bill • Hold to hide", isUrgent = false)
        }
    }
    private val dismissSpeedBumpRunnable = Runnable { hideSpeedBumpBannerInternal() }

    fun setCallbacks(callbacks: PillActionCallbacks) {
        this.callbacks = callbacks
    }

    fun isLivePillVisible(): Boolean = livePillActive

    fun isPopupVisible(): Boolean = popupActive

    fun showOrUpdateLivePill(data: PillHudData) {
        if (!canShowLiveOverlay()) return
        mainHandler.post {
            isPreviewMode = false
            livePillActive = true
            currentHudData = data
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.removeCallbacks(previewReminderRunnable)

            val wasFreshlyAttached = ensurePillAttached()
            val countIncreased = !wasFreshlyAttached &&
                lastDisplayedCount >= 0 &&
                data.todayCount > lastDisplayedCount
            lastDisplayedCount = data.todayCount
            updatePillAppearance(data, animatePop = countIncreased)

            if (popupActive && activePopupKind == PopupKind.HUB) {
                showHubPopupInternal(data, activeHubTab)
            }
        }
    }

    fun showTestPill(data: PillHudData, durationMs: Long = DEFAULT_PREVIEW_DURATION_MS) {
        if (!canShowLiveOverlay()) return
        mainHandler.post {
            isPreviewMode = true
            livePillActive = false
            previewDurationMs = durationMs
            currentHudData = data
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.removeCallbacks(previewReminderRunnable)

            ensurePillAttached()
            lastDisplayedCount = data.todayCount
            updatePillAppearance(data, animatePop = true)

            if (!popupActive) {
                mainHandler.postDelayed(previewReminderRunnable, 600L)
                mainHandler.postDelayed(hidePillRunnable, durationMs)
            }
        }
    }

    fun showPillReminder(message: String, isUrgent: Boolean = false) {
        if (!canShowLiveOverlay()) return
        mainHandler.post {
            if (pillRoot == null || popupActive) return@post
            showPillReminderInternal(message, isUrgent)
        }
    }

    fun scheduleHideLivePill(delayMs: Long = 400L) {
        mainHandler.post {
            if (isPreviewMode || popupActive) return@post
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.postDelayed(hidePillRunnable, delayMs)
        }
    }

    fun hideLivePillOnly() {
        mainHandler.post {
            if (isPreviewMode) return@post
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.removeCallbacks(previewReminderRunnable)
            detachPillInternal()
            livePillActive = false
        }
    }

    fun dismissLiveOverlays() {
        mainHandler.post {
            if (isPreviewMode) return@post
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.removeCallbacks(previewReminderRunnable)
            detachPopupInternal()
            detachPillInternal()
            livePillActive = false
        }
    }

    fun hidePillImmediately() {
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.removeCallbacks(previewReminderRunnable)
            detachPopupInternal()
            detachPillInternal()
            livePillActive = false
            isPreviewMode = false
        }
    }

    fun showSpeedBumpBanner(consecutiveReels: Int) {
        if (!canShowLiveOverlay()) return
        mainHandler.post {
            mainHandler.removeCallbacks(dismissSpeedBumpRunnable)
            ensureSpeedBumpAttached()
            speedBumpText?.text = "$consecutiveReels reels in a row • Take a 5s breath"
            mainHandler.postDelayed(dismissSpeedBumpRunnable, 5000L)
        }
    }

    fun dismissAll() {
        hidePillImmediately()
        mainHandler.post {
            hideSpeedBumpBannerInternal()
            hideReminderInternal()
        }
    }

    private fun applyDisplayCutoutFlags(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun safeAddView(wm: WindowManager, view: View, params: WindowManager.LayoutParams): Boolean {
        applyDisplayCutoutFlags(params)
        val primaryAdded = try {
            if (view.isAttachedToWindow) {
                false
            } else {
                wm.addView(view, params)
                viewWindowManagers[view] = wm
                true
            }
        } catch (e: WindowManager.BadTokenException) {
            Log.w(DETECTOR_LOG_TAG, "Overlay addView BadTokenException: ${e.message}")
            false
        } catch (e: IllegalArgumentException) {
            Log.w(DETECTOR_LOG_TAG, "Overlay addView IllegalArgumentException: ${e.message}")
            false
        } catch (e: SecurityException) {
            Log.w(DETECTOR_LOG_TAG, "Overlay addView SecurityException: ${e.message}")
            false
        } catch (e: IllegalStateException) {
            Log.w(DETECTOR_LOG_TAG, "Overlay addView IllegalStateException: ${e.message}")
            false
        }

        if (primaryAdded) return true

        // Automatic dual-layer fallback if TYPE_ACCESSIBILITY_OVERLAY is rejected by OEM skin
        if (params.type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY &&
            Settings.canDrawOverlays(context) &&
            !view.isAttachedToWindow
        ) {
            val fallbackWm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
            params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            return try {
                fallbackWm.addView(view, params)
                viewWindowManagers[view] = fallbackWm
                Log.w(DETECTOR_LOG_TAG, "Fallback attached via TYPE_APPLICATION_OVERLAY")
                true
            } catch (e: Exception) {
                Log.w(DETECTOR_LOG_TAG, "Fallback overlay addView failed: ${e.message}")
                false
            }
        }
        return false
    }

    private fun safeUpdateViewLayout(wm: WindowManager, view: View, params: WindowManager.LayoutParams) {
        if (!view.isAttachedToWindow) return
        val boundWm = viewWindowManagers[view] ?: wm
        try {
            boundWm.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
            // View detached asynchronously before frame update
        } catch (_: WindowManager.BadTokenException) {
        } catch (_: IllegalStateException) {
        }
    }

    private fun safeRemoveView(view: View) {
        val wm = viewWindowManagers.remove(view) ?: activeWindowManager() ?: return
        try {
            if (view.isAttachedToWindow || view.parent != null) {
                wm.removeViewImmediate(view)
            }
        } catch (_: IllegalArgumentException) {
        } catch (_: WindowManager.BadTokenException) {
        } catch (_: IllegalStateException) {
        }
    }

    private fun detachPillInternal() {
        idlePulseAnimator?.cancel()
        idlePulseAnimator = null
        isIncrementAnimating = false
        hideReminderInternal()
        trackedPillViews.toList().forEach { view -> safeRemoveView(view) }
        trackedPillViews.clear()
        pillRoot = null
        pillOrbFrame = null
        pillMascotImage = null
        pillCountBadge = null
        pillLayoutParams = null
        lastDisplayedCount = -1
        lastRenderedNeuroState = null
    }

    private fun hideReminderInternal() {
        mainHandler.removeCallbacks(hideReminderRunnable)
        trackedReminderViews.toList().forEach { view -> safeRemoveView(view) }
        trackedReminderViews.clear()
    }

    private fun detachPopupInternal() {
        trackedPopupViews.toList().forEach { view -> safeRemoveView(view) }
        trackedPopupViews.clear()
        popupRoot = null
        popupActive = false
        activePopupKind = null
    }

    private fun dismissPopupInternal() {
        detachPopupInternal()
        if (isPreviewMode && pillRoot != null) {
            mainHandler.removeCallbacks(hidePillRunnable)
            mainHandler.postDelayed(hidePillRunnable, previewDurationMs)
        }
    }

    private fun dismissPopupAndPillForSnooze(hours: Int) {
        mainHandler.removeCallbacks(hidePillRunnable)
        mainHandler.removeCallbacks(previewReminderRunnable)
        detachPopupInternal()
        detachPillInternal()
        livePillActive = false
        isPreviewMode = false
        callbacks?.onSnoozePillHours(hours)
        val msg = if (hours == 1) {
            "Reel counter hidden for 1 hour"
        } else {
            "Reel counter hidden for 24 hours"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    private fun hideSpeedBumpBannerInternal() {
        mainHandler.removeCallbacks(dismissSpeedBumpRunnable)
        trackedBannerViews.toList().forEach { view -> safeRemoveView(view) }
        trackedBannerViews.clear()
        speedBumpContainer = null
        speedBumpText = null
    }

    private fun ensurePillAttached(): Boolean {
        val currentRoot = pillRoot
        if (currentRoot != null && currentRoot.isAttachedToWindow) {
            return false
        }
        detachPillInternal()
        val wm = activeWindowManager() ?: return false
        val uiContext = activeOverlayContext()

        val metrics = uiContext.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))
        val containerWidth = dp(62)
        val containerHeight = dp(72)

        val mascotImage = ImageView(uiContext).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER)
        }

        val orbFrame = FrameLayout(uiContext).apply {
            layoutParams = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            elevation = dp(8).toFloat()
            background = orbBackground(Color.parseColor("#10B981"))
            addView(mascotImage)
        }

        val countBadge = TextView(uiContext).apply {
            setTextColor(Color.parseColor("#111827"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            isSingleLine = true
            maxLines = 1
            minWidth = dp(34)
            setPadding(dp(8), 0, dp(8), 0)
            elevation = dp(10).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                dp(24),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            background = countBadgeBackground(Color.parseColor("#10B981"))
        }

        val container = FrameLayout(uiContext).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(containerWidth, containerHeight)
            addView(orbFrame)
            addView(countBadge)
        }

        // Safe top/end margins so the pill never collides with top status bar or Reels/Shorts mute icons
        val defaultEndMargin = dp(14)
        val defaultTopMargin = dp(116)
        val maxInitialEndX = (screenWidth - containerWidth - dp(8)).coerceAtLeast(dp(8))
        val maxInitialTopY = (screenHeight - containerHeight - dp(24)).coerceAtLeast(dp(48))

        val params = WindowManager.LayoutParams(
            containerWidth,
            containerHeight,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (savedX ?: defaultEndMargin).coerceIn(dp(8), maxInitialEndX)
            y = (savedY ?: defaultTopMargin).coerceIn(dp(48), maxInitialTopY)
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDrag = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            longPressTriggered = true
            container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            hideReminderInternal()
            currentHudData?.let { showHideSheetInternal(it) }
        }

        container.setOnTouchListener { v, event ->
            val maxX = (screenWidth - containerWidth - dp(8)).coerceAtLeast(dp(8))
            val maxY = (screenHeight - containerHeight - dp(24)).coerceAtLeast(dp(48))

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDrag = false
                    longPressTriggered = false
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, LONG_PRESS_TIMEOUT_MS)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        isDrag = true
                        mainHandler.removeCallbacks(longPressRunnable)
                        hideReminderInternal()
                    }
                    if (isDrag) {
                        // Gravity.TOP | Gravity.END: x increases inward (leftward) from screen end edge
                        params.x = (initialX - dx).coerceIn(dp(8), maxX)
                        params.y = (initialY + dy).coerceIn(dp(48), maxY)
                        savedX = params.x
                        savedY = params.y
                        if (trackedPillViews.contains(v)) {
                            safeUpdateViewLayout(wm, v, params)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!isDrag && !longPressTriggered) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        hideReminderInternal()
                        currentHudData?.let { showHubPopupInternal(it, activeHubTab) }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    true
                }
                else -> false
            }
        }

        val attached = safeAddView(wm, container, params)
        if (attached) {
            trackedPillViews.add(container)
            pillRoot = container
            pillOrbFrame = orbFrame
            pillMascotImage = mascotImage
            pillCountBadge = countBadge
            pillLayoutParams = params
            startIdlePulseAnimator()
        }

        return attached
    }

    private fun startIdlePulseAnimator() {
        idlePulseAnimator?.cancel()
        idlePulseAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val orb = pillOrbFrame ?: return@addUpdateListener
                val root = pillRoot ?: return@addUpdateListener
                if (!trackedPillViews.contains(root) || isIncrementAnimating) return@addUpdateListener
                val theta = anim.animatedValue as Float
                val breath = 1f + 0.0225f * (1f - cos(theta))
                orb.scaleX = breath
                orb.scaleY = breath
                val state = currentHudData?.neuroState
                orb.rotation = if (state == NeuroState.CRACKING || state == NeuroState.FRIED) {
                    sin(theta * 3f) * 2.5f
                } else {
                    0f
                }
            }
            start()
        }
    }

    private fun updatePillAppearance(
        data: PillHudData,
        animatePop: Boolean
    ) {
        val stateColor = colorForState(data.neuroState)
        if (lastRenderedNeuroState != data.neuroState) {
            lastRenderedNeuroState = data.neuroState
            pillOrbFrame?.background = orbBackground(stateColor)
            pillMascotImage?.setImageBitmap(cachedNeuroBitmap(data.neuroState, dp(42)))
            pillCountBadge?.background = countBadgeBackground(stateColor)
        }
        pillCountBadge?.text = data.todayCount.toString()

        val orb = pillOrbFrame
        val badge = pillCountBadge
        val root = pillRoot
        if (animatePop && root != null && trackedPillViews.contains(root)) {
            isIncrementAnimating = true
            orb?.animate()?.cancel()
            orb?.animate()
                ?.scaleX(1.16f)
                ?.scaleY(0.90f)
                ?.setDuration(110L)
                ?.setInterpolator(OvershootInterpolator(2.2f))
                ?.withEndAction {
                    orb.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(160L)
                        .withEndAction { isIncrementAnimating = false }
                        .start()
                }
                ?.start()

            badge?.animate()?.cancel()
            badge?.animate()
                ?.scaleX(1.22f)
                ?.scaleY(1.22f)
                ?.setDuration(110L)
                ?.setInterpolator(OvershootInterpolator(2.0f))
                ?.withEndAction {
                    badge.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                }
                ?.start()
        }
    }

    private fun showPillReminderInternal(message: String, isUrgent: Boolean) {
        val wm = activeWindowManager() ?: return
        val uiContext = activeOverlayContext()
        hideReminderInternal()
        if (pillRoot == null || popupActive) return

        val metrics = uiContext.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))
        val borderColor = if (isUrgent) {
            Color.parseColor("#EF4444")
        } else {
            colorForState(currentHudData?.neuroState ?: NeuroState.FRESH)
        }

        val dot = View(uiContext).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(borderColor)
            }
        }

        val label = TextView(uiContext).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = minOf(screenWidth - dp(56), dp(250))
        }

        val bubble = LinearLayout(uiContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(14), dp(8))
            elevation = dp(10).toFloat()
            alpha = 0f
            translationY = -dp(8).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F2161614"))
                setStroke(dp(1), borderColor)
            }
            addView(dot)
            addView(label)
            setOnClickListener {
                hideReminderInternal()
                currentHudData?.let { showHubPopupInternal(it, PopupTab.RECEIPT) }
            }
        }

        val spec = View.MeasureSpec.makeMeasureSpec(screenWidth - dp(32), View.MeasureSpec.AT_MOST)
        val specH = View.MeasureSpec.makeMeasureSpec(screenHeight / 3, View.MeasureSpec.AT_MOST)
        bubble.measure(spec, specH)
        val measuredW = bubble.measuredWidth.coerceAtLeast(dp(120))
        val measuredH = bubble.measuredHeight.coerceAtLeast(dp(36))

        val pillParams = pillLayoutParams
        val pillEndMargin = pillParams?.x ?: dp(14)
        val pillCenterScreenX = screenWidth - pillEndMargin - dp(31)
        val targetStartX = (pillCenterScreenX - measuredW / 2)
            .coerceIn(dp(14), (screenWidth - measuredW - dp(14)).coerceAtLeast(dp(14)))
        val pillY = pillParams?.y ?: dp(116)
        val belowY = pillY + dp(78)
        val targetY = if (belowY + measuredH > screenHeight - dp(48)) {
            (pillY - measuredH - dp(8)).coerceAtLeast(dp(44))
        } else {
            belowY
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = targetStartX
            y = targetY
        }

        val attached = safeAddView(wm, bubble, params)
        if (attached) {
            trackedReminderViews.add(bubble)
            bubble.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220L)
                .start()
            mainHandler.postDelayed(hideReminderRunnable, 3400L)
        }
    }

    private fun showHubPopupInternal(data: PillHudData, initialTab: PopupTab) {
        val wm = activeWindowManager() ?: return
        val uiContext = activeOverlayContext()
        activeHubTab = initialTab
        detachPopupInternal()
        hideReminderInternal()
        mainHandler.removeCallbacks(hidePillRunnable)
        mainHandler.removeCallbacks(previewReminderRunnable)

        val metrics = uiContext.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))
        val cardWidth = minOf(screenWidth - dp(28), dp(370))

        val scrim = BackAwareOverlayRoot(uiContext) { dismissPopupInternal() }.apply {
            setBackgroundColor(Color.parseColor("#A6000000"))
            setOnClickListener { dismissPopupInternal() }
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            elevation = dp(18).toFloat()
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#F8161614"))
                setStroke(dp(1), Color.parseColor("#2C2C29"))
            }
        }

        // Top Header: NeuroCore icon + Title + Close button
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val headerIcon = ImageView(context).apply {
            setImageBitmap(cachedNeuroBitmap(data.neuroState, dp(24)))
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                marginEnd = dp(8)
            }
        }
        val brandTitle = TextView(context).apply {
            text = "MindPulse"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#D1D5DB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#282825"))
            }
            setOnClickListener { dismissPopupInternal() }
        }
        headerRow.addView(headerIcon)
        headerRow.addView(brandTitle)
        headerRow.addView(closeBtn)
        card.addView(headerRow)

        // 3-Segment Tab Strip: Metrics | Receipt | Battles
        val tabBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#22221F"))
            }
        }

        val contentHolder = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val tabButtons = EnumMap<PopupTab, TextView>(PopupTab::class.java)
        fun renderSelectedTab(tab: PopupTab) {
            activeHubTab = tab
            PopupTab.entries.forEach { t ->
                val isSelected = t == tab
                tabButtons[t]?.apply {
                    setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#9CA3AF"))
                    background = if (isSelected) {
                        GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#2563EB"))
                        }
                    } else {
                        null
                    }
                }
            }
            contentHolder.removeAllViews()
            val latestData = currentHudData ?: data
            when (tab) {
                PopupTab.METRICS -> buildMetricsTabContent(contentHolder, latestData)
                PopupTab.RECEIPT -> buildReceiptTabContent(contentHolder, latestData)
                PopupTab.BATTLES -> buildBattlesTabContent(contentHolder, latestData)
            }
        }

        PopupTab.entries.forEachIndexed { idx, tab ->
            val btn = TextView(context).apply {
                text = tab.title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                minHeight = dp(38)
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                    if (idx > 0) marginStart = dp(4)
                }
                setOnClickListener {
                    renderSelectedTab(tab)
                }
            }
            tabButtons[tab] = btn
            tabBar.addView(btn)
        }

        card.addView(tabBar)
        card.addView(contentHolder)
        renderSelectedTab(activeHubTab)

        val scrollWrapper = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                cardWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                val maxVertMargin = (screenHeight * 0.06f).toInt().coerceAtLeast(dp(20))
                topMargin = maxVertMargin
                bottomMargin = maxVertMargin
            }
            addView(card)
        }
        scrim.addView(scrollWrapper)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        val added = safeAddView(wm, scrim, params)
        if (added) {
            trackedPopupViews.add(scrim)
            popupRoot = scrim
            popupActive = true
            activePopupKind = PopupKind.HUB
        } else {
            popupActive = false
            activePopupKind = null
        }
    }

    private fun buildMetricsTabContent(container: LinearLayout, data: PillHudData) {
        val stateColor = colorForState(data.neuroState)

        // Hero Count + Status Badge
        val heroRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val countHero = TextView(context).apply {
            text = "${data.todayCount} / ${data.dailyLimit} REELS"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val stateBadge = TextView(context).apply {
            text = data.neuroState.badgeLabel
            setTextColor(stateColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#242421"))
                setStroke(dp(1), stateColor)
            }
        }
        heroRow.addView(countHero)
        heroRow.addView(stateBadge)
        container.addView(heroRow)

        // Progress Bar
        val track = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(7)
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#2B2A26"))
            }
        }
        val ratio = if (data.dailyLimit <= 0) 1f else (data.todayCount.toFloat() / data.dailyLimit.toFloat()).coerceIn(0.05f, 1f)
        val fill = View(context).apply {
            val fillWidth = (dp(290) * ratio).toInt().coerceAtLeast(dp(12))
            layoutParams = FrameLayout.LayoutParams(fillWidth, dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(stateColor)
            }
        }
        track.addView(fill)
        container.addView(track)

        // 2x2 Metrics Matrix
        val watchTime = if (data.todayCount <= 0) "0m" else MetricsCalculator.formatSecondsDuration(
            MetricsCalculator.estimateWatchTimeSeconds(data.todayCount)
        )
        val focusColor = when {
            data.focusScore >= 75 -> Color.parseColor("#10B981")
            data.focusScore >= 45 -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#EF4444")
        }
        val yearlyPace = MetricsCalculator.formatCompactAnnualPace(data.todayCount)

        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        row1.addView(buildMetricTile("WATCH TIME", watchTime, Color.WHITE, marginEndDp = 4))
        row1.addView(buildMetricTile("FOCUS SCORE", "${data.focusScore} / 100", focusColor, marginStartDp = 4))
        container.addView(row1)

        val row2 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
        row2.addView(buildMetricTile("YEARLY PACE", yearlyPace, Color.parseColor("#F59E0B"), marginEndDp = 4))
        row2.addView(buildMetricTile("STREAK", "${data.streakDays}d under cap", Color.parseColor("#60A5FA"), marginStartDp = 4))
        container.addView(row2)

        // 4-Platform Breakdown Strip
        val stripLabel = TextView(context).apply {
            text = "TODAY BY PLATFORM"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }
        }
        container.addView(stripLabel)

        val stripRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
        SupportedPlatform.entries.forEachIndexed { idx, platform ->
            val pColor = when (platform) {
                SupportedPlatform.INSTAGRAM -> Color.parseColor("#E1306C")
                SupportedPlatform.YOUTUBE -> Color.parseColor("#FF0000")
                SupportedPlatform.FACEBOOK -> Color.parseColor("#1877F2")
                SupportedPlatform.SNAPCHAT -> Color.parseColor("#FACC15")
            }
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(6)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#22221F"))
                }
            }
            val topDotRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val dot = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                    marginEnd = dp(4)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(pColor)
                }
            }
            val nameTxt = TextView(context).apply {
                text = platform.shortName
                setTextColor(Color.parseColor("#9CA3AF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            }
            topDotRow.addView(dot)
            topDotRow.addView(nameTxt)
            val cntTxt = TextView(context).apply {
                text = data.todaySummary.countFor(platform).toString()
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                fontFeatureSettings = "tnum"
                gravity = Gravity.CENTER
            }
            tile.addView(topDotRow)
            tile.addView(cntTxt)
            stripRow.addView(tile)
        }
        container.addView(stripRow)

        // Quick 30m Freeze Button
        val freezeBtn = TextView(context).apply {
            text = if (data.freezeActive) "❄ End 30m Freeze" else "❄ Freeze Reels (30m)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply {
                bottomMargin = dp(10)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                if (data.freezeActive) {
                    setColor(Color.parseColor("#2563EB"))
                } else {
                    setColor(Color.parseColor("#252522"))
                    setStroke(dp(1), Color.parseColor("#3A3A36"))
                }
            }
            setOnClickListener {
                val nextFreeze = !data.freezeActive
                currentHudData = data.copy(freezeActive = nextFreeze)
                callbacks?.onToggleInstantFreeze()
                Toast.makeText(
                    context,
                    if (nextFreeze) "Reels frozen for 30 minutes" else "30m Freeze ended",
                    Toast.LENGTH_SHORT
                ).show()
                showHubPopupInternal(currentHudData ?: data, PopupTab.METRICS)
            }
        }
        container.addView(freezeBtn)

        // Hide Snooze + Open Actions
        addSnoozeButtonsRow(container)

        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        navRow.addView(
            buildNavActionButton("Open MindPulse", primary = false, marginEndDp = 5) {
                dismissPopupInternal()
                openMindPulseTab(null)
            }
        )
        navRow.addView(
            buildNavActionButton("Open Insights", primary = true, marginStartDp = 5) {
                dismissPopupInternal()
                openMindPulseTab("insights")
            }
        )
        container.addView(navRow)
    }

    private fun buildReceiptTabContent(container: LinearLayout, data: PillHudData) {
        val summary = data.todaySummary
        val inkColor = Color.parseColor("#111827")
        val mutedColor = Color.parseColor("#6B7280")
        val serifFont = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        val sansBlack = Typeface.create("sans-serif-black", Typeface.BOLD)
        val stateColor = when (summary.neuroState) {
            NeuroState.FRESH -> Color.parseColor("#059669")
            NeuroState.STRAINED -> Color.parseColor("#D97706")
            NeuroState.CRACKING -> Color.parseColor("#EA580C")
            NeuroState.FRIED -> Color.parseColor("#DC2626")
        }

        val receiptCard = SerratedReceiptLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }

        val headerTitle = TextView(context).apply {
            text = "MINDPULSE"
            setTextColor(inkColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = sansBlack
            gravity = Gravity.CENTER
        }
        val formattedDate = runCatching {
            LocalDate.parse(summary.dateKey).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.US))
        }.getOrDefault("Today")
        val dateSub = TextView(context).apply {
            text = "$formattedDate • Today's bill"
            setTextColor(mutedColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = serifFont
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
        receiptCard.addView(headerTitle)
        receiptCard.addView(dateSub)
        receiptCard.addView(DashedDividerView(context))

        val platformsToShow = listOf(
            SupportedPlatform.YOUTUBE,
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.FACEBOOK,
            SupportedPlatform.SNAPCHAT
        ).let { all ->
            val active = all.filter { summary.countFor(it) > 0 }
            if (active.isNotEmpty()) active else listOf(
                SupportedPlatform.YOUTUBE,
                SupportedPlatform.INSTAGRAM,
                SupportedPlatform.FACEBOOK
            )
        }

        platformsToShow.forEach { platform ->
            val cnt = summary.countFor(platform)
            val watchStr = if (cnt == 0) {
                "0m"
            } else {
                MetricsCalculator.formatSecondsDuration(MetricsCalculator.estimateWatchTimeSeconds(cnt))
            }
            val itemRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(8)
                    bottomMargin = dp(4)
                }
            }
            val leftCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val pTitle = TextView(context).apply {
                text = platform.displayName
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = serifFont
            }
            val pSub = TextView(context).apply {
                text = "$cnt ${if (cnt == 1) "reel" else "reels"}"
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = serifFont
            }
            leftCol.addView(pTitle)
            leftCol.addView(pSub)
            val rightTime = TextView(context).apply {
                text = watchStr
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = serifFont
                fontFeatureSettings = "tnum"
            }
            itemRow.addView(leftCol)
            itemRow.addView(rightTime)
            receiptCard.addView(itemRow)
        }

        // Solid separator before TOTAL
        val solidRule = View(context).apply {
            setBackgroundColor(inkColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1) + 1
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(10)
            }
        }
        receiptCard.addView(solidRule)

        val totalRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }
        val totalLbl = TextView(context).apply {
            text = "TOTAL"
            setTextColor(inkColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = sansBlack
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val totalTime = if (summary.totalCount == 0) {
            "0m"
        } else {
            MetricsCalculator.formatSecondsDuration(MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount))
        }
        val totalVal = TextView(context).apply {
            text = totalTime
            setTextColor(stateColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = sansBlack
            fontFeatureSettings = "tnum"
        }
        totalRow.addView(totalLbl)
        totalRow.addView(totalVal)
        receiptCard.addView(totalRow)
        receiptCard.addView(DashedDividerView(context))

        val paceHeadline = TextView(context).apply {
            text = MetricsCalculator.formatAnnualPaceHeadline(summary.totalCount)
            setTextColor(inkColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = sansBlack
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(10)
            }
        }
        receiptCard.addView(paceHeadline)
        receiptCard.addView(DashedDividerView(context))

        val footerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        val noRefunds = TextView(context).apply {
            text = "NO REFUNDS."
            setTextColor(mutedColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val stampView = TextView(context).apply {
            text = MetricsCalculator.receiptStampLabel(summary.neuroState, summary.totalCount)
            setTextColor(stateColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = sansBlack
            gravity = Gravity.CENTER
            rotation = -8.5f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(2), stateColor)
            }
        }
        footerRow.addView(noRefunds)
        footerRow.addView(stampView)
        receiptCard.addView(footerRow)

        container.addView(receiptCard)

        // Warm gold "Lock reels from tomorrow" CTA
        val lockBtn = TextView(context).apply {
            text = if (data.tomorrowLocked) {
                "✓ Locked from tomorrow • Tap to cancel"
            } else {
                "🔒 Lock reels from tomorrow"
            }
            setTextColor(Color.parseColor("#1A140B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply {
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(23).toFloat()
                setColor(if (data.tomorrowLocked) Color.parseColor("#A7F3D0") else Color.parseColor("#FCD39D"))
            }
            setOnClickListener {
                val nextLocked = !data.tomorrowLocked
                currentHudData = data.copy(tomorrowLocked = nextLocked)
                callbacks?.onToggleTomorrowLock(nextLocked)
                Toast.makeText(
                    context,
                    if (nextLocked) "Reels locked for tomorrow" else "Tomorrow lock canceled",
                    Toast.LENGTH_SHORT
                ).show()
                showHubPopupInternal(currentHudData ?: data, PopupTab.RECEIPT)
            }
        }
        container.addView(lockBtn)

        // Dark obsidian "Share my bill" CTA
        val shareBtn = TextView(context).apply {
            text = "↗ Share my bill"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(23).toFloat()
                setColor(Color.parseColor("#252522"))
                setStroke(dp(1), Color.parseColor("#3A3A36"))
            }
            setOnClickListener {
                dismissPopupInternal()
                val cb = callbacks
                if (cb != null) {
                    cb.onShareReceipt(summary)
                } else {
                    ReceiptShareHelper.shareReceiptPng(context, summary)
                }
            }
        }
        container.addView(shareBtn)
    }

    private fun buildBattlesTabContent(container: LinearLayout, data: PillHudData) {
        val subtitle = TextView(context).apply {
            text = "Lower count wins today"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        container.addView(subtitle)

        val tableHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(2), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val thRank = TextView(context).apply {
            text = "Rank"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            layoutParams = LinearLayout.LayoutParams(dp(36), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val thPlayer = TextView(context).apply {
            text = "Player"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val thReels = TextView(context).apply {
            text = "Reels"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.END
        }
        tableHeader.addView(thRank)
        tableHeader.addView(thPlayer)
        tableHeader.addView(thReels)
        container.addView(tableHeader)

        val allSorted = (listOf(
            LeaderboardRowData(
                isYou = true,
                name = "You",
                avatarId = data.userAvatarId,
                count = data.todayCount
            )
        ) + data.friends.map {
            LeaderboardRowData(
                isYou = false,
                name = it.displayName,
                avatarId = it.avatarId,
                count = it.dailyCount
            )
        }).sortedWith(
            compareBy<LeaderboardRowData> { it.count }
                .thenByDescending { it.isYou }
                .thenBy { it.name.lowercase() }
        )

        val youIdx = allSorted.indexOfFirst { it.isYou }
        val rankedDisplay = if (allSorted.size <= 4 || youIdx < 4) {
            allSorted.mapIndexed { idx, row -> (idx + 1) to row }.take(4)
        } else {
            allSorted.take(3).mapIndexed { idx, row -> (idx + 1) to row } +
                listOf((youIdx + 1) to allSorted[youIdx])
        }

        rankedDisplay.forEach { (rank, entry) ->
            container.addView(buildLeaderboardRow(rank, entry))
        }

        val inviteSlots = (3 - data.friends.size).coerceAtLeast(0)
        val invitePrompts = listOf(
            "Challenge a friend",
            "Invite your study partner",
            "Battle a roommate"
        )
        for (i in 0 until inviteSlots) {
            val slotRank = rankedDisplay.size + i + 1
            container.addView(buildInviteRow(slotRank, invitePrompts[i % invitePrompts.size], data.inviteCode))
        }

        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#2C2C29"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(10)
            }
        }
        container.addView(divider)

        addSnoozeButtonsRow(container)

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        bottomRow.addView(
            buildNavActionButton("Open MindPulse", primary = false, marginEndDp = 5) {
                dismissPopupInternal()
                openMindPulseTab(null)
            }
        )
        bottomRow.addView(
            buildNavActionButton("Open Battles", primary = true, marginStartDp = 5) {
                dismissPopupInternal()
                openMindPulseTab("battles")
            }
        )
        container.addView(bottomRow)
    }

    private fun buildMetricTile(
        label: String,
        value: String,
        valueColor: Int,
        marginStartDp: Int = 0,
        marginEndDp: Int = 0
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (marginStartDp > 0) marginStart = dp(marginStartDp)
            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#22221F"))
        }
        addView(
            TextView(context).apply {
                text = label
                setTextColor(Color.parseColor("#9CA3AF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
        )
        addView(
            TextView(context).apply {
                text = value
                setTextColor(valueColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                fontFeatureSettings = "tnum"
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(2)
                }
            }
        )
    }

    private fun addSnoozeButtonsRow(container: LinearLayout) {
        val snoozeLabel = TextView(context).apply {
            text = "Hide reel counter for"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            }
        }
        container.addView(snoozeLabel)

        val snoozeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        snoozeRow.addView(
            buildDarkActionButton("1 hr", marginEndDp = 5) {
                dismissPopupAndPillForSnooze(1)
            }
        )
        snoozeRow.addView(
            buildDarkActionButton("24 hr", marginStartDp = 5) {
                dismissPopupAndPillForSnooze(24)
            }
        )
        container.addView(snoozeRow)
    }

    private fun buildNavActionButton(
        label: String,
        primary: Boolean,
        marginStartDp: Int = 0,
        marginEndDp: Int = 0,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        setTextColor(if (primary) Color.WHITE else Color.parseColor("#E5E7EB"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            if (marginStartDp > 0) marginStart = dp(marginStartDp)
            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            if (primary) {
                setColor(Color.parseColor("#2563EB"))
            } else {
                setColor(Color.parseColor("#252522"))
                setStroke(dp(1), Color.parseColor("#3A3A36"))
            }
        }
        setOnClickListener { onClick() }
    }

    private fun showHideSheetInternal(data: PillHudData) {
        val wm = activeWindowManager() ?: return
        val uiContext = activeOverlayContext()
        detachPopupInternal()
        hideReminderInternal()
        mainHandler.removeCallbacks(hidePillRunnable)
        mainHandler.removeCallbacks(previewReminderRunnable)

        val scrim = BackAwareOverlayRoot(uiContext) { dismissPopupInternal() }.apply {
            setBackgroundColor(Color.parseColor("#A6000000"))
            setOnClickListener { dismissPopupInternal() }
        }

        val sheet = LinearLayout(uiContext).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            elevation = dp(18).toFloat()
            setPadding(dp(22), dp(14), dp(22), dp(28))
            layoutParams = FrameLayout.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    dp(28).toFloat(), dp(28).toFloat(),
                    dp(28).toFloat(), dp(28).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setColor(Color.parseColor("#FA141412"))
                setStroke(dp(1), Color.parseColor("#2A2A26"))
            }
        }

        val handle = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(Color.parseColor("#4B5563"))
            }
        }
        sheet.addView(handle)

        val title = TextView(context).apply {
            text = "Hide reel counter for"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            }
        }
        sheet.addView(title)

        val caption = TextView(context).apply {
            text = "Counting still runs quietly in the background"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
        sheet.addView(caption)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            }
        }

        val btn1Hr = TextView(context).apply {
            text = "1 hr"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                marginEnd = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(Color.parseColor("#2B2A26"))
            }
            setOnClickListener { dismissPopupAndPillForSnooze(1) }
        }

        val btn24Hr = TextView(context).apply {
            text = "24 hr"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                marginStart = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(Color.parseColor("#2B2A26"))
            }
            setOnClickListener { dismissPopupAndPillForSnooze(24) }
        }

        btnRow.addView(btn1Hr)
        btnRow.addView(btn24Hr)
        sheet.addView(btnRow)

        val switchToHub = TextView(context).apply {
            text = "View Metrics & Bill"
            setTextColor(Color.parseColor("#60A5FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dp(40)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(40)
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(14)
            }
            setOnClickListener {
                showHubPopupInternal(data, PopupTab.METRICS)
            }
        }
        sheet.addView(switchToHub)

        scrim.addView(sheet)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        val added = safeAddView(wm, scrim, params)
        if (added) {
            trackedPopupViews.add(scrim)
            popupRoot = scrim
            popupActive = true
            activePopupKind = PopupKind.HIDE_SHEET
        } else {
            popupActive = false
            activePopupKind = null
        }
    }

    private fun buildLeaderboardRow(rank: Int, entry: LeaderboardRowData): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(4)
            }
            if (entry.isYou) {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#252522"))
                }
            }
        }

        val rankHolder = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(26)).apply {
                marginEnd = dp(4)
            }
        }

        val rankText = TextView(context).apply {
            text = rank.toString()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            if (rank == 1) {
                setTextColor(Color.parseColor("#1A140B"))
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER_VERTICAL or Gravity.START)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#F59E0B"))
                }
            } else {
                setTextColor(Color.parseColor("#9CA3AF"))
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER_VERTICAL or Gravity.START)
            }
        }
        rankHolder.addView(rankText)

        val avatar = ImageView(context).apply {
            setImageBitmap(cachedAvatarBitmap(entry.avatarId, dp(72)))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginEnd = dp(10)
            }
        }

        val nameText = TextView(context).apply {
            text = entry.name
            setTextColor(if (entry.isYou) Color.WHITE else Color.parseColor("#E5E7EB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = if (entry.isYou) {
                Typeface.create("sans-serif-medium", Typeface.BOLD)
            } else {
                Typeface.create("sans-serif", Typeface.NORMAL)
            }
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val countText = TextView(context).apply {
            text = entry.count.toString()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            gravity = Gravity.END
        }

        row.addView(rankHolder)
        row.addView(avatar)
        row.addView(nameText)
        row.addView(countText)
        return row
    }

    private fun buildInviteRow(rank: Int, prompt: String, inviteCode: String): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(2)
            }
        }

        val rankText = TextView(context).apply {
            text = rank.toString()
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            layoutParams = LinearLayout.LayoutParams(dp(38), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val promptText = TextView(context).apply {
            text = prompt
            setTextColor(Color.parseColor("#D1D5DB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }

        val inviteButton = TextView(context).apply {
            text = "Invite"
            setTextColor(Color.parseColor("#1A140B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(7), dp(14), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#FCD39D"))
            }
            setOnClickListener {
                dismissPopupInternal()
                val cb = callbacks
                if (cb != null) {
                    cb.onShareInvite(inviteCode)
                } else {
                    shareInviteFallback(inviteCode)
                }
            }
        }

        row.addView(rankText)
        row.addView(promptText)
        row.addView(inviteButton)
        return row
    }

    private fun buildDarkActionButton(
        label: String,
        marginStartDp: Int = 0,
        marginEndDp: Int = 0,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            if (marginStartDp > 0) marginStart = dp(marginStartDp)
            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#2A2A27"))
        }
        setOnClickListener { onClick() }
    }

    private fun openMindPulseTab(startTab: String?) {
        val cb = callbacks
        if (cb != null) {
            cb.onOpenApp(startTab)
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (startTab != null) {
                putExtra(MainActivity.EXTRA_START_TAB, startTab)
            }
        }
        context.startActivity(intent)
    }

    private fun shareInviteFallback(inviteCode: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my MindPulse Scroll Battle! Lower reel count wins today. Invite code: $inviteCode"
            )
        }
        val chooser = Intent.createChooser(sendIntent, "Invite to MindPulse Battle").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun colorForState(state: NeuroState): Int = when (state) {
        NeuroState.FRESH -> Color.parseColor("#10B981")
        NeuroState.STRAINED -> Color.parseColor("#F59E0B")
        NeuroState.CRACKING -> Color.parseColor("#F97316")
        NeuroState.FRIED -> Color.parseColor("#EF4444")
    }

    private fun orbBackground(borderColor: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E817191E"))
            setStroke(dp(2), borderColor)
        }

    private fun countBadgeBackground(borderColor: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#FFFDF7"))
            setStroke(dp(2), borderColor)
        }

    private fun cachedNeuroBitmap(state: NeuroState, sizePx: Int): Bitmap =
        neuroBitmapCache[state] ?: decodeScaledDrawable(state.toDrawableRes(), sizePx)
            ?: NeuroCoreBitmapRenderer.render(state, sizePx).also {
                neuroBitmapCache[state] = it
            }

    private fun cachedAvatarBitmap(avatarId: AvatarId, sizePx: Int): Bitmap =
        avatarBitmapCache[avatarId] ?: decodeScaledDrawable(avatarId.toDrawableRes(), sizePx)
            ?: AvatarBitmapRenderer.render(avatarId, sizePx).also {
                avatarBitmapCache[avatarId] = it
            }

    private fun decodeScaledDrawable(resId: Int, sizePx: Int): Bitmap? {
        val decoded = runCatching {
            BitmapFactory.decodeResource(context.resources, resId)
        }.getOrNull() ?: return null
        val target = sizePx.coerceAtLeast(32)
        if (decoded.width == target && decoded.height == target) return decoded
        return runCatching {
            Bitmap.createScaledBitmap(decoded, target, target, true)
        }.getOrNull() ?: decoded
    }

    private fun ensureSpeedBumpAttached() {
        val existing = speedBumpContainer
        if (existing != null && existing.isAttachedToWindow) return
        hideSpeedBumpBannerInternal()
        val wm = activeWindowManager() ?: return
        val uiContext = activeOverlayContext()

        val textView = TextView(uiContext).apply {
            setTextColor(Color.parseColor("#111827"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            isSingleLine = true
        }

        val container = LinearLayout(uiContext).apply {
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
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(64)
        }

        if (safeAddView(wm, container, params)) {
            trackedBannerViews.add(container)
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

    private class BackAwareOverlayRoot(
        context: Context,
        private val onBackPressed: () -> Unit
    ) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) {
                    onBackPressed()
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private class SerratedReceiptLayout(context: Context) : LinearLayout(context) {
        private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#FAF7F0")
        }
        private val path = Path()
        private val toothHeight = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            8f,
            context.resources.displayMetrics
        )

        init {
            setWillNotDraw(false)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w > 0f && h > toothHeight) {
                val teeth = 20
                val toothW = w / teeth
                path.reset()
                path.moveTo(0f, 0f)
                path.lineTo(w, 0f)
                path.lineTo(w, h - toothHeight)
                for (i in teeth - 1 downTo 0) {
                    path.lineTo((i + 0.5f) * toothW, h)
                    path.lineTo(i * toothW, h - toothHeight)
                }
                path.close()
                canvas.drawPath(path, paperPaint)
            }
            super.onDraw(canvas)
        }
    }

    private class DashedDividerView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                1.2f,
                context.resources.displayMetrics
            )
            color = Color.parseColor("#D1CDC4")
            val dash = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                4f,
                context.resources.displayMetrics
            )
            pathEffect = DashPathEffect(floatArrayOf(dash, dash), 0f)
        }

        init {
            val hPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                4f,
                context.resources.displayMetrics
            ).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                hPx
            )
        }

        override fun onDraw(canvas: Canvas) {
            val midY = height / 2f
            canvas.drawLine(0f, midY, width.toFloat(), midY, paint)
        }
    }

    companion object {
        const val DETECTOR_LOG_TAG = "MindPulseDetector"
        private const val LONG_PRESS_TIMEOUT_MS = 460L
        private const val DEFAULT_PREVIEW_DURATION_MS = 12_000L
    }
}
