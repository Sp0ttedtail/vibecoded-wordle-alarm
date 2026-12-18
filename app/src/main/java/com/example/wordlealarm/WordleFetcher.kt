package com.example.wordlealarm

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object WordleFetcher {
    private const val PREFS = "wordle_alarm_prefs"

    fun fetchAndCacheToday(context: Context): String? {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val urlStr = "https://www.nytimes.com/svc/wordle/v2/$today.json"

        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("X-Games-Auth-Bypass", "true")
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader().readText()
                val solution = JSONObject(body).getString("solution").trim().lowercase()
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString("cached_date", today)
                    .putString("cached_word", solution)
                    .apply()
                solution
            } else {
                getCachedWord(context)
            }
        } catch (_: Exception) {
            getCachedWord(context)
        }
    }

    fun getCachedWord(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("cached_word", null)
    }
}
