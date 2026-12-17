package com.rajiya.ai.license

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest

class LicenseManager(private val context: Context) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "rajiya_license_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            context.getSharedPreferences("rajiya_license_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val KEY_SAVED_LICENSE = "saved_license_key"
        private const val KEY_SAVED_LICENSE_EXPIRES = "saved_license_expires_at"
        private const val KEY_TRIAL_EXPIRED = "trial_expired_locked"
        private const val KEY_LOCKED_LICENSE = "locked_by_revoked_license"
        private const val SECRET_SALT = "SAGOR_AI_V2_VIP_2025_SECURE_KEY"
    }

    fun getDeviceId(): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEV"
        return "SAGOR-" + sha256(androidId).take(12).uppercase()
    }

    fun getSavedLicense(): String? = prefs.getString(KEY_SAVED_LICENSE, null)

    fun saveLicense(key: String, expiresAt: Long = 0L) {
        prefs.edit()
            .putString(KEY_SAVED_LICENSE, key.trim().uppercase())
            .putLong(KEY_SAVED_LICENSE_EXPIRES, expiresAt)
            .putBoolean(KEY_LOCKED_LICENSE, false)
            .apply()
    }

    fun clearLicense() {
        prefs.edit()
            .remove(KEY_SAVED_LICENSE)
            .remove(KEY_SAVED_LICENSE_EXPIRES)
            .apply()
    }

    fun isTrialExpiredLocked(): Boolean = prefs.getBoolean(KEY_TRIAL_EXPIRED, false)
    fun setTrialExpiredLocked(locked: Boolean) {
        prefs.edit().putBoolean(KEY_TRIAL_EXPIRED, locked).apply()
    }

    fun isLockedByRevokedLicense(): Boolean = prefs.getBoolean(KEY_LOCKED_LICENSE, false)
    fun setLockedByRevokedLicense(locked: Boolean) {
        prefs.edit().putBoolean(KEY_LOCKED_LICENSE, locked).apply()
    }

    fun validateLocalFormat(rawKey: String): Boolean {
        val key = rawKey.trim().uppercase()
        if (key.startsWith("AUTO-TRX-")) {
            val parts = key.split("-")
            if (parts.size < 4) return false
            val trx = parts[2]
            val plan = parts[3]
            if (!trx.matches(Regex("^[A-Z0-9]{8,12}$"))) return false
            val savedExp = prefs.getLong(KEY_SAVED_LICENSE_EXPIRES, 0L)
            if (plan == "LIFE") return true
            if (plan == "30D") {
                return savedExp == 0L || System.currentTimeMillis() < savedExp
            }
            return false
        }
        val parts = key.split("-")
        if (parts.size != 4 || parts[0] != "SAGOR") return false
        val deviceHash = parts[1]
        val planCode = parts[2]
        val signature = parts[3]
        if (planCode !in listOf("30D", "LIFE")) return false
        val expectedSig = sha256("$deviceHash:$planCode:$SECRET_SALT").take(6).uppercase()
        if (signature != expectedSig) return false
        val savedExp = prefs.getLong(KEY_SAVED_LICENSE_EXPIRES, 0L)
        if (savedExp > 0L && System.currentTimeMillis() > savedExp) return false
        return true
    }

    fun isRemainingDaysValid(): Boolean {
        val saved = getSavedLicense() ?: return false
        return validateLocalFormat(saved)
    }

    fun getRemainingDays(): Int {
        val saved = getSavedLicense()?.uppercase() ?: return 0
        if (saved.endsWith("-LIFE")) return 9999
        val exp = prefs.getLong(KEY_SAVED_LICENSE_EXPIRES, 0L)
        if (exp <= 0L) return 30
        val diff = exp - System.currentTimeMillis()
        return if (diff <= 0L) 0 else ((diff / 86_400_000L) + 1).toInt()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
