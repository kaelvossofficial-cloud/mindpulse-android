package com.mindpulse.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        runCatching { BrainStateWidget().updateAll(appContext) }
        runCatching { ScrollBattleWidget().updateAll(appContext) }
    }

    fun isPinSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
    }

    fun pinBrainStateWidget(context: Context): Boolean {
        if (!isPinSupported(context)) return false
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, BrainStateWidgetReceiver::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }

    fun pinScrollBattleWidget(context: Context): Boolean {
        if (!isPinSupported(context)) return false
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, ScrollBattleWidgetReceiver::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }
}
