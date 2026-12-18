package com.example.wordlealarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Typeface
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var soundValueText: TextView
    private lateinit var timeValueText: TextView
    private var selectedHour = 7
    private var selectedMinute = 0
    private var use24Hour = true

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
        updateUI()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)
        selectedHour = prefs.getInt("alarm_hour", 7)
        selectedMinute = prefs.getInt("alarm_minute", 0)
        use24Hour = prefs.getBoolean("use_24h", true)

        val scrollView = ScrollView(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(36), dp(20), dp(28))
        }

        // Header
        val titleText = TextView(this).apply {
            text = "Wordle Alarm"
            textSize = 30f
            setTypeface(typeface, Typeface.BOLD)
        }
        val subtitleText = TextView(this).apply {
            text = "Locked until you solve today's Wordle"
            textSize = 14f
            alpha = 0.72f
            setPadding(0, dp(4), 0, dp(20))
        }

        // Status banner card
        val statusCard = createCard().apply {
            setContentPadding(dp(16), dp(14), dp(16), dp(14))
        }
        statusText = TextView(this).apply {
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
        }
        statusCard.addView(statusText)

        // Clock & 12h/24h card
        val timeCard = createCard().apply {
            setContentPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val timeLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val timeHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val timeLabel = TextView(this).apply {
            text = "ALARM TIME"
            textSize = 12f
            alpha = 0.7f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val toggleGroup = MaterialButtonToggleGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        val btn12h = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = View.generateViewId()
            text = "12h"
            insetTop = 0
            insetBottom = 0
        }
        val btn24h = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = View.generateViewId()
            text = "24h"
            insetTop = 0
            insetBottom = 0
        }
        toggleGroup.addView(btn12h)
        toggleGroup.addView(btn24h)
        toggleGroup.check(if (use24Hour) btn24h.id else btn12h.id)

        toggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            use24Hour = (checkedId == btn24h.id)
            prefs.edit().putBoolean("use_24h", use24Hour).apply()
            updateUI()
        }

        timeHeaderRow.addView(timeLabel)
        timeHeaderRow.addView(toggleGroup)

        timeValueText = TextView(this).apply {
            textSize = 44f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(12))
        }

        val changeTimeBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Choose Time"
            setOnClickListener {
                val picker = MaterialTimePicker.Builder()
                    .setTimeFormat(if (use24Hour) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
                    .setHour(selectedHour)
                    .setMinute(selectedMinute)
                    .setTitleText("Select alarm time")
                    .build()
                picker.addOnPositiveButtonClickListener {
                    selectedHour = picker.hour
                    selectedMinute = picker.minute
                    updateUI()
                }
                picker.show(supportFragmentManager, "time_picker")
            }
        }

        timeLayout.addView(timeHeaderRow)
        timeLayout.addView(timeValueText)
        timeLayout.addView(changeTimeBtn)
        timeCard.addView(timeLayout)

        // Sound card
        val soundCard = createCard().apply {
            setContentPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val soundLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val soundLabel = TextView(this).apply {
            text = "SOUND"
            textSize = 12f
            alpha = 0.7f
            setTypeface(typeface, Typeface.BOLD)
        }
        soundValueText = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(6), 0, dp(12))
        }
        val pickSystemBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Phone Ringtone / Alarm Sound"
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
        val pickFileBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Custom Audio File (.mp3 / .wav / .ogg)"
            setOnClickListener { audioFilePicker.launch(arrayOf("audio/*")) }
        }
        soundLayout.addView(soundLabel)
        soundLayout.addView(soundValueText)
        soundLayout.addView(pickSystemBtn)
        soundLayout.addView(pickFileBtn)
        soundCard.addView(soundLayout)

        // Backup PIN card
        val pinCard = createCard().apply {
            setContentPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val pinLayout = TextInputLayout(this).apply {
            hint = "Backup PIN (offline / fallback)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val pinInput = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setText(prefs.getString("backup_pin", "0000"))
        }
        pinLayout.addView(pinInput)
        pinCard.addView(pinLayout)

        // Action buttons
        val setAlarmBtn = MaterialButton(this).apply {
            text = "Arm Alarm"
            cornerRadius = dp(16)
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text?.toString()?.trim().orEmpty().ifEmpty { "0000" }
                prefs.edit()
                    .putString("backup_pin", pin)
                    .putInt("alarm_hour", selectedHour)
                    .putInt("alarm_minute", selectedMinute)
                    .putBoolean("use_24h", use24Hour)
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
                updateUI()
                Toast.makeText(ctx, "Alarm armed for ${formatTime(selectedHour, selectedMinute)}", Toast.LENGTH_SHORT).show()
            }
        }

        val testAlarmBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Test Alarm Now (Wordle Lock)"
            cornerRadius = dp(16)
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text?.toString()?.trim().orEmpty().ifEmpty { "0000" }
                prefs.edit().putString("backup_pin", pin).apply()
                Thread { WordleFetcher.fetchAndCacheToday(ctx.applicationContext) }.start()
                val testIntent = Intent(ctx, AlarmService::class.java).apply {
                    action = AlarmService.ACTION_TEST
                }
                ContextCompat.startForegroundService(ctx, testIntent)
            }
        }

        root.addView(titleText)
        root.addView(subtitleText)
        root.addView(statusCard)
        root.addView(spacer(14))
        root.addView(timeCard)
        root.addView(spacer(14))
        root.addView(soundCard)
        root.addView(spacer(14))
        root.addView(pinCard)
        root.addView(spacer(20))
        root.addView(setAlarmBtn)
        root.addView(spacer(10))
        root.addView(testAlarmBtn)

        scrollView.addView(root)
        setContentView(scrollView)
        updateUI()
    }

    private fun createCard(): MaterialCardView {
        return MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun spacer(heightDp: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(heightDp)
            )
        }
    }

    private fun formatTime(hour24: Int, minute: Int): String {
        return if (use24Hour) {
            "%02d:%02d".format(Locale.getDefault(), hour24, minute)
        } else {
            val period = if (hour24 >= 12) "PM" else "AM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            "%d:%02d %s".format(Locale.getDefault(), hour12, minute, period)
        }
    }

    private fun updateUI() {
        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)
        val label = prefs.getString("ringtone_label", "Default alarm sound") ?: "Default alarm sound"
        val armedHour = prefs.getInt("alarm_hour", selectedHour)
        val armedMinute = prefs.getInt("alarm_minute", selectedMinute)

        timeValueText.text = formatTime(selectedHour, selectedMinute)
        soundValueText.text = label
        statusText.text = "Armed for ${formatTime(armedHour, armedMinute)}  •  ${if (use24Hour) "24h" else "12h"}"
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
