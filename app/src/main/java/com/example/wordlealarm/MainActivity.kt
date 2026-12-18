package com.example.wordlealarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val audioPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE).edit()
                .putString("ringtone_uri", uri.toString())
                .apply()
            statusText.text = "Custom ringtone saved."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 96, 64, 64)
        }

        val timePicker = TimePicker(this).apply {
            setIs24HourView(true)
        }

        val pinInput = EditText(this).apply {
            hint = "Backup PIN (default: 0000)"
            setText(prefs.getString("backup_pin", "0000"))
        }

        val pickAudioBtn = Button(this).apply {
            text = "Pick Custom Ringtone / Audio"
            setOnClickListener { audioPicker.launch(arrayOf("audio/*")) }
        }

        val setAlarmBtn = Button(this).apply {
            text = "Set Wordle Alarm"
        }

        statusText = TextView(this).apply {
            text = "No alarm set."
            textSize = 15f
            setPadding(0, 32, 0, 0)
        }

        setAlarmBtn.setOnClickListener {
            val pin = pinInput.text.toString().trim().ifEmpty { "0000" }
            prefs.edit().putString("backup_pin", pin).apply()

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, timePicker.hour)
                set(Calendar.MINUTE, timePicker.minute)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val alarmManager = getSystemService(AlarmManager::class.java)
            val intent = Intent(this, AlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val showIntent = PendingIntent.getActivity(
                this, 1, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(cal.timeInMillis, showIntent),
                pendingIntent
            )

            Thread { WordleFetcher.fetchAndCacheToday(this) }.start()

            val formatted = "%02d:%02d".format(timePicker.hour, timePicker.minute)
            statusText.text = "Alarm set for $formatted."
            Toast.makeText(this, "Alarm set for $formatted", Toast.LENGTH_SHORT).show()
        }

        layout.addView(timePicker)
        layout.addView(pinInput)
        layout.addView(pickAudioBtn)
        layout.addView(setAlarmBtn)
        layout.addView(statusText)
        setContentView(layout)
    }
}
