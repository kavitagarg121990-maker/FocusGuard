package com.focusguard.app.data.repository

import com.focusguard.app.data.model.RegisteredUserRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * Local + JSON-DB backed Sign Up & Login repository.
 * Sign Up: Name, Email, Phone Number, Password.
 * Login: Email or Phone Number + Password.
 */
class UserAuthRepository(
    private val preferencesRepository: PreferencesRepository,
    private val remoteConfigRepository: RemoteConfigRepository
) {

    suspend fun signUp(
        name: String,
        email: String,
        phone: String,
        password: String,
        exam: String
    ): Result<RegisteredUserRecord> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }.trim()

        if (cleanName.length < 2) return@withContext Result.failure(IllegalArgumentException("Please enter your full name"))
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address"))
        if (cleanPhone.length < 8) return@withContext Result.failure(IllegalArgumentException("Please enter a valid phone number"))
        if (password.length < 4) return@withContext Result.failure(IllegalArgumentException("Password must be at least 4 characters"))

        val allUsers = getAllKnownUsers()
        if (allUsers.any { it.email.equals(cleanEmail, true) || (cleanPhone.isNotEmpty() && it.phone == cleanPhone) }) {
            return@withContext Result.failure(IllegalStateException("Account already exists. Please use Login instead."))
        }

        val record = RegisteredUserRecord(
            id = UUID.randomUUID().toString().take(12),
            name = cleanName,
            email = cleanEmail,
            phone = cleanPhone,
            passwordHash = sha256(password),
            exam = exam.ifBlank { "General" },
            createdAt = System.currentTimeMillis(),
            isBanned = false
        )

        saveLocalAccount(record)
        preferencesRepository.setCurrentUserSession(
            userId = record.id,
            name = record.name,
            email = record.email,
            phone = record.phone,
            exam = record.exam
        )
        remoteConfigRepository.pushUserToRemoteJsonDb(record)
        Result.success(record)
    }

    suspend fun login(
        emailOrPhone: String,
        password: String
    ): Result<RegisteredUserRecord> = withContext(Dispatchers.IO) {
        val identifier = emailOrPhone.trim().lowercase()
        val phoneNormalized = emailOrPhone.filter { it.isDigit() || it == '+' }.trim()
        if (identifier.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your email/phone and password"))
        }

        // Refresh JSON DB before checking credentials so Admin edits/bans apply immediately
        remoteConfigRepository.loadCachedAndSync()

        val hash = sha256(password)
        val match = getAllKnownUsers().firstOrNull { user ->
            val idMatch = user.email.equals(identifier, true) ||
                (phoneNormalized.length >= 6 && user.phone.endsWith(phoneNormalized.takeLast(10)))
            idMatch && (user.passwordHash == hash || user.passwordHash == password)
        } ?: return@withContext Result.failure(IllegalArgumentException("Invalid email/phone or password"))

        if (match.isBanned) {
            return@withContext Result.failure(IllegalStateException("This account has been suspended by Admin: ${match.adminNote.ifBlank { "Contact support" }}"))
        }

        saveLocalAccount(match)
        preferencesRepository.setCurrentUserSession(
            userId = match.id,
            name = match.name,
            email = match.email,
            phone = match.phone,
            exam = match.exam
        )
        Result.success(match)
    }

    suspend fun logout() {
        preferencesRepository.clearCurrentUserSession()
    }

    private suspend fun getAllKnownUsers(): List<RegisteredUserRecord> {
        val localRaw = preferencesRepository.localUsersJson.first()
        val localList = parseUsersArray(localRaw)
        val remoteList = remoteConfigRepository.config.value.users
        val merged = LinkedHashMap<String, RegisteredUserRecord>()
        localList.forEach { merged[it.email.lowercase()] = it }
        remoteList.forEach { merged[it.email.lowercase()] = it }
        return merged.values.toList()
    }

    private suspend fun saveLocalAccount(record: RegisteredUserRecord) {
        val existing = parseUsersArray(preferencesRepository.localUsersJson.first())
            .filterNot { it.email.equals(record.email, true) }
        val arr = JSONArray()
        (existing + record).forEach { u ->
            arr.put(JSONObject().apply {
                put("id", u.id)
                put("name", u.name)
                put("email", u.email)
                put("phone", u.phone)
                put("passwordHash", u.passwordHash)
                put("exam", u.exam)
                put("createdAt", u.createdAt)
                put("isBanned", u.isBanned)
                put("adminNote", u.adminNote)
            })
        }
        preferencesRepository.saveLocalUsersJson(arr.toString())
    }

    private fun parseUsersArray(raw: String): List<RegisteredUserRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val u = arr.optJSONObject(i) ?: return@mapNotNull null
                RegisteredUserRecord(
                    id = u.optString("id", ""),
                    name = u.optString("name", ""),
                    email = u.optString("email", ""),
                    phone = u.optString("phone", ""),
                    passwordHash = u.optString("passwordHash", ""),
                    exam = u.optString("exam", "General"),
                    createdAt = u.optLong("createdAt", 0L),
                    isBanned = u.optBoolean("isBanned", false),
                    adminNote = u.optString("adminNote", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
