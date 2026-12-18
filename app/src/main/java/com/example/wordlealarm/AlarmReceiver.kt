package com.example.wordlealarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(AlarmScheduler.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("alarm_enabled", false)) return

        val days = AlarmScheduler.getDays(context)
        if (days.isEmpty()) {
            // One-time alarm: turn off after firing
            prefs.edit().putBoolean("alarm_enabled", false).apply()
        } else {
            // Recurring alarm: queue the next day right away
            AlarmScheduler.scheduleNext(context)
        }

        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
