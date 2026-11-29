package com.focusguard.admin

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class AdminExamOverride(
    val examId: String,
    val aspirantsFormatted: String,
    val seatsFormatted: String,
    val selectionPercent: String,
    val customMessage: String = ""
)

data class AdminUserRecord(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val passwordHash: String,
    val exam: String,
    val createdAt: Long,
    val isBanned: Boolean = false,
    val adminNote: String = ""
)

data class FocusGuardAdminConfig(
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "FocusGuard is undergoing scheduled maintenance. Please check back shortly.",
    val bannerEnabled: Boolean = true,
    val bannerTitle: String = "All Study Shields Unlocked • Free",
    val bannerSubtitle: String = "Stay locked in with Study Mode & Exam Animations",
    val announcementEnabled: Boolean = false,
    val announcementTitle: String = "Welcome to FocusGuard",
    val announcementMessage: String = "Stay consistent today and protect your study hours!",
    val minVersionCode: Int = 1,
    val forceUpdateUrl: String = "https://github.com/kavitagarg121990-maker/FocusGuard/releases",
    val defaultDailyGoalMinutes: Int = 240,
    val defaultPomodoroMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5,
    val liveBaseStudentsCount: Int = 3840,
    val voiceEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val examAnimationsEnabled: Boolean = true,
    val youtubeStudyModeEnabled: Boolean = true,
    val browserStudyModeEnabled: Boolean = true,
    val ultraFocusEnabled: Boolean = true,
    val floatingPillEnabled: Boolean = true,
    val liveCounterEnabled: Boolean = true,
    val authRequiredOnOnboarding: Boolean = true,
    val flashcardsEnabled: Boolean = true,
    val breathingResetEnabled: Boolean = true,
    val globalBlockedPackagesCsv: String = "",
    val globalBlockedDomainsCsv: String = "instagram.com,youtube.com,tiktok.com,x.com,twitter.com,facebook.com,reddit.com",
    val youtubeStudyKeywordsCsv: String = "physics wallah,pw,unacademy,ncert,khan academy,vedantu,allen,aakash,drishti ias,studyiq,nptel,mit,gate,jee,neet,upsc,class 10,class 11,class 12,lecture,revision,one shot,pyq,coding,tutorial",
    val browserStudyDomainsCsv: String = "ncert.nic.in,khanacademy.org,pw.live,unacademy.com,wikipedia.org,nptel.ac.in,geeksforgeeks.org,github.com,scholar.google.com",
    val examOverrides: Map<String, AdminExamOverride> = emptyMap(),
    val users: List<AdminUserRecord> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String {
        val root = JSONObject().apply {
            put("maintenanceMode", maintenanceMode)
            put("maintenanceMessage", maintenanceMessage)
            put("bannerEnabled", bannerEnabled)
            put("bannerTitle", bannerTitle)
            put("bannerSubtitle", bannerSubtitle)
            put("announcementEnabled", announcementEnabled)
            put("announcementTitle", announcementTitle)
            put("announcementMessage", announcementMessage)
            put("minVersionCode", minVersionCode)
            put("forceUpdateUrl", forceUpdateUrl)
            put("defaultDailyGoalMinutes", defaultDailyGoalMinutes)
            put("defaultPomodoroMinutes", defaultPomodoroMinutes)
            put("defaultBreakMinutes", defaultBreakMinutes)
            put("liveBaseStudentsCount", liveBaseStudentsCount)
            put("updatedAt", updatedAt)

            put("featureFlags", JSONObject().apply {
                put("voiceEnabled", voiceEnabled)
                put("sfxEnabled", sfxEnabled)
                put("hapticsEnabled", hapticsEnabled)
                put("examAnimationsEnabled", examAnimationsEnabled)
                put("youtubeStudyModeEnabled", youtubeStudyModeEnabled)
                put("browserStudyModeEnabled", browserStudyModeEnabled)
                put("ultraFocusEnabled", ultraFocusEnabled)
                put("floatingPillEnabled", floatingPillEnabled)
                put("liveCounterEnabled", liveCounterEnabled)
                put("authRequiredOnOnboarding", authRequiredOnOnboarding)
                put("flashcardsEnabled", flashcardsEnabled)
                put("breathingResetEnabled", breathingResetEnabled)
            })

            put("rules", JSONObject().apply {
                put("globalBlockedPackagesCsv", globalBlockedPackagesCsv)
                put("globalBlockedDomainsCsv", globalBlockedDomainsCsv)
                put("youtubeStudyKeywordsCsv", youtubeStudyKeywordsCsv)
                put("browserStudyDomainsCsv", browserStudyDomainsCsv)
            })

            val overridesObj = JSONObject()
            examOverrides.forEach { (k, v) ->
                overridesObj.put(k, JSONObject().apply {
                    put("examId", v.examId)
                    put("aspirantsFormatted", v.aspirantsFormatted)
                    put("seatsFormatted", v.seatsFormatted)
                    put("selectionPercent", v.selectionPercent)
                    put("customMessage", v.customMessage)
                })
            }
            put("examOverrides", overridesObj)

            val usersArr = JSONArray()
            users.forEach { u ->
                usersArr.put(JSONObject().apply {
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
            put("users", usersArr)
        }
        return root.toString(2)
    }

    companion object {
        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun fromJsonString(raw: String): FocusGuardAdminConfig {
            if (raw.isBlank()) return FocusGuardAdminConfig()
            val root = JSONObject(raw)
            val flags = root.optJSONObject("featureFlags") ?: JSONObject()
            val rules = root.optJSONObject("rules") ?: JSONObject()

            val overrides = mutableMapOf<String, AdminExamOverride>()
            root.optJSONObject("examOverrides")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val item = obj.optJSONObject(key) ?: continue
                    overrides[key] = AdminExamOverride(
                        examId = item.optString("examId", key),
                        aspirantsFormatted = item.optString("aspirantsFormatted", ""),
                        seatsFormatted = item.optString("seatsFormatted", ""),
                        selectionPercent = item.optString("selectionPercent", ""),
                        customMessage = item.optString("customMessage", "")
                    )
                }
            }

            val parsedUsers = mutableListOf<AdminUserRecord>()
            root.optJSONArray("users")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val u = arr.optJSONObject(i) ?: continue
                    parsedUsers.add(
                        AdminUserRecord(
                            id = u.optString("id", "u_$i"),
                            name = u.optString("name", ""),
                            email = u.optString("email", ""),
                            phone = u.optString("phone", ""),
                            passwordHash = u.optString("passwordHash", ""),
                            exam = u.optString("exam", "General"),
                            createdAt = u.optLong("createdAt", 0L),
                            isBanned = u.optBoolean("isBanned", false),
                            adminNote = u.optString("adminNote", "")
                        )
                    )
                }
            }

            val def = FocusGuardAdminConfig()
            return FocusGuardAdminConfig(
                maintenanceMode = root.optBoolean("maintenanceMode", def.maintenanceMode),
                maintenanceMessage = root.optString("maintenanceMessage", def.maintenanceMessage),
                bannerEnabled = root.optBoolean("bannerEnabled", def.bannerEnabled),
                bannerTitle = root.optString("bannerTitle", def.bannerTitle),
                bannerSubtitle = root.optString("bannerSubtitle", def.bannerSubtitle),
                announcementEnabled = root.optBoolean("announcementEnabled", def.announcementEnabled),
                announcementTitle = root.optString("announcementTitle", def.announcementTitle),
                announcementMessage = root.optString("announcementMessage", def.announcementMessage),
                minVersionCode = root.optInt("minVersionCode", def.minVersionCode),
                forceUpdateUrl = root.optString("forceUpdateUrl", def.forceUpdateUrl),
                defaultDailyGoalMinutes = root.optInt("defaultDailyGoalMinutes", def.defaultDailyGoalMinutes),
                defaultPomodoroMinutes = root.optInt("defaultPomodoroMinutes", def.defaultPomodoroMinutes),
                defaultBreakMinutes = root.optInt("defaultBreakMinutes", def.defaultBreakMinutes),
                liveBaseStudentsCount = root.optInt("liveBaseStudentsCount", def.liveBaseStudentsCount),
                voiceEnabled = flags.optBoolean("voiceEnabled", def.voiceEnabled),
                sfxEnabled = flags.optBoolean("sfxEnabled", def.sfxEnabled),
                hapticsEnabled = flags.optBoolean("hapticsEnabled", def.hapticsEnabled),
                examAnimationsEnabled = flags.optBoolean("examAnimationsEnabled", def.examAnimationsEnabled),
                youtubeStudyModeEnabled = flags.optBoolean("youtubeStudyModeEnabled", def.youtubeStudyModeEnabled),
                browserStudyModeEnabled = flags.optBoolean("browserStudyModeEnabled", def.browserStudyModeEnabled),
                ultraFocusEnabled = flags.optBoolean("ultraFocusEnabled", def.ultraFocusEnabled),
                floatingPillEnabled = flags.optBoolean("floatingPillEnabled", def.floatingPillEnabled),
                liveCounterEnabled = flags.optBoolean("liveCounterEnabled", def.liveCounterEnabled),
                authRequiredOnOnboarding = flags.optBoolean("authRequiredOnOnboarding", def.authRequiredOnOnboarding),
                flashcardsEnabled = flags.optBoolean("flashcardsEnabled", def.flashcardsEnabled),
                breathingResetEnabled = flags.optBoolean("breathingResetEnabled", def.breathingResetEnabled),
                globalBlockedPackagesCsv = rules.optString("globalBlockedPackagesCsv", def.globalBlockedPackagesCsv),
                globalBlockedDomainsCsv = rules.optString("globalBlockedDomainsCsv", def.globalBlockedDomainsCsv),
                youtubeStudyKeywordsCsv = rules.optString("youtubeStudyKeywordsCsv", def.youtubeStudyKeywordsCsv),
                browserStudyDomainsCsv = rules.optString("browserStudyDomainsCsv", def.browserStudyDomainsCsv),
                examOverrides = overrides,
                users = parsedUsers,
                updatedAt = root.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }
}
