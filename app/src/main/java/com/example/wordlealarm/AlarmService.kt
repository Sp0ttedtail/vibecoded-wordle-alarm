package com.example.wordlealarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

class AlarmService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlarm()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_TEST, null -> {
                val isTest = intent?.action == ACTION_TEST
                val prefs = getSharedPreferences(AlarmScheduler.PREFS, MODE_PRIVATE)
                val label = prefs.getString("alarm_label", "Wordle Alarm").orEmpty().ifBlank { "Wordle Alarm" }
                val vibrateEnabled = prefs.getBoolean("vibrate_enabled", true)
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
                    putExtra("alarm_label", label)
                }
                val pendingIntent = PendingIntent.getActivity(
                    this, 0, fullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(if (isTest) "$label (Test)" else label)
                    .setContentText("Enter today's Wordle answer to stop")
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(true)
                    .setFullScreenIntent(pendingIntent, true)
                    .build()

                startForeground(1, notification)
                startAudio(soundUri)
                if (vibrateEnabled) startVibration()

                try {
                    startActivity(fullScreenIntent)
                } catch (_: Exception) {
                    // Full-screen intent fallback
                }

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

    private fun startVibration() {
        stopVibration()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 700, 500)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0), attrs)
    }

    private fun stopAudio() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private fun stopVibration() {
        vibrator?.cancel()
        vibrator = null
    }

    private fun stopAlarm() {
        stopAudio()
        stopVibration()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Wordle Alarm", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        stopAudio()
        stopVibration()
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
