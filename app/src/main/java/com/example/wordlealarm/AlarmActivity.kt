package com.example.wordlealarm

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class AlarmActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@AlarmActivity, "Solve Wordle to dismiss", Toast.LENGTH_SHORT).show()
            }
        })

        val prefs = getSharedPreferences("wordle_alarm_prefs", MODE_PRIVATE)
        var targetWord = WordleFetcher.getCachedWord(this)
        val backupPin = prefs.getString("backup_pin", "0000") ?: "0000"

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "Enter Today's Wordle Answer"
            textSize = 22f
            gravity = Gravity.CENTER
        }

        val input = EditText(this).apply {
            hint = "5-letter word (or backup PIN)"
            textSize = 18f
            gravity = Gravity.CENTER
        }

        val submit = Button(this).apply {
            text = "Dismiss Alarm"
        }

        submit.setOnClickListener {
            val guess = input.text.toString().trim().lowercase()
            if (guess.isNotEmpty() && (guess == targetWord || guess == backupPin)) {
                stopServiceAndFinish()
            } else {
                Toast.makeText(this, "Wrong answer — try again", Toast.LENGTH_SHORT).show()
                input.text.clear()
            }
        }

        layout.addView(title)
        layout.addView(input)
        layout.addView(submit)
        setContentView(layout)

        Thread {
            WordleFetcher.fetchAndCacheToday(this)?.let { targetWord = it }
        }.start()
    }

    private fun stopServiceAndFinish() {
        val stopIntent = Intent(this, AlarmService::class.java).apply {
            action = AlarmService.ACTION_STOP
        }
        startService(stopIntent)
        finish()
    }
}
