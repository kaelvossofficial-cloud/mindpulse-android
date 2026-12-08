package com.mindpulse.app

import android.app.Application
import android.content.Intent
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.service.FloatingOverlayManager
import com.mindpulse.app.service.PillActionCallbacks
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class MindPulseApplication : Application() {

    @Inject
    lateinit var repository: MindPulseRepository

    @Inject
    lateinit var overlayManager: FloatingOverlayManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        overlayManager.setCallbacks(object : PillActionCallbacks {
            override fun onSnoozePillHours(hours: Int) {
                appScope.launch {
                    repository.snoozeFloatingPill(hours)
                }
            }

            override fun onOpenApp(startTab: String?) {
                val intent = Intent(this@MindPulseApplication, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    if (startTab != null) {
                        putExtra(MainActivity.EXTRA_START_TAB, startTab)
                    }
                }
                startActivity(intent)
            }

            override fun onShareInvite(inviteCode: String) {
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
                startActivity(chooser)
            }
        })

        appScope.launch {
            repository.initialize()
        }
    }
}
