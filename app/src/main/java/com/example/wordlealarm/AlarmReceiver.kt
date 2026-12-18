package com.example.wordlealarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            WordleFetcher.fetchAndCacheToday(context)
            val serviceIntent = Intent(context, AlarmService::class.java)
            ContextCompat.startForegroundService(context, serviceIntent)
            pending.finish()
        }.start()
    }
}
