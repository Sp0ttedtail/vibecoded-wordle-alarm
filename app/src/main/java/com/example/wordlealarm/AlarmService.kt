package com.example.wordlealarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AlarmService : Service() {
    private var mediaPlayer: MediaPlayer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlarm()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_TEST, null -> {
                val isTest = intent?.action == ACTION_TEST
                val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)
                val uriString = prefs.getString("ringtone_uri", null)
                val soundUri = if (!uriString.isNullOrBlank()) {
                    Uri.parse(uriString)
                } else {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                }

                createNotificationChannel()
                val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra("is_test", isTest)
                }
                val pendingIntent = PendingIntent.getActivity(
                    this, 0, fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(if (isTest) "Wordle Alarm (Test)" else "Wordle Alarm")
                    .setContentText("Enter today's Wordle answer to stop")
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(true)
                    .setFullScreenIntent(pendingIntent, true)
                    .build()

                startForeground(1, notification)
                startAudio(soundUri)

                try {
                    startActivity(fullScreenIntent)
                } catch (_: Exception) {
                    // Full-screen notification handles lock-screen launch if direct start is restricted
                }

                // Refresh Wordle cache in background without blocking audio
                Thread { WordleFetcher.fetchAndCacheToday(applicationContext) }.start()
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private fun startAudio(uri: Uri) {
        stopAudio()
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setDataSource(applicationContext, uri)
            isLooping = true
            prepare()
            start()
        }
    }

    private fun stopAudio() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private fun stopAlarm() {
        stopAudio()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Wordle Alarm", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "wordle_alarm_channel"
        const val ACTION_START = "com.example.wordlealarm.START"
        const val ACTION_TEST = "com.example.wordlealarm.TEST"
        const val ACTION_STOP = "com.example.wordlealarm.STOP"
    }
}
 
