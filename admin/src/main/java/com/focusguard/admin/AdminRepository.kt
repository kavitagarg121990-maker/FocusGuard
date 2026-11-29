package com.focusguard.admin

import android.content.Context
import android.os.Environment
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private val Context.adminStore: DataStore<Preferences> by preferencesDataStore(name = "focusguard_admin_store")

class AdminRepository(private val context: Context) {

    private object Keys {
        val ENDPOINT_URL = stringPreferencesKey("endpoint_url")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val CACHED_JSON = stringPreferencesKey("cached_json")
    }

    suspend fun loadEndpoint(): Pair<String, String> = withContext(Dispatchers.IO) {
        val prefs = context.adminStore.data.first()
        (prefs[Keys.ENDPOINT_URL] ?: "") to (prefs[Keys.AUTH_TOKEN] ?: "")
    }

    suspend fun saveEndpoint(url: String, token: String) {
        context.adminStore.edit { prefs ->
            prefs[Keys.ENDPOINT_URL] = url.trim()
            prefs[Keys.AUTH_TOKEN] = token.trim()
        }
    }

    suspend fun loadLocalConfig(): FocusGuardAdminConfig = withContext(Dispatchers.IO) {
        val prefs = context.adminStore.data.first()
        val cached = prefs[Keys.CACHED_JSON] ?: ""
        if (cached.isNotBlank()) {
            runCatching { FocusGuardAdminConfig.fromJsonString(cached) }.getOrNull()?.let { return@withContext it }
        }
        sharedDbFile()?.takeIf { it.exists() && it.canRead() }?.let { f ->
            runCatching { FocusGuardAdminConfig.fromJsonString(f.readText()) }.getOrNull()?.let { return@withContext it }
        }
        FocusGuardAdminConfig()
    }

    suspend fun saveLocalConfig(config: FocusGuardAdminConfig) = withContext(Dispatchers.IO) {
        val dated = config.copy(updatedAt = System.currentTimeMillis())
        val json = dated.toJsonString()
        context.adminStore.edit { it[Keys.CACHED_JSON] = json }
        runCatching { sharedDbFile()?.writeText(json) }
        dated
    }

    suspend fun pullFromRemote(urlStr: String, token: String): Result<FocusGuardAdminConfig> = withContext(Dispatchers.IO) {
        try {
            if (!urlStr.trim().startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid https:// JSON endpoint URL"))
            }
            val conn = (URL(urlStr.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
                if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            conn.disconnect()
            val parsed = FocusGuardAdminConfig.fromJsonString(body)
            saveLocalConfig(parsed)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushToRemote(urlStr: String, token: String, config: FocusGuardAdminConfig): Result<FocusGuardAdminConfig> = withContext(Dispatchers.IO) {
        try {
            val saved = saveLocalConfig(config)
            if (!urlStr.trim().startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Saved locally! Add https:// URL to push to cloud."))
            }
            val conn = (URL(urlStr.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
            conn.outputStream.use { it.write(saved.toJsonString().toByteArray()) }
            val code = conn.responseCode
            conn.disconnect()
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("HTTP $code pushing JSON"))
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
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
}
