package com.focusguard.app.data.repository

import android.content.Context
import android.os.Environment
import com.focusguard.app.data.model.FocusGuardJsonConfig
import com.focusguard.app.data.model.RegisteredUserRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Syncs the JSON Database controlled by FocusGuard Admin APK:
 * 1. Remote HTTPS JSON Endpoint (Firebase Realtime DB `.json`, Supabase, JSONBin, custom REST)
 * 2. Shared Local JSON File (`Documents/FocusGuard/focusguard_db.json`) / manual JSON paste
 * Applies feature flags, remote block rules, banners, and user bans cleanly without crashing offline.
 */
class RemoteConfigRepository(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val appBlockingRepository: AppBlockingRepository
) {

    private val _config = MutableStateFlow(FocusGuardJsonConfig())
    val config: StateFlow<FocusGuardJsonConfig> = _config.asStateFlow()

    suspend fun loadCachedAndSync(): Result<FocusGuardJsonConfig> = withContext(Dispatchers.IO) {
        val cachedRaw = preferencesRepository.remoteConfigJson.first()
        if (cachedRaw.isNotBlank()) {
            runCatching { FocusGuardJsonConfig.fromJsonString(cachedRaw) }.getOrNull()?.let {
                _config.value = it
            }
        }

        // Check shared local file written by Admin APK on same phone
        readSharedLocalDbFile()?.let { localFileConfig ->
            if (localFileConfig.updatedAt >= _config.value.updatedAt) {
                applyAndCacheConfig(localFileConfig)
            }
        }

        val url = preferencesRepository.jsonDbEndpointUrl.first().trim()
        val auth = preferencesRepository.jsonDbAuthToken.first().trim()
        if (url.startsWith("https://")) {
            return@withContext syncFromUrl(url, auth)
        }
        Result.success(_config.value)
    }

    suspend fun syncFromUrl(urlStr: String, authToken: String = ""): Result<FocusGuardJsonConfig> = withContext(Dispatchers.IO) {
        try {
            val url = URL(urlStr.trim())
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("Accept", "application/json")
                if (authToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $authToken")
                }
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code from JSON DB"))
            }
            conn.disconnect()
            val parsed = FocusGuardJsonConfig.fromJsonString(body)
            applyAndCacheConfig(parsed)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importRawJson(rawJson: String): Result<FocusGuardJsonConfig> = withContext(Dispatchers.IO) {
        try {
            val parsed = FocusGuardJsonConfig.fromJsonString(rawJson)
            applyAndCacheConfig(parsed)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushUserToRemoteJsonDb(user: RegisteredUserRecord) = withContext(Dispatchers.IO) {
        val current = _config.value
        val mergedUsers = (current.users.filterNot {
            it.email.equals(user.email, true) || it.phone == user.phone
        } + user)
        val updated = current.copy(users = mergedUsers, updatedAt = System.currentTimeMillis())
        applyAndCacheConfig(updated)
        writeSharedLocalDbFile(updated)

        val urlStr = preferencesRepository.jsonDbEndpointUrl.first().trim()
        val auth = preferencesRepository.jsonDbAuthToken.first().trim()
        if (urlStr.startsWith("https://")) {
            runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "PUT"
                    connectTimeout = 4000
                    readTimeout = 4000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (auth.isNotBlank()) setRequestProperty("Authorization", "Bearer $auth")
                }
                conn.outputStream.use { it.write(updated.toJsonString().toByteArray()) }
                conn.responseCode
                conn.disconnect()
            }
        }
    }

    private suspend fun applyAndCacheConfig(cfg: FocusGuardJsonConfig) {
        _config.value = cfg
        preferencesRepository.saveRemoteConfigJson(cfg.toJsonString())

        // Apply remote Study Mode keywords & domains if non-empty
        cfg.youtubeStudyKeywordsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .take(40)
            .forEach { kw -> preferencesRepository.addYouTubeStudyKeyword(kw) }

        cfg.browserStudyDomainsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .take(40)
            .forEach { dom -> preferencesRepository.addBrowserStudyDomain(dom) }

        cfg.globalBlockedPackagesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { pkg ->
                appBlockingRepository.setAppBlocked(pkg, pkg.substringAfterLast('.'), true)
            }
    }

    private fun sharedDbFile(): File? {
        return try {
            val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val dir = File(docs, "FocusGuard")
            if (!dir.exists()) dir.mkdirs()
            File(dir, "focusguard_db.json")
        } catch (_: Exception) {
            null
        }
    }

    private fun readSharedLocalDbFile(): FocusGuardJsonConfig? {
        return try {
            val file = sharedDbFile() ?: return null
            if (!file.exists() || !file.canRead()) return null
            val txt = file.readText()
            if (txt.isBlank()) null else FocusGuardJsonConfig.fromJsonString(txt)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeSharedLocalDbFile(cfg: FocusGuardJsonConfig) {
        try {
            sharedDbFile()?.writeText(cfg.toJsonString())
        } catch (_: Exception) {
        }
    }
}
