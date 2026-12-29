package com.example.jetbon

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL

object Ntfy {
    // ⚠️ Topic codé en dur — change-le si tu veux un canal privé
    const val TOPIC = "jetbon-mousto-2026"
    private const val URL_BASE = "https://ntfy.sh/$TOPIC"

    fun send(title: String, body: String, tags: String = "robot", priority: String = "default") {
        Thread {
            try {
                val conn = URL(URL_BASE).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                conn.setRequestProperty("Title", title)
                conn.setRequestProperty("Tags", tags)
                conn.setRequestProperty("Priority", priority)
                conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                Log.i("Jetbon", "ntfy [$code] $title -> $body")
                conn.disconnect()
            } catch (e: Exception) {
                Log.e("Jetbon", "ntfy error: ${e.message}")
            }
        }.start()
    }
}