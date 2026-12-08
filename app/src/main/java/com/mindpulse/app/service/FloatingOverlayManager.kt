package com.mindpulse.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.mindpulse.app.MainActivity
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.widget.AvatarBitmapRenderer
import com.mindpulse.app.widget.NeuroCoreBitmapRenderer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.EnumMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class PillHudData(
    val todayCount: Int,
    val dailyLimit: Int,
    val neuroState: NeuroState,
    val displayName: String,
    val userAvatarId: AvatarId,
    val inviteCode: String,
    val friends: List<FriendRival> = emptyList(),
    val platformLabel: String = "Reels & Shorts"
)

interface PillActionCallbacks {
    fun onSnoozePillHours(hours: Int)
    fun onOpenApp(startTab: String?)
    fun onShareInvite(inviteCode: String)
}

private enum class PopupKind {
    COMPETITION,
    HIDE_SHEET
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
    private val windowManager: WindowManager?
        get() = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private val trackedPillViews = LinkedHashSet<View>()
    private val trackedPopupViews = LinkedHashSet<View>()
    private val trackedBannerViews = LinkedHashSet<View>()

    private val neuroBitmapCache = EnumMap<NeuroState, Bitmap>(NeuroState::class.java)
    private val avatarBitmapCache = EnumMap<AvatarId, Bitmap>(AvatarId::class.java)

    private var pillRoot: FrameLayout? = null
    private var pillOrbFrame: FrameLayout? = null
    private var pillMascotImage: ImageView? = null
    private var pillCountBadge: TextView? = null
    private var pillLayoutParams: WindowManager.LayoutParams? = null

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

    private val hidePillRunnable = Runnable {
        detachPillInternal()
        if (!popupActive) {
            livePillActive = false
            isPreviewMode = false
        }
    }

    private val dismissSpeedBumpRunnable = Runnable { hideSpeedBumpBannerInternal() }

    fun setCallbacks(callbacks: PillActionCallbacks) {
        this.callbacks = callbacks
    }

    fun isLivePillVisible(): Boolean = livePillActive

    fun isPopupVisible(): Boolean = popupActive

    fun showOrUpdateLivePill(data: PillHudData) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            isPreviewMode = false
            livePillActive = true
            currentHudData = data
            mainHandler.removeCallbacks(hidePillRunnable)

            val wasFreshlyAttached = ensurePillAttached()
            val countIncreased = !wasFreshlyAttached &&
                lastDisplayedCount >= 0 &&
                data.todayCount > lastDisplayedCount
            lastDisplayedCount = data.todayCount
            updatePillAppearance(data, animatePop = countIncreased)

            if (popupActive && activePopupKind == PopupKind.COMPETITION) {
                showCompetitionPopupInternal(data)
            }
        }
    }

    fun showTestPill(data: PillHudData, durationMs: Long = DEFAULT_PREVIEW_DURATION_MS) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            isPreviewMode = true
            livePillActive = false
            previewDurationMs = durationMs
            currentHudData = data
            mainHandler.removeCallbacks(hidePillRunnable)

            ensurePillAttached()
            lastDisplayedCount = data.todayCount
            updatePillAppearance(data, animatePop = true)

            if (!popupActive) {
                mainHandler.postDelayed(hidePillRunnable, durationMs)
            }
        }
    }

    fun scheduleHideLivePill(delayMs: Long = 350L) {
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
            detachPillInternal()
            livePillActive = false
        }
    }

    fun dismissLiveOverlays() {
        mainHandler.post {
            if (isPreviewMode) return@post
            mainHandler.removeCallbacks(hidePillRunnable)
            detachPopupInternal()
            detachPillInternal()
            livePillActive = false
        }
    }

    fun hidePillImmediately() {
        mainHandler.post {
            mainHandler.removeCallbacks(hidePillRunnable)
            detachPopupInternal()
            detachPillInternal()
            livePillActive = false
            isPreviewMode = false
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
        val wm = windowManager
        trackedPillViews.toList().forEach { view ->
            if (wm != null) {
                runCatching { wm.removeViewImmediate(view) }
            }
        }
        trackedPillViews.clear()
        pillRoot = null
        pillOrbFrame = null
        pillMascotImage = null
        pillCountBadge = null
        pillLayoutParams = null
        lastDisplayedCount = -1
    }

    private fun detachPopupInternal() {
        val wm = windowManager
        trackedPopupViews.toList().forEach { view ->
            if (wm != null) {
                runCatching { wm.removeViewImmediate(view) }
            }
        }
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
        val wm = windowManager
        trackedBannerViews.toList().forEach { view ->
            if (wm != null) {
                runCatching { wm.removeViewImmediate(view) }
            }
        }
        trackedBannerViews.clear()
        speedBumpContainer = null
        speedBumpText = null
    }

    private fun ensurePillAttached(): Boolean {
        if (pillRoot != null) {
            return false
        }
        // Clean up any stray tracked pill views before creating a new one
        detachPillInternal()
        val wm = windowManager ?: return false

        val metrics = context.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))
        val containerWidth = dp(62)
        val containerHeight = dp(72)

        val mascotImage = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER)
        }

        val orbFrame = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            elevation = dp(8).toFloat()
            background = orbBackground(Color.parseColor("#10B981"))
            addView(mascotImage)
        }

        val countBadge = TextView(context).apply {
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

        val container = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(containerWidth, containerHeight)
            addView(orbFrame)
            addView(countBadge)
        }

        val defaultX = ((screenWidth - containerWidth) / 2).coerceAtLeast(dp(8))
        val defaultY = dp(44)
        val maxInitialX = (screenWidth - containerWidth - dp(8)).coerceAtLeast(dp(8))
        val maxInitialY = (screenHeight - containerHeight - dp(24)).coerceAtLeast(dp(32))

        val params = WindowManager.LayoutParams(
            containerWidth,
            containerHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (savedX ?: defaultX).coerceIn(dp(8), maxInitialX)
            y = (savedY ?: defaultY).coerceIn(dp(32), maxInitialY)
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
            currentHudData?.let { showHideSheetInternal(it) }
        }

        container.setOnTouchListener { v, event ->
            val maxX = (screenWidth - containerWidth - dp(8)).coerceAtLeast(dp(8))
            val maxY = (screenHeight - containerHeight - dp(24)).coerceAtLeast(dp(32))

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
                    }
                    if (isDrag) {
                        params.x = (initialX + dx).coerceIn(dp(8), maxX)
                        params.y = (initialY + dy).coerceIn(dp(32), maxY)
                        savedX = params.x
                        savedY = params.y
                        if (v in trackedPillViews) {
                            runCatching { wm.updateViewLayout(v, params) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!isDrag && !longPressTriggered) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        currentHudData?.let { showCompetitionPopupInternal(it) }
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

        val attached = runCatching {
            wm.addView(container, params)
            trackedPillViews.add(container)
            pillRoot = container
            pillOrbFrame = orbFrame
            pillMascotImage = mascotImage
            pillCountBadge = countBadge
            pillLayoutParams = params
        }.isSuccess

        return attached
    }

    private fun updatePillAppearance(
        data: PillHudData,
        animatePop: Boolean
    ) {
        val stateColor = colorForState(data.neuroState)
        pillOrbFrame?.background = orbBackground(stateColor)
        pillMascotImage?.setImageBitmap(cachedNeuroBitmap(data.neuroState, dp(42)))
        pillCountBadge?.apply {
            text = data.todayCount.toString()
            background = countBadgeBackground(stateColor)
        }

        val root = pillRoot
        if (animatePop && root != null && root in trackedPillViews) {
            root.animate().cancel()
            root.animate()
                .scaleX(1.14f)
                .scaleY(1.14f)
                .setDuration(110L)
                .setInterpolator(OvershootInterpolator(2.1f))
                .withEndAction {
                    if (root in trackedPillViews) {
                        root.animate().scaleX(1f).scaleY(1f).setDuration(130L).start()
                    }
                }
                .start()
        }
    }

    private fun showCompetitionPopupInternal(data: PillHudData) {
        val wm = windowManager ?: return
        detachPopupInternal()
        mainHandler.removeCallbacks(hidePillRunnable)

        val metrics = context.resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(dp(320))
        val screenHeight = metrics.heightPixels.coerceAtLeast(dp(480))
        val cardWidth = minOf(screenWidth - dp(36), dp(360))
        val stateColor = colorForState(data.neuroState)

        val scrim = BackAwareOverlayRoot(context) { dismissPopupInternal() }.apply {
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

        // Header Row: NeuroCore icon + Title + Status Pill + Close (X)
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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val statusChip = TextView(context).apply {
            text = "${data.todayCount}/${data.dailyLimit} • ${data.neuroState.badgeLabel}"
            setTextColor(stateColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#242421"))
                setStroke(dp(1), stateColor)
            }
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
        headerRow.addView(statusChip)
        headerRow.addView(closeBtn)
        card.addView(headerRow)

        val subtitle = TextView(context).apply {
            text = "Lower count wins today"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(10)
            }
        }
        card.addView(subtitle)

        // Table Header Row: Rank | Player | Reels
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
        card.addView(tableHeader)

        // Leaderboard Rows (Real You + Real Room Friends only — zero fake players)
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
            card.addView(buildLeaderboardRow(rank, entry))
        }

        // Clean Invite CTA rows when fewer than 3 real friends exist
        val inviteSlots = (3 - data.friends.size).coerceAtLeast(0)
        val invitePrompts = listOf(
            "Challenge a friend",
            "Invite your study partner",
            "Battle a roommate"
        )
        for (i in 0 until inviteSlots) {
            val slotRank = rankedDisplay.size + i + 1
            card.addView(buildInviteRow(slotRank, invitePrompts[i % invitePrompts.size], data.inviteCode))
        }

        // Divider
        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#2C2C29"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(12)
            }
        }
        card.addView(divider)

        // Hide Counter Quick Section
        val snoozeLabel = TextView(context).apply {
            text = "Hide reel counter for"
            setTextColor(Color.parseColor("#9CA3AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        card.addView(snoozeLabel)

        val snoozeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val btn1Hr = buildDarkActionButton("1 hr", marginEndDp = 5) {
            dismissPopupAndPillForSnooze(1)
        }
        val btn24Hr = buildDarkActionButton("24 hr", marginStartDp = 5) {
            dismissPopupAndPillForSnooze(24)
        }
        snoozeRow.addView(btn1Hr)
        snoozeRow.addView(btn24Hr)
        card.addView(snoozeRow)

        // Bottom App Launch Actions: Open MindPulse | Open Battles
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val btnOpenApp = TextView(context).apply {
            text = "Open MindPulse"
            setTextColor(Color.parseColor("#E5E7EB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                marginEnd = dp(5)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#252522"))
                setStroke(dp(1), Color.parseColor("#3A3A36"))
            }
            setOnClickListener {
                dismissPopupInternal()
                openMindPulseTab(null)
            }
        }

        val btnOpenBattles = TextView(context).apply {
            text = "Open Battles"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                marginStart = dp(5)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#2563EB"))
            }
            setOnClickListener {
                dismissPopupInternal()
                openMindPulseTab("battles")
            }
        }

        bottomRow.addView(btnOpenApp)
        bottomRow.addView(btnOpenBattles)
        card.addView(bottomRow)

        val scrollWrapper = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                cardWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                val maxVertMargin = (screenHeight * 0.08f).toInt().coerceAtLeast(dp(24))
                topMargin = maxVertMargin
                bottomMargin = maxVertMargin
            }
            addView(card)
        }

        scrim.addView(scrollWrapper)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val added = runCatching {
            wm.addView(scrim, params)
            trackedPopupViews.add(scrim)
            popupRoot = scrim
            popupActive = true
            activePopupKind = PopupKind.COMPETITION
        }.isSuccess

        if (!added) {
            popupActive = false
            activePopupKind = null
        }
    }

    private fun showHideSheetInternal(data: PillHudData) {
        val wm = windowManager ?: return
        detachPopupInternal()
        mainHandler.removeCallbacks(hidePillRunnable)

        val scrim = BackAwareOverlayRoot(context) { dismissPopupInternal() }.apply {
            setBackgroundColor(Color.parseColor("#A6000000"))
            setOnClickListener { dismissPopupInternal() }
        }

        val sheet = LinearLayout(context).apply {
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

        val switchToCompetition = TextView(context).apply {
            text = "View Live Competition"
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
                showCompetitionPopupInternal(data)
            }
        }
        sheet.addView(switchToCompetition)

        scrim.addView(sheet)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val added = runCatching {
            wm.addView(scrim, params)
            trackedPopupViews.add(scrim)
            popupRoot = scrim
            popupActive = true
            activePopupKind = PopupKind.HIDE_SHEET
        }.isSuccess

        if (!added) {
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
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            if (marginStartDp > 0) marginStart = dp(marginStartDp)
            if (marginEndDp > 0) marginEnd = dp(marginEndDp)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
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
        neuroBitmapCache[state] ?: NeuroCoreBitmapRenderer.render(state, sizePx).also {
            neuroBitmapCache[state] = it
        }

    private fun cachedAvatarBitmap(avatarId: AvatarId, sizePx: Int): Bitmap =
        avatarBitmapCache[avatarId] ?: AvatarBitmapRenderer.render(avatarId, sizePx).also {
            avatarBitmapCache[avatarId] = it
        }

    private fun ensureSpeedBumpAttached() {
        if (speedBumpContainer != null) return
        hideSpeedBumpBannerInternal()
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

    companion object {
        private const val LONG_PRESS_TIMEOUT_MS = 460L
        private const val DEFAULT_PREVIEW_DURATION_MS = 12_000L
    }
}
