package com.example.wordlealarm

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
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var enabledSwitch: MaterialSwitch
    private lateinit var soundValueText: TextView
    private lateinit var timeValueText: TextView
    private lateinit var repeatSummaryText: TextView

    private var selectedHour = 7
    private var selectedMinute = 0
    private var use24Hour = true
    private val selectedDays = mutableSetOf<Int>()
    private val dayButtons = linkedMapOf<Int, MaterialButton>()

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
        getSharedPreferences(AlarmScheduler.PREFS, MODE_PRIVATE).edit()
            .putString("ringtone_uri", uri.toString())
            .putString("ringtone_label", label)
            .apply()
        updateUI()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(AlarmScheduler.PREFS, MODE_PRIVATE)
        selectedHour = prefs.getInt("alarm_hour", 7)
        selectedMinute = prefs.getInt("alarm_minute", 0)
        use24Hour = prefs.getBoolean("use_24h", true)
        selectedDays.addAll(AlarmScheduler.getDays(this))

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
            text = "Recurring alarms locked until Wordle is solved"
            textSize = 14f
            alpha = 0.72f
            setPadding(0, dp(4), 0, dp(18))
        }

        // Enable / status card
        val statusCard = createCard().apply {
            setContentPadding(dp(18), dp(14), dp(18), dp(14))
        }
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val enabledLabel = TextView(this).apply {
            text = "Alarm Active"
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }
        statusText = TextView(this).apply {
            textSize = 13f
            alpha = 0.75f
        }
        statusColumn.addView(enabledLabel)
        statusColumn.addView(statusText)

        enabledSwitch = MaterialSwitch(this).apply {
            isChecked = AlarmScheduler.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                AlarmScheduler.setEnabled(this@MainActivity, checked)
                updateUI()
            }
        }
        statusRow.addView(statusColumn)
        statusRow.addView(enabledSwitch)
        statusCard.addView(statusRow)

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
            setPadding(0, dp(10), 0, dp(10))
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

        // Repeat days card
        val daysCard = createCard().apply {
            setContentPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val daysLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val daysLabel = TextView(this).apply {
            text = "REPEAT DAYS"
            textSize = 12f
            alpha = 0.7f
            setTypeface(typeface, Typeface.BOLD)
        }
        repeatSummaryText = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(4), 0, dp(10))
        }

        val dayNames = mapOf(
            Calendar.MONDAY to "M",
            Calendar.TUESDAY to "T",
            Calendar.WEDNESDAY to "W",
            Calendar.THURSDAY to "T",
            Calendar.FRIDAY to "F",
            Calendar.SATURDAY to "S",
            Calendar.SUNDAY to "S"
        )
        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (day in AlarmScheduler.DAY_ORDER) {
            val btn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = dayNames[day]
                isCheckable = true
                isChecked = day in selectedDays
                minWidth = 0
                minimumWidth = 0
                setPadding(0, dp(8), 0, dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    if (isChecked) selectedDays.add(day) else selectedDays.remove(day)
                    AlarmScheduler.saveDays(this@MainActivity, selectedDays)
                    updateUI()
                }
            }
            dayButtons[day] = btn
            dayRow.addView(btn)
        }

        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        fun addPreset(title: String, daysSet: Set<Int>) {
            val b = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = title
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener {
                    selectedDays.clear()
                    selectedDays.addAll(daysSet)
                    AlarmScheduler.saveDays(this@MainActivity, selectedDays)
                    syncDayButtons()
                    updateUI()
                }
            }
            presetRow.addView(b)
        }
        addPreset("Once", emptySet())
        addPreset("Weekdays", setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY))
        addPreset("Every day", AlarmScheduler.DAY_ORDER.toSet())

        daysLayout.addView(daysLabel)
        daysLayout.addView(repeatSummaryText)
        daysLayout.addView(dayRow)
        daysLayout.addView(presetRow)
        daysCard.addView(daysLayout)

        // Label & sound card
        val soundCard = createCard().apply {
            setContentPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val soundLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val labelBox = TextInputLayout(this).apply {
            hint = "Alarm label (e.g. School)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val labelInput = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setText(prefs.getString("alarm_label", "Wordle Alarm"))
        }
        labelBox.addView(labelInput)

        val soundHeader = TextView(this).apply {
            text = "SOUND"
            textSize = 12f
            alpha = 0.7f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(4))
        }
        soundValueText = TextView(this).apply {
            textSize = 15f
            setPadding(0, 0, 0, dp(10))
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

        val vibrateSwitch = MaterialSwitch(this).apply {
            text = "Vibrate with alarm"
            isChecked = prefs.getBoolean("vibrate_enabled", true)
            setPadding(0, dp(10), 0, 0)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("vibrate_enabled", checked).apply()
            }
        }

        soundLayout.addView(labelBox)
        soundLayout.addView(soundHeader)
        soundLayout.addView(soundValueText)
        soundLayout.addView(pickSystemBtn)
        soundLayout.addView(pickFileBtn)
        soundLayout.addView(vibrateSwitch)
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

        // Save & test buttons
        val saveBtn = MaterialButton(this).apply {
            text = "Save & Arm Alarm"
            cornerRadius = dp(16)
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text?.toString()?.trim().orEmpty().ifEmpty { "0000" }
                val label = labelInput.text?.toString()?.trim().orEmpty().ifBlank { "Wordle Alarm" }
                prefs.edit()
                    .putString("backup_pin", pin)
                    .putString("alarm_label", label)
                    .putInt("alarm_hour", selectedHour)
                    .putInt("alarm_minute", selectedMinute)
                    .putBoolean("use_24h", use24Hour)
                    .putBoolean("alarm_enabled", true)
                    .apply()
                AlarmScheduler.saveDays(ctx, selectedDays)
                AlarmScheduler.scheduleNext(ctx)
                enabledSwitch.isChecked = true
                Thread { WordleFetcher.fetchAndCacheToday(ctx.applicationContext) }.start()
                updateUI()
                Toast.makeText(ctx, "Saved for ${formatTime(selectedHour, selectedMinute)}", Toast.LENGTH_SHORT).show()
            }
        }

        val testAlarmBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Test Alarm Now (Wordle Lock)"
            cornerRadius = dp(16)
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener {
                val ctx = this@MainActivity
                val pin = pinInput.text?.toString()?.trim().orEmpty().ifEmpty { "0000" }
                val label = labelInput.text?.toString()?.trim().orEmpty().ifBlank { "Wordle Alarm" }
                prefs.edit()
                    .putString("backup_pin", pin)
                    .putString("alarm_label", label)
                    .apply()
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
        root.addView(daysCard)
        root.addView(spacer(14))
        root.addView(soundCard)
        root.addView(spacer(14))
        root.addView(pinCard)
        root.addView(spacer(20))
        root.addView(saveBtn)
        root.addView(spacer(10))
        root.addView(testAlarmBtn)

        scrollView.addView(root)
        setContentView(scrollView)
        updateUI()
    }

    private fun syncDayButtons() {
        for ((day, btn) in dayButtons) {
            btn.isChecked = day in selectedDays
        }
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

    private fun formatDaysSummary(days: Set<Int>): String {
        if (days.isEmpty()) return "One-time alarm"
        if (days.size == 7) return "Every day"
        val weekdays = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        if (days == weekdays) return "Weekdays"
        val names = mapOf(
            Calendar.MONDAY to "Mon",
            Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed",
            Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri",
            Calendar.SATURDAY to "Sat",
            Calendar.SUNDAY to "Sun"
        )
        return AlarmScheduler.DAY_ORDER.filter { it in days }.mapNotNull { names[it] }.joinToString(", ")
    }

    private fun updateUI() {
        val prefs = getSharedPreferences(AlarmScheduler.PREFS, MODE_PRIVATE)
        val label = prefs.getString("ringtone_label", "Default alarm sound") ?: "Default alarm sound"
        val enabled = AlarmScheduler.isEnabled(this)
        val nextMillis = prefs.getLong("next_trigger_millis", 0L)

        timeValueText.text = formatTime(selectedHour, selectedMinute)
        repeatSummaryText.text = formatDaysSummary(selectedDays)
        soundValueText.text = label

        statusText.text = if (enabled && nextMillis > 0L) {
            val cal = Calendar.getInstance().apply { timeInMillis = nextMillis }
            "Next: ${formatDaysSummary(selectedDays)} • ${formatTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))}"
        } else {
            "Off"
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
