package com.rajiya.ai.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureSettingsRepository(context: Context) {

    private val securePrefs: SharedPreferences = createSecurePrefs(context)
    private val appPrefs: SharedPreferences =
        context.getSharedPreferences("rajiya_app_settings", Context.MODE_PRIVATE)

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "rajiya_secure_keys",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("rajiya_fallback_keys", Context.MODE_PRIVATE)
        }
    }

    fun getApiKey(): String = securePrefs.getString(KEY_GEMINI_API, "") ?: ""

    fun saveApiKey(key: String) {
        securePrefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getThemeMode(): String = appPrefs.getString(KEY_THEME_MODE, "AUTO") ?: "AUTO"

    fun saveThemeMode(mode: String) {
        appPrefs.edit().putString(KEY_THEME_MODE, mode.trim()).apply()
    }

    fun getCustomWallpaperPath(): String = appPrefs.getString(KEY_CUSTOM_WALLPAPER, "") ?: ""

    fun saveCustomWallpaperPath(path: String) {
        appPrefs.edit().putString(KEY_CUSTOM_WALLPAPER, path.trim()).apply()
    }

    fun getAdMobRewardedUnitId(): String = appPrefs.getString(KEY_ADMOB_UNIT_ID, "ca-app-pub-4488025753674712/3244065145") ?: "ca-app-pub-4488025753674712/3244065145"

    fun saveAdMobRewardedUnitId(unitId: String) {
        appPrefs.edit().putString(KEY_ADMOB_UNIT_ID, unitId.trim()).apply()
    }

    fun isAdsForFreeUsersEnabled(): Boolean = appPrefs.getBoolean(KEY_ADS_ENABLED, true)

    fun setAdsForFreeUsersEnabled(enabled: Boolean) {
        appPrefs.edit().putBoolean(KEY_ADS_ENABLED, enabled).apply()
    }

    fun getHfToken(): String = securePrefs.getString(KEY_HF_TOKEN, "") ?: ""

    fun saveHfToken(token: String) {
        securePrefs.edit().putString(KEY_HF_TOKEN, token.trim()).apply()
    }

    fun getBackupApiKey1(): String = securePrefs.getString(KEY_BACKUP_API_1, "") ?: ""

    fun getBackupApiKey2(): String = securePrefs.getString(KEY_BACKUP_API_2, "") ?: ""

    fun saveBackupApiKeys(key1: String, key2: String) {
        securePrefs.edit()
            .putString(KEY_BACKUP_API_1, key1.trim())
            .putString(KEY_BACKUP_API_2, key2.trim())
            .apply()
    }

    fun getAllConfiguredApiKeys(): List<String> =
        listOf(getApiKey(), getBackupApiKey1(), getBackupApiKey2())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    fun isAutoRotateKeysEnabled(): Boolean = appPrefs.getBoolean(KEY_AUTO_ROTATE_KEYS, true)

    fun setAutoRotateKeysEnabled(enabled: Boolean) {
        appPrefs.edit().putBoolean(KEY_AUTO_ROTATE_KEYS, enabled).apply()
    }


    fun getTelegramBotToken(): String = securePrefs.getString(KEY_TELEGRAM_BOT_TOKEN, "") ?: ""

    fun getTelegramChatId(): String = securePrefs.getString(KEY_TELEGRAM_CHAT_ID, "") ?: ""

    fun saveTelegramConfig(botToken: String, chatId: String) {
        securePrefs.edit()
            .putString(KEY_TELEGRAM_BOT_TOKEN, botToken.trim())
            .putString(KEY_TELEGRAM_CHAT_ID, chatId.trim())
            .apply()
    }

    fun getCustomBuildRepo(): String =
        appPrefs.getString(KEY_CUSTOM_BUILD_REPO, "")?.trim().orEmpty()

    fun saveCustomBuildRepo(repoName: String) {
        appPrefs.edit().putString(KEY_CUSTOM_BUILD_REPO, repoName.trim()).apply()
    }

    fun getSelectedModel(): String =
        appPrefs.getString(KEY_TEXT_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun saveSelectedModel(model: String) {
        appPrefs.edit().putString(KEY_TEXT_MODEL, model).apply()
    }

    fun getSelectedLiveModel(): String =
        appPrefs.getString(KEY_LIVE_MODEL, DEFAULT_LIVE_MODEL) ?: DEFAULT_LIVE_MODEL

    fun saveSelectedLiveModel(model: String) {
        appPrefs.edit().putString(KEY_LIVE_MODEL, model).apply()
    }

    fun getSelectedVoiceName(): String =
        appPrefs.getString(KEY_VOICE_NAME, DEFAULT_VOICE_NAME) ?: DEFAULT_VOICE_NAME

    fun saveSelectedVoiceName(voiceName: String) {
        appPrefs.edit().putString(KEY_VOICE_NAME, voiceName).apply()
    }

    fun getLanguagePreference(): String =
        appPrefs.getString(KEY_LANGUAGE, "Auto (Bangla / English / Banglish)")
            ?: "Auto (Bangla / English / Banglish)"

    fun saveLanguagePreference(language: String) {
        appPrefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun isWakeWordEnabled(): Boolean = appPrefs.getBoolean("wake_word_enabled", false)

    fun setWakeWordEnabled(enabled: Boolean) {
        appPrefs.edit().putBoolean("wake_word_enabled", enabled).apply()
    }

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_BACKUP_API_1 = "gemini_backup_api_key_1"
        private const val KEY_BACKUP_API_2 = "gemini_backup_api_key_2"
        private const val KEY_AUTO_ROTATE_KEYS = "auto_rotate_api_keys"
        private const val KEY_CUSTOM_BUILD_REPO = "custom_github_build_repo"
        private const val KEY_TELEGRAM_BOT_TOKEN = "telegram_report_bot_token"
        private const val KEY_TELEGRAM_CHAT_ID = "telegram_report_chat_id"
        private const val KEY_HF_TOKEN = "hf_token"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_CUSTOM_WALLPAPER = "custom_wallpaper_path"
        private const val KEY_ADMOB_UNIT_ID = "admob_rewarded_unit_id"
        private const val KEY_ADS_ENABLED = "ads_for_free_users"
        private const val KEY_TEXT_MODEL = "gemini_text_model"
        private const val KEY_LIVE_MODEL = "gemini_live_model"
        private const val KEY_VOICE_NAME = "rajiya_voice_name"
        private const val KEY_LANGUAGE = "preferred_language"
        const val DEFAULT_MODEL = "gemini-flash-latest"
        const val DEFAULT_LIVE_MODEL = "gemini-4-live"
        const val DEFAULT_VOICE_NAME = "Aoede"

        val LIVE_MODEL_OPTIONS = listOf(
            "gemini-4-live",
            "gemini-3.8-live",
            "gemini-2.5-flash-native-audio-preview-12-2025"
        )

        val VOICE_CHARACTER_OPTIONS = listOf(
            "Aoede" to "Aoede (Female • Warm & Natural)",
            "Kore" to "Kore (Female • Clear & Crisp)",
            "Leda" to "Leda (Female • Soft & Calm)",
            "Charon" to "Charon (Male • Deep & Steady)"
        )
    }
}
