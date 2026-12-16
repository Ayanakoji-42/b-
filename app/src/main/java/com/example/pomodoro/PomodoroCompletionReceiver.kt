package com.example.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CadenceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PomodoroCompletionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? CadenceApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app?.pomodoroManager?.checkAndFinalizeIfComplete(postNotification = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
