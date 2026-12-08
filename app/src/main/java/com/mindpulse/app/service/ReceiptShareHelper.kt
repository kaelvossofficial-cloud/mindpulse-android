package com.mindpulse.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import java.io.File
import java.io.FileOutputStream

object ReceiptShareHelper {

    fun shareReceiptPng(context: Context, summary: DailySummary) {
        val watchTime = if (summary.totalCount == 0) {
            "0m"
        } else {
            MetricsCalculator.formatSecondsDuration(
                MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount)
            )
        }
        val paceHeadline = MetricsCalculator.formatAnnualPaceHeadline(summary.totalCount)
        val caption = "My MindPulse Bill (${summary.dateKey}): ${summary.totalCount} reels ($watchTime). $paceHeadline"

        val uri = runCatching {
            val bitmap = ReceiptBitmapRenderer.render(summary)
            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val outFile = File(receiptsDir, "mindpulse_bill_${summary.dateKey}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()

        val sendIntent = if (uri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, caption)
            }
        }

        val chooser = Intent.createChooser(sendIntent, "Share MindPulse Bill").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (uri != null) {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(chooser)
    }
}
