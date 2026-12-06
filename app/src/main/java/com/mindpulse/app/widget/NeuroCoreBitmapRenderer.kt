package com.mindpulse.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.mindpulse.app.domain.model.NeuroState

object NeuroCoreBitmapRenderer {

    fun render(state: NeuroState, sizePx: Int = 168): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = sizePx * 0.34f

        val (coreColor, highlightColor, ringColor) = when (state) {
            NeuroState.FRESH -> Triple(
                Color.parseColor("#10B981"),
                Color.parseColor("#34D399"),
                Color.parseColor("#A7F3D0")
            )
            NeuroState.STRAINED -> Triple(
                Color.parseColor("#F59E0B"),
                Color.parseColor("#FBBF24"),
                Color.parseColor("#FDE68A")
            )
            NeuroState.CRACKING -> Triple(
                Color.parseColor("#F97316"),
                Color.parseColor("#FB923C"),
                Color.parseColor("#FED7AA")
            )
            NeuroState.FRIED -> Triple(
                Color.parseColor("#EF4444"),
                Color.parseColor("#F87171"),
                Color.parseColor("#FECACA")
            )
        }

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.045f
            color = ringColor
        }
        canvas.drawCircle(cx, cy, radius * 1.24f, ringPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = coreColor
        }
        val dotRadius = sizePx * 0.032f
        val orbitR = radius * 1.24f
        canvas.drawCircle(cx, cy - orbitR, dotRadius, dotPaint)
        canvas.drawCircle(cx + orbitR * 0.866f, cy + orbitR * 0.5f, dotRadius, dotPaint)
        canvas.drawCircle(cx - orbitR * 0.866f, cy + orbitR * 0.5f, dotRadius, dotPaint)

        val bodyPath = Path()
        for (i in 0 until 6) {
            val angle = Math.toRadians((i * 60 - 90).toDouble())
            val px = cx + (radius * kotlin.math.cos(angle)).toFloat()
            val py = cy + (radius * kotlin.math.sin(angle)).toFloat()
            if (i == 0) bodyPath.moveTo(px, py) else bodyPath.lineTo(px, py)
        }
        bodyPath.close()

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = coreColor
        }
        canvas.drawPath(bodyPath, bodyPaint)

        val facetPath = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius * 0.866f, cy - radius * 0.5f)
            lineTo(cx, cy)
            lineTo(cx - radius * 0.866f, cy - radius * 0.5f)
            close()
        }
        val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = highlightColor
        }
        canvas.drawPath(facetPath, facetPaint)

        if (state == NeuroState.CRACKING || state == NeuroState.FRIED) {
            val crackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.025f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = Color.parseColor("#111827")
            }
            val crack1 = Path().apply {
                moveTo(cx - radius * 0.35f, cy - radius * 0.72f)
                lineTo(cx - radius * 0.1f, cy - radius * 0.38f)
                lineTo(cx - radius * 0.25f, cy - radius * 0.12f)
            }
            canvas.drawPath(crack1, crackPaint)
            if (state == NeuroState.FRIED) {
                val crack2 = Path().apply {
                    moveTo(cx + radius * 0.42f, cy - radius * 0.55f)
                    lineTo(cx + radius * 0.18f, cy - radius * 0.2f)
                    lineTo(cx + radius * 0.36f, cy + radius * 0.1f)
                }
                canvas.drawPath(crack2, crackPaint)
            }
        }

        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#111827")
        }
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#99FDA4AF")
        }
        val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.032f
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#111827")
        }

        val eyeY = cy - radius * 0.05f
        val eyeOffsetX = radius * 0.34f
        val eyeR = radius * 0.13f

        when (state) {
            NeuroState.FRESH -> {
                canvas.drawOval(
                    RectF(cx - eyeOffsetX - eyeR * 1.4f, eyeY + eyeR * 1.1f, cx - eyeOffsetX + eyeR * 0.7f, eyeY + eyeR * 2.1f),
                    blushPaint
                )
                canvas.drawOval(
                    RectF(cx + eyeOffsetX - eyeR * 0.7f, eyeY + eyeR * 1.1f, cx + eyeOffsetX + eyeR * 1.4f, eyeY + eyeR * 2.1f),
                    blushPaint
                )
                canvas.drawCircle(cx - eyeOffsetX, eyeY, eyeR, inkPaint)
                canvas.drawCircle(cx + eyeOffsetX, eyeY, eyeR, inkPaint)
                canvas.drawCircle(cx - eyeOffsetX - eyeR * 0.28f, eyeY - eyeR * 0.28f, eyeR * 0.34f, whitePaint)
                canvas.drawCircle(cx + eyeOffsetX - eyeR * 0.28f, eyeY - eyeR * 0.28f, eyeR * 0.34f, whitePaint)
                val smileRect = RectF(cx - radius * 0.26f, cy + radius * 0.05f, cx + radius * 0.26f, cy + radius * 0.40f)
                canvas.drawArc(smileRect, 15f, 150f, false, inkStroke)
            }
            NeuroState.STRAINED -> {
                canvas.drawLine(cx - eyeOffsetX - eyeR, eyeY, cx - eyeOffsetX + eyeR, eyeY, inkStroke)
                canvas.drawLine(cx + eyeOffsetX - eyeR, eyeY, cx + eyeOffsetX + eyeR, eyeY, inkStroke)
                canvas.drawLine(cx - radius * 0.2f, cy + radius * 0.3f, cx + radius * 0.2f, cy + radius * 0.3f, inkStroke)
            }
            NeuroState.CRACKING -> {
                canvas.drawCircle(cx - eyeOffsetX, eyeY, eyeR * 1.15f, inkStroke)
                canvas.drawCircle(cx + eyeOffsetX, eyeY, eyeR * 0.75f, inkPaint)
                val wavy = Path().apply {
                    moveTo(cx - radius * 0.24f, cy + radius * 0.3f)
                    quadTo(cx - radius * 0.08f, cy + radius * 0.2f, cx, cy + radius * 0.3f)
                    quadTo(cx + radius * 0.08f, cy + radius * 0.4f, cx + radius * 0.24f, cy + radius * 0.3f)
                }
                canvas.drawPath(wavy, inkStroke)
            }
            NeuroState.FRIED -> {
                val xSize = eyeR * 0.95f
                canvas.drawLine(cx - eyeOffsetX - xSize, eyeY - xSize, cx - eyeOffsetX + xSize, eyeY + xSize, inkStroke)
                canvas.drawLine(cx - eyeOffsetX + xSize, eyeY - xSize, cx - eyeOffsetX - xSize, eyeY + xSize, inkStroke)
                canvas.drawLine(cx + eyeOffsetX - xSize, eyeY - xSize, cx + eyeOffsetX + xSize, eyeY + xSize, inkStroke)
                canvas.drawLine(cx + eyeOffsetX + xSize, eyeY - xSize, cx + eyeOffsetX - xSize, eyeY + xSize, inkStroke)
                val frown = RectF(cx - radius * 0.24f, cy + radius * 0.22f, cx + radius * 0.24f, cy + radius * 0.54f)
                canvas.drawArc(frown, 200f, 140f, false, inkStroke)
            }
        }

        return bitmap
    }
}
