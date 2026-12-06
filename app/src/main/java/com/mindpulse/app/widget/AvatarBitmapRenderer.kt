package com.mindpulse.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.mindpulse.app.domain.model.AvatarId

object AvatarBitmapRenderer {

    fun render(avatarId: AvatarId, sizePx: Int = 128): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.30f

        val bgColor = avatarId.containerColor.toArgb()
        val primary = avatarId.primaryColor.toArgb()
        val secondary = avatarId.secondaryColor.toArgb()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = bgColor
        }
        canvas.drawCircle(cx, cy, sizePx * 0.48f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.045f
            color = primary
            alpha = 110
        }
        canvas.drawCircle(cx, cy, sizePx * 0.455f, borderPaint)

        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = primary
        }
        val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = secondary
        }
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#111827")
        }
        val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.11f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.parseColor("#111827")
        }
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#A6FDA4AF")
        }

        when (avatarId) {
            AvatarId.MOCHI -> {
                canvas.drawCircle(cx, cy + r * 0.10f, r * 0.92f, primaryPaint)
                canvas.drawCircle(cx - r * 0.52f, cy + r * 0.18f, r * 0.62f, primaryPaint)
                canvas.drawCircle(cx + r * 0.52f, cy + r * 0.18f, r * 0.62f, primaryPaint)
                canvas.drawCircle(cx, cy - r * 0.96f, r * 0.24f, secondaryPaint)
                drawCuteFace(canvas, cx, cy + r * 0.12f, r * 0.85f, inkPaint, whitePaint, blushPaint, inkStroke, false)
            }
            AvatarId.PIP -> {
                val ears = Path().apply {
                    moveTo(cx - r * 0.82f, cy - r * 0.2f)
                    lineTo(cx - r * 0.92f, cy - r * 1.02f)
                    lineTo(cx - r * 0.25f, cy - r * 0.68f)
                    close()
                    moveTo(cx + r * 0.82f, cy - r * 0.2f)
                    lineTo(cx + r * 0.92f, cy - r * 1.02f)
                    lineTo(cx + r * 0.25f, cy - r * 0.68f)
                    close()
                }
                canvas.drawPath(ears, primaryPaint)
                val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#10B981")
                }
                canvas.drawOval(RectF(cx, cy - r * 1.25f, cx + r * 0.45f, cy - r * 0.95f), leafPaint)
                canvas.drawOval(RectF(cx - r * 0.96f, cy - r * 0.72f, cx + r * 0.96f, cy + r * 0.84f), primaryPaint)
                val creamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#FFF7ED")
                }
                canvas.drawOval(RectF(cx - r * 0.60f, cy + r * 0.05f, cx + r * 0.60f, cy + r * 0.72f), creamPaint)
                drawCuteFace(canvas, cx, cy + r * 0.08f, r * 0.85f, inkPaint, whitePaint, blushPaint, inkStroke, false)
            }
            AvatarId.BOBA -> {
                canvas.drawCircle(cx - r * 0.68f, cy - r * 0.64f, r * 0.38f, primaryPaint)
                canvas.drawCircle(cx + r * 0.68f, cy - r * 0.64f, r * 0.38f, primaryPaint)
                canvas.drawCircle(cx - r * 0.68f, cy - r * 0.64f, r * 0.20f, secondaryPaint)
                canvas.drawCircle(cx + r * 0.68f, cy - r * 0.64f, r * 0.20f, secondaryPaint)
                canvas.drawCircle(cx, cy + r * 0.06f, r * 0.92f, primaryPaint)
                val creamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#FAF5FF")
                }
                canvas.drawOval(RectF(cx - r * 0.42f, cy + r * 0.08f, cx + r * 0.42f, cy + r * 0.64f), creamPaint)
                drawCuteFace(canvas, cx, cy + r * 0.04f, r * 0.85f, inkPaint, whitePaint, blushPaint, inkStroke, false)
            }
            AvatarId.KIBO -> {
                val antPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.13f
                    strokeCap = Paint.Cap.ROUND
                    color = primary
                }
                canvas.drawLine(cx, cy - r * 0.72f, cx, cy - r * 1.15f, antPaint)
                val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#10B981")
                }
                canvas.drawCircle(cx, cy - r * 1.18f, r * 0.18f, tipPaint)
                canvas.drawRoundRect(
                    RectF(cx - r * 0.94f, cy - r * 0.72f, cx + r * 0.94f, cy + r * 0.82f),
                    r * 0.48f, r * 0.48f, primaryPaint
                )
                val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#0F172A")
                }
                canvas.drawRoundRect(
                    RectF(cx - r * 0.72f, cy - r * 0.38f, cx + r * 0.72f, cy + r * 0.48f),
                    r * 0.30f, r * 0.30f, visorPaint
                )
                val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#60A5FA")
                }
                canvas.drawOval(RectF(cx - r * 0.45f, cy - r * 0.12f, cx - r * 0.17f, cy + r * 0.12f), ledPaint)
                canvas.drawOval(RectF(cx + r * 0.17f, cy - r * 0.12f, cx + r * 0.45f, cy + r * 0.12f), ledPaint)
                val ledSmile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.09f
                    strokeCap = Paint.Cap.ROUND
                    color = Color.parseColor("#34D399")
                }
                canvas.drawArc(RectF(cx - r * 0.22f, cy + r * 0.06f, cx + r * 0.22f, cy + r * 0.30f), 20f, 140f, false, ledSmile)
            }
            AvatarId.LUMI -> {
                val tufts = Path().apply {
                    moveTo(cx - r * 0.85f, cy - r * 0.3f)
                    lineTo(cx - r * 0.95f, cy - r * 0.96f)
                    lineTo(cx - r * 0.28f, cy - r * 0.65f)
                    moveTo(cx + r * 0.85f, cy - r * 0.3f)
                    lineTo(cx + r * 0.95f, cy - r * 0.96f)
                    lineTo(cx + r * 0.28f, cy - r * 0.65f)
                }
                canvas.drawPath(tufts, primaryPaint)
                canvas.drawCircle(cx, cy + r * 0.06f, r * 0.90f, primaryPaint)
                canvas.drawCircle(cx - r * 0.34f, cy, r * 0.34f, whitePaint)
                canvas.drawCircle(cx + r * 0.34f, cy, r * 0.34f, whitePaint)
                canvas.drawCircle(cx - r * 0.34f, cy, r * 0.12f, inkPaint)
                canvas.drawCircle(cx + r * 0.34f, cy, r * 0.12f, inkPaint)
                val beak = Path().apply {
                    moveTo(cx - r * 0.12f, cy + r * 0.16f)
                    lineTo(cx + r * 0.12f, cy + r * 0.16f)
                    lineTo(cx, cy + r * 0.34f)
                    close()
                }
                val beakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#F59E0B")
                }
                canvas.drawPath(beak, beakPaint)
            }
            AvatarId.NOVA -> {
                canvas.drawCircle(cx, cy, r * 0.88f, primaryPaint)
                canvas.drawCircle(cx - r * 0.08f, cy - r * 0.10f, r * 0.72f, secondaryPaint)
                canvas.drawCircle(cx + r * 0.92f, cy - r * 0.72f, r * 0.16f, primaryPaint)
                drawCuteFace(canvas, cx, cy + r * 0.04f, r * 0.85f, inkPaint, whitePaint, blushPaint, inkStroke, false)
            }
            AvatarId.ZUZU -> {
                val ears = Path().apply {
                    moveTo(cx - r * 0.80f, cy - r * 0.25f)
                    lineTo(cx - r * 0.85f, cy - r * 1.02f)
                    lineTo(cx - r * 0.20f, cy - r * 0.72f)
                    close()
                    moveTo(cx + r * 0.80f, cy - r * 0.25f)
                    lineTo(cx + r * 0.85f, cy - r * 1.02f)
                    lineTo(cx + r * 0.20f, cy - r * 0.72f)
                    close()
                }
                canvas.drawPath(ears, primaryPaint)
                canvas.drawCircle(cx, cy + r * 0.08f, r * 0.90f, primaryPaint)
                drawCuteFace(canvas, cx, cy + r * 0.06f, r * 0.82f, inkPaint, whitePaint, blushPaint, inkStroke, true)
            }
            AvatarId.SORA -> {
                canvas.drawCircle(cx - r * 0.68f, cy - r * 0.66f, r * 0.36f, primaryPaint)
                canvas.drawCircle(cx + r * 0.68f, cy - r * 0.66f, r * 0.36f, primaryPaint)
                canvas.drawCircle(cx, cy + r * 0.06f, r * 0.92f, whitePaint)
                val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.09f
                    color = primary
                }
                canvas.drawCircle(cx, cy + r * 0.06f, r * 0.92f, outline)
                canvas.drawOval(RectF(cx - r * 0.60f, cy - r * 0.22f, cx - r * 0.16f, cy + r * 0.24f), primaryPaint)
                canvas.drawOval(RectF(cx + r * 0.16f, cy - r * 0.22f, cx + r * 0.60f, cy + r * 0.24f), primaryPaint)
                canvas.drawCircle(cx - r * 0.37f, cy + r * 0.01f, r * 0.10f, whitePaint)
                canvas.drawCircle(cx + r * 0.37f, cy + r * 0.01f, r * 0.10f, whitePaint)
                canvas.drawArc(RectF(cx - r * 0.22f, cy + r * 0.20f, cx + r * 0.22f, cy + r * 0.46f), 15f, 150f, false, inkStroke)
            }
        }

        return bitmap
    }

    private fun drawCuteFace(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        inkPaint: Paint,
        whitePaint: Paint,
        blushPaint: Paint,
        inkStroke: Paint,
        isCatMouth: Boolean
    ) {
        val eyeDx = r * 0.36f
        val eyeY = cy - r * 0.08f
        val eyeR = r * 0.14f

        canvas.drawCircle(cx - eyeDx, eyeY, eyeR, inkPaint)
        canvas.drawCircle(cx + eyeDx, eyeY, eyeR, inkPaint)
        canvas.drawCircle(cx - eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f, eyeR * 0.38f, whitePaint)
        canvas.drawCircle(cx + eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f, eyeR * 0.38f, whitePaint)

        canvas.drawOval(RectF(cx - eyeDx - r * 0.22f, eyeY + r * 0.18f, cx - eyeDx + r * 0.04f, eyeY + r * 0.33f), blushPaint)
        canvas.drawOval(RectF(cx + eyeDx - r * 0.04f, eyeY + r * 0.18f, cx + eyeDx + r * 0.22f, eyeY + r * 0.33f), blushPaint)

        if (isCatMouth) {
            val catMouth = Path().apply {
                moveTo(cx - r * 0.22f, cy + r * 0.18f)
                quadTo(cx - r * 0.11f, cy + r * 0.32f, cx, cy + r * 0.18f)
                quadTo(cx + r * 0.11f, cy + r * 0.32f, cx + r * 0.22f, cy + r * 0.18f)
            }
            canvas.drawPath(catMouth, inkStroke)
        } else {
            canvas.drawArc(RectF(cx - r * 0.22f, cy + r * 0.06f, cx + r * 0.22f, cy + r * 0.32f), 15f, 150f, false, inkStroke)
        }
    }
}
