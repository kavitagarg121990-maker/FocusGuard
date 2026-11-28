package com.focusguard.app.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

data class StudyPresenceInfo(
    val activeStudentsCount: Int,
    val formattedCount: String,
    val isLiveCloud: Boolean
)

/**
 * Optional cloud presence service for live "3.8k+ focusing" counter & study rooms.
 * Uses a user-configured REST endpoint (e.g., Firebase RTDB `.json` or Supabase RPC) if set,
 * and falls back gracefully to an offline time-of-day cohort estimate with zero crashes.
 */
class StudyPresenceRepository(
    private val preferencesRepository: PreferencesRepository
) {

    suspend fun fetchLivePresence(examId: String, endpointUrl: String): StudyPresenceInfo = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.startsWith("https://")) {
            try {
                val url = URL(cleanUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 2500
                    readTimeout = 2500
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val parsedCount = parseCountFromJson(body)
                    if (parsedCount != null && parsedCount > 0) {
                        return@withContext StudyPresenceInfo(
                            activeStudentsCount = parsedCount,
                            formattedCount = formatCount(parsedCount),
                            isLiveCloud = true
                        )
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
                // Graceful offline fallback
            }
        }

        val fallback = computeLocalCohortCount(examId)
        StudyPresenceInfo(
            activeStudentsCount = fallback,
            formattedCount = formatCount(fallback),
            isLiveCloud = false
        )
    }

    suspend fun sendHeartbeat(endpointUrl: String, examId: String) = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (!cleanUrl.startsWith("https://")) return@withContext
        try {
            val url = URL(cleanUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put("exam", examId)
                put("ts", System.currentTimeMillis())
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray()) }
            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {
        }
    }

    private fun parseCountFromJson(body: String): Int? {
        return try {
            val trimmed = body.trim()
            if (trimmed.toIntOrNull() != null) return trimmed.toInt()
            val json = JSONObject(trimmed)
            when {
                json.has("count") -> json.optInt("count")
                json.has("active") -> json.optInt("active")
                json.has("focusing") -> json.optInt("focusing")
                else -> json.length().takeIf { it > 0 }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeLocalCohortCount(examId: String): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val timeMultiplier = when (hour) {
            in 5..9 -> 1.15f
            in 10..13 -> 1.0f
            in 14..17 -> 0.92f
            in 18..23 -> 1.35f
            else -> 0.65f
        }
        val base = when {
            examId.contains("NEET", true) -> 3840
            examId.contains("JEE", true) -> 3420
            examId.contains("UPSC", true) -> 2950
            else -> 2680
        }
        return (base * timeMultiplier).toInt()
    }

    private fun formatCount(count: Int): String {
        return if (count >= 1000) {
            val k = count / 1000.0
            String.format("%.1fk+ focusing", k)
        } else {
            "$count focusing"
        }
    }
}
