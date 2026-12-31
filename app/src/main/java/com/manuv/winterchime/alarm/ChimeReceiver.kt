package com.manuv.winterchime.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.manuv.winterchime.audio.ChimePlayer
import com.manuv.winterchime.data.ChimePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent?.action == ChimeScheduler.ACTION_PAUSE) {
                    ChimeScheduler.cancel(appContext)
                    return@launch
                }

                val prefs = ChimePreferences(appContext)
                val settings = prefs.getCurrent()
                if (settings.isActive) {
                    ChimePlayer.playFeedback(appContext, settings.chimeSound, settings.outputMode)
                    ChimeScheduler.scheduleNext(appContext, settings.intervalMinutes)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
