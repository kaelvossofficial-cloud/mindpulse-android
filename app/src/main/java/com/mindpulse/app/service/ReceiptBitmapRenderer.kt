package com.mindpulse.app.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.SupportedPlatform
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReceiptBitmapRenderer {

    fun render(summary: DailySummary): Bitmap {
        val width = 900
        val height = 1220
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Outer obsidian mat
        canvas.drawColor(Color.parseColor("#141518"))

        val left = 72f
        val right = width - 72f
        val top = 76f
        val bottom = height - 92f
        val teethCount = 22
        val toothW = (right - left) / teethCount
        val toothH = 22f

        // Thermal cream paper with serrated zigzag bottom edge
        val paperPath = Path().apply {
            moveTo(left, top)
            lineTo(right, top)
            lineTo(right, bottom - toothH)
            for (i in teethCount - 1 downTo 0) {
                val xMid = left + (i + 0.5f) * toothW
                val xLeft = left + i * toothW
                lineTo(xMid, bottom)
                lineTo(xLeft, bottom - toothH)
            }
            close()
        }

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#33000000")
        }
        canvas.save()
        canvas.translate(0f, 12f)
        canvas.drawPath(paperPath, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#FAF7F0")
        }
        canvas.drawPath(paperPath, paperPaint)

        val inkColor = Color.parseColor("#111827")
        val mutedColor = Color.parseColor("#6B7280")
        val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        val serifNormal = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        val sansBlack = Typeface.create("sans-serif-black", Typeface.BOLD)

        val stateColor = when (summary.neuroState) {
            NeuroState.FRESH -> Color.parseColor("#059669")
            NeuroState.STRAINED -> Color.parseColor("#D97706")
            NeuroState.CRACKING -> Color.parseColor("#EA580C")
            NeuroState.FRIED -> Color.parseColor("#DC2626")
        }

        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textAlign = Paint.Align.CENTER
            typeface = sansBlack
            textSize = 48f
        }
        canvas.drawText("MINDPULSE", width / 2f, top + 96f, centerPaint)

        val formattedDate = runCatching {
            val d = LocalDate.parse(summary.dateKey)
            d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.US))
        }.getOrDefault("Today")

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textAlign = Paint.Align.CENTER
            typeface = serifNormal
            textSize = 27f
        }
        canvas.drawText("$formattedDate • Today's bill", width / 2f, top + 140f, datePaint)

        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#D1CDC4")
            pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }

        val padX = left + 56f
        val endX = right - 56f
        var y = top + 186f
        canvas.drawLine(padX, y, endX, y, dashPaint)
        y += 66f

        val activePlatforms = listOf(
            SupportedPlatform.YOUTUBE,
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.FACEBOOK,
            SupportedPlatform.SNAPCHAT
        ).let { all ->
            val nonZero = all.filter { summary.countFor(it) > 0 }
            if (nonZero.isNotEmpty()) nonZero else listOf(
                SupportedPlatform.YOUTUBE,
                SupportedPlatform.INSTAGRAM,
                SupportedPlatform.FACEBOOK
            )
        }

        val itemTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            typeface = serifNormal
            textSize = 35f
        }
        val itemSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            typeface = serifNormal
            textSize = 25f
        }
        val itemRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textAlign = Paint.Align.RIGHT
            typeface = serifNormal
            fontFeatureSettings = "tnum"
            textSize = 35f
        }

        for (platform in activePlatforms) {
            val cnt = summary.countFor(platform)
            val secs = MetricsCalculator.estimateWatchTimeSeconds(cnt)
            val timeStr = if (cnt == 0) "0m" else MetricsCalculator.formatSecondsDuration(secs)
            canvas.drawText(platform.displayName, padX, y, itemTitlePaint)
            canvas.drawText(timeStr, endX, y, itemRightPaint)
            y += 33f
            canvas.drawText("$cnt ${if (cnt == 1) "reel" else "reels"}", padX, y, itemSubPaint)
            y += 68f
        }

        val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = inkColor
        }
        canvas.drawLine(padX, y, endX, y, solidPaint)
        y += 72f

        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            typeface = sansBlack
            textSize = 50f
        }
        val totalValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stateColor
            textAlign = Paint.Align.RIGHT
            typeface = sansBlack
            fontFeatureSettings = "tnum"
            textSize = 50f
        }
        val totalTime = if (summary.totalCount == 0) {
            "0m"
        } else {
            MetricsCalculator.formatSecondsDuration(MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount))
        }
        canvas.drawText("TOTAL", padX, y, totalLabelPaint)
        canvas.drawText(totalTime, endX, y, totalValPaint)
        y += 46f

        canvas.drawLine(padX, y, endX, y, dashPaint)
        y += 72f

        val pacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textAlign = Paint.Align.CENTER
            typeface = sansBlack
            textSize = 38f
        }
        canvas.drawText(MetricsCalculator.formatAnnualPaceHeadline(summary.totalCount), width / 2f, y, pacePaint)
        y += 50f

        canvas.drawLine(padX, y, endX, y, dashPaint)

        val footerY = y + 76f
        val noRefundsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.14f
            textSize = 23f
        }
        canvas.drawText("NO REFUNDS.", padX, footerY + 12f, noRefundsPaint)

        // Rotated ink rubber stamp on bottom right
        val stampLines = MetricsCalculator.receiptStampLabel(summary.neuroState, summary.totalCount).split("\n")
        val stampCx = endX - 118f
        val stampCy = footerY - 6f
        val stampW = 228f
        val stampH = 82f
        val stampRect = RectF(-stampW / 2f, -stampH / 2f, stampW / 2f, stampH / 2f)

        val stampBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = stateColor
        }
        val stampTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stateColor
            textAlign = Paint.Align.CENTER
            typeface = sansBlack
            letterSpacing = 0.06f
            textSize = 24f
        }

        canvas.save()
        canvas.translate(stampCx, stampCy)
        canvas.rotate(-8.5f)
        canvas.drawRoundRect(stampRect, 12f, 12f, stampBorder)
        if (stampLines.size >= 2) {
            canvas.drawText(stampLines[0], 0f, -6f, stampTextPaint)
            canvas.drawText(stampLines[1], 0f, 22f, stampTextPaint)
        } else {
            canvas.drawText(stampLines.firstOrNull().orEmpty(), 0f, 8f, stampTextPaint)
        }
        canvas.restore()

        val subtitleBottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textAlign = Paint.Align.CENTER
            typeface = serifBold
            textSize = 22f
        }
        canvas.drawText("mindpulse.app • On-Device Focus Tracker", width / 2f, height - 36f, subtitleBottomPaint)

        return bitmap
    }
}
