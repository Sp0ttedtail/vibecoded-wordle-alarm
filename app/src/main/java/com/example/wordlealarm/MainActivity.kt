package com.example.wordlealarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var timeBtn: Button
    private var selectedHour = 7
    private var selectedMinute = 0

    private val audioFilePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            saveRingtone(uri, "Custom audio file")
        }
    }

    private val systemRingtonePicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri: Uri? = result.data?.getParcelableExtra(
                RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java
            )
            if (uri != null) {
                val title = RingtoneManager.getRingtone(this, uri)?.getTitle(this) ?: "System ringtone"
                saveRingtone(uri, title)
            }
        }
    }

    private fun saveRingtone(uri: Uri, label: String) {
        getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE).edit()
            .putString("ringtone_uri", uri.toString())
            .putString("ringtone_label", label)
            .apply()
        updateStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
        }

        val heading = TextView(this).apply {
            text = "Wordle Alarm"
            textSize = 26f
            setPadding(0, 0, 0, 24)
        }

        timeBtn = Button(this).apply {
            text = "Time: %02d:%02d (Tap to change)".format(selectedHour, selectedMinute)
            setOnClickListener {
                val picker = MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_24H)
                    .setHour(selectedHour)
                    .setMinute(selectedMinute)
                    .setTitleText("Select alarm time (24h)")
                    .build()
                picker.addOnPositiveButtonClickListener {
                    selectedHour = picker.hour
                    selectedMinute = picker.minute
                    timeBtn.text = "Time: %02d:%02d (Tap to change)".format(selectedHour, selectedMinute)
                }
                picker.show(supportFragmentManager, "time_picker")
            }
        }

        val pickSystemBtn = Button(this).apply {
            text = "Pick Phone Ringtone / Alarm Sound"
            setOnClickListener {
                val currentUri = prefs.getString("ringtone_uri", null)?.let { Uri.parse(it) }
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(
                        RingtoneManager.EXTRA_RINGTONE_TYPE,
                        RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE or RingtoneManager.TYPE_NOTIFICATION
                    )
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                }
                systemRingtonePicker.launch(intent)
            }
        }

        val pickFileBtn = Button(this).apply {
            text = "Pick Audio File (.mp3 / .wav / .ogg)"
            setOnClickListener { audioFilePicker.launch(arrayOf("audio/*")) }
        }

        val pinInput = EditText(this).apply {
            hint = "Backup PIN (default: 0000)"
            setText(prefs.getString("backup_pin", "0000"))
        }

        val setAlarmBtn = Button(this).apply {
            text = "Set Alarm"
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text.toString().trim().ifEmpty { "0000" }
                prefs.edit()
                    .putString("backup_pin", pin)
                    .putInt("alarm_hour", selectedHour)
                    .putInt("alarm_minute", selectedMinute)
                    .apply()

                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, selectedHour)
                    set(Calendar.MINUTE, selectedMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }

                val alarmManager = ctx.getSystemService(AlarmManager::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    ctx, 0, Intent(ctx, AlarmReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val showIntent = PendingIntent.getActivity(
                    ctx, 1, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(cal.timeInMillis, showIntent),
                    pendingIntent
                )

                Thread { WordleFetcher.fetchAndCacheToday(ctx.applicationContext) }.start()
                updateStatus()
                Toast.makeText(
                    ctx,
                    "Alarm set for %02d:%02d".format(selectedHour, selectedMinute),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val testAlarmBtn = Button(this).apply {
            text = "Test Alarm Now (Wordle Lock)"
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text.toString().trim().ifEmpty { "0000" }
                prefs.edit().putString("backup_pin", pin).apply()
                Thread { WordleFetcher.fetchAndCacheToday(ctx.applicationContext) }.start()
                val testIntent = Intent(ctx, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_TEST
                }
                ContextCompat.startForegroundService(ctx, testIntent)
            }
        }

        statusText = TextView(this).apply {
            textSize = 15f
            setPadding(0, 28, 0, 0)
        }

        layout.addView(heading)
        layout.addView(timeBtn)
        layout.addView(pickSystemBtn)
        layout.addView(pickFileBtn)
        layout.addView(pinInput)
        layout.addView(setAlarmBtn)
        layout.addView(testAlarmBtn)
        layout.addView(statusText)
        setContentView(layout)

        selectedHour = prefs.getInt("alarm_hour", 7)
        selectedMinute = prefs.getInt("alarm_minute", 0)
        timeBtn.text = "Time: %02d:%02d (Tap to change)".format(selectedHour, selectedMinute)
        updateStatus()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)
        val label = prefs.getString("ringtone_label", "Default alarm sound")
        val time = "%02d:%02d".format(
            prefs.getInt("alarm_hour", selectedHour),
            prefs.getInt("alarm_minute", selectedMinute)
        )
        statusText.text = "Armed: $time  |  Sound: $label"
    }
}
