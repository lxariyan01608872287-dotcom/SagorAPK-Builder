package com.rajiya.ai.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.net.URL
import javax.net.ssl.HttpsURLConnection

sealed class LicenseCheckResult {
    data class Valid(val key: String, val isMaster: Boolean) : LicenseCheckResult()
    data class Invalid(val reason: String) : LicenseCheckResult()
    data class NetworkError(val reason: String) : LicenseCheckResult()
}

data class LicenseEntry(
    val key: String,
    val active: Boolean,
    val note: String,
    val expiresAt: Long = 0L
)

data class LicenseStatusInfo(
    val statusLabel: String,
    val maskedKey: String,
    val detailText: String,
    val isLicensed: Boolean,
    val isMaster: Boolean,
    val remainingTrialSeconds: Long
)

data class LicenseSnapshot(
    val isLocked: Boolean,
    val isLicensed: Boolean,
    val remainingTrialSeconds: Long
)

class LicenseManager(context: Context) {

    private val prefs: SharedPreferences = createPrefs(context)

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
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
        } catch (_: Exception) {
            context.getSharedPreferences("rajiya_license_fallback", Context.MODE_PRIVATE)
        }
    }

    init {
        if (!prefs.contains(KEY_TRIAL_START_MS)) {
            prefs.edit().putLong(KEY_TRIAL_START_MS, System.currentTimeMillis()).apply()
        }
    }

    fun saveAutoVerifiedLicense(trxId: String, planDays: Int) {
        val cleanTrx = trxId.trim().uppercase()
        val planTag = if (planDays >= 9999) "LIFE" else "30D"
        val expMs = if (planDays >= 9999) 0L else System.currentTimeMillis() + (30L * 86_400_000L)
        prefs.edit()
            .putString(KEY_SAVED_LICENSE, "AUTO-TRX-$cleanTrx-$planTag")
            .putLong(KEY_SAVED_LICENSE_EXPIRES, expMs)
            .putBoolean(KEY_TRIAL_EXPIRED, false)
            .remove(KEY_LOCKED_LICENSE)
            .apply()
    }

    fun getDeviceId(): String {
        val raw = getSavedLicenseKey().ifBlank { "DEV-" + System.currentTimeMillis().toString().takeLast(6) }
        return raw.take(16)
    }

    fun getSavedLicenseKey(): String =
        prefs.getString(KEY_SAVED_LICENSE, "")?.trim().orEmpty()

    fun clearSavedLicense() {
        prefs.edit().remove(KEY_SAVED_LICENSE).remove(KEY_SAVED_LICENSE_EXPIRES).apply()
    }

    fun getOwnerGithubToken(): String =
        prefs.getString(KEY_OWNER_GH_TOKEN, "")?.trim().orEmpty()

    fun saveOwnerGithubToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_OWNER_GH_TOKEN).apply()
        } else {
            prefs.edit().putString(KEY_OWNER_GH_TOKEN, clean).apply()
        }
    }

    suspend fun fetchAllLicenseEntries(): Pair<List<LicenseEntry>?, String?> = withContext(Dispatchers.IO) {
        val token = getOwnerGithubToken()
        if (token.isNotBlank()) {
            val (entries, _, err) = fetchFromGithubContentsApi(token)
            if (entries != null) return@withContext entries to null
            if (err != null) return@withContext null to err
        }
        var conn: HttpsURLConnection? = null
        return@withContext try {
            val url = URL("$LICENSES_JSON_URL?t=${System.currentTimeMillis()}")
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode !in 200..299) {
                return@withContext null to "HTTP ${conn.responseCode} while loading licenses."
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseLicenseEntries(body) to null
        } catch (e: Exception) {
            null to (e.localizedMessage ?: "Failed to load licenses.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun createNewLicense(note: String, durationDays: Int = 0): Triple<LicenseEntry?, List<LicenseEntry>?, String?> = withContext(Dispatchers.IO) {
        val cleanNote = note.trim().ifBlank { "Member" }
        val generatedKey = generateUniqueKey()
        val expiresAt = if (durationDays > 0) System.currentTimeMillis() + durationDays * 86_400_000L else 0L
        val newEntry = LicenseEntry(key = generatedKey, active = true, note = cleanNote, expiresAt = expiresAt)
        val (updatedList, err) = updateLicensesOnGitHub(commitMsg = "Add license $generatedKey ($cleanNote)") { list ->
            list.add(0, newEntry)
        }
        if (updatedList != null) {
            Triple(newEntry, updatedList, null)
        } else {
            Triple(null, null, err ?: "Failed to create license.")
        }
    }

    suspend fun toggleLicenseActive(key: String): Pair<List<LicenseEntry>?, String?> = withContext(Dispatchers.IO) {
        val targetKey = key.trim().uppercase()
        var toggledTo = true
        updateLicensesOnGitHub(commitMsg = "Toggle license $targetKey") { list ->
            val idx = list.indexOfFirst { it.key.equals(targetKey, ignoreCase = true) }
            if (idx >= 0) {
                val cur = list[idx]
                toggledTo = !cur.active
                list[idx] = cur.copy(active = toggledTo)
            }
        }
    }

    suspend fun deleteLicense(key: String): Pair<List<LicenseEntry>?, String?> = withContext(Dispatchers.IO) {
        val targetKey = key.trim().uppercase()
        updateLicensesOnGitHub(commitMsg = "Delete license $targetKey") { list ->
            list.removeAll { it.key.equals(targetKey, ignoreCase = true) }
        }
    }

    private fun generateUniqueKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        fun seg() = (1..4).map { chars[rng.nextInt(chars.length)] }.joinToString("")
        return "SAGOR-${seg()}-${seg()}"
    }

    private fun parseLicenseEntries(jsonText: String): List<LicenseEntry> {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("licenses") ?: return emptyList()
        val out = mutableListOf<LicenseEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val k = obj.optString("key", "").trim().uppercase()
            if (k.isBlank()) continue
            val active = obj.optBoolean("active", true)
            val note = obj.optString("note", "").trim()
            val exp = obj.optLong("expiresAt", 0L)
            out.add(LicenseEntry(key = k, active = active, note = note, expiresAt = exp))
        }
        return out
    }

    private fun fetchFromGithubContentsApi(token: String): Triple<List<LicenseEntry>?, String?, String?> {
        var conn: HttpsURLConnection? = null
        return try {
            val url = URL("$GITHUB_CONTENTS_API_URL?ref=main&t=${System.currentTimeMillis()}")
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return Triple(null, null, "GitHub API HTTP $code: Check your GitHub Token.")
            }
            val root = JSONObject(body)
            val sha = root.optString("sha", "")
            val b64 = root.optString("content", "").replace("\n", "").replace("\r", "")
            val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
            Triple(parseLicenseEntries(decoded), sha, null)
        } catch (e: Exception) {
            Triple(null, null, e.localizedMessage ?: "GitHub connection failed.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun updateLicensesOnGitHub(
        commitMsg: String,
        mutator: (MutableList<LicenseEntry>) -> Unit
    ): Pair<List<LicenseEntry>?, String?> {
        val token = getOwnerGithubToken()
        if (token.isBlank()) {
            return null to "আগে GitHub Token সেভ করুন।"
        }
        val (current, sha, fetchErr) = fetchFromGithubContentsApi(token)
        if (current == null || sha.isNullOrBlank()) {
            return null to (fetchErr ?: "Could not read licenses.json from GitHub.")
        }
        val mutable = current.toMutableList()
        mutator(mutable)

        val arr = JSONArray()
        mutable.forEach { e ->
            arr.put(
                JSONObject()
                    .put("key", e.key)
                    .put("active", e.active)
                    .put("note", e.note)
                    .put("expiresAt", e.expiresAt)
            )
        }
        val newJson = JSONObject().put("licenses", arr).toString(2) + "\n"
        val encodedContent = Base64.encodeToString(newJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        var conn: HttpsURLConnection? = null
        return try {
            val url = URL(GITHUB_CONTENTS_API_URL)
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject()
                .put("message", commitMsg)
                .put("content", encodedContent)
                .put("sha", sha)
                .put("branch", "main")
                .toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                mutable to null
            } else {
                val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val msg = runCatching { JSONObject(errBody).optString("message") }.getOrNull()
                null to "GitHub update failed (HTTP $code): ${msg ?: "Check token permissions"}"
            }
        } catch (e: Exception) {
            null to (e.localizedMessage ?: "Failed to update GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    fun getLicenseStatusInfo(): LicenseStatusInfo {
        val snap = getSnapshot()
        val saved = getSavedLicenseKey()
        val isMaster = isMasterKey(saved)
        val masked = if (saved.length > 8) {
            saved.take(6) + "••••" + saved.takeLast(4)
        } else if (saved.isNotBlank()) {
            saved
        } else {
            "FREE-TRIAL"
        }
        return when {
            isMaster -> LicenseStatusInfo(
                statusLabel = "OWNER MASTER",
                maskedKey = masked,
                detailText = "Lifetime Admin Access (Never Expires)",
                isLicensed = true,
                isMaster = true,
                remainingTrialSeconds = 0L
            )
            snap.isLicensed -> LicenseStatusInfo(
                statusLabel = "ACTIVE PRO",
                maskedKey = masked,
                detailText = "Verified via SAGOR License Server",
                isLicensed = true,
                isMaster = false,
                remainingTrialSeconds = 0L
            )
            snap.isLocked -> LicenseStatusInfo(
                statusLabel = "TRIAL EXPIRED",
                maskedKey = "LOCKED",
                detailText = "20-minute free trial ended",
                isLicensed = false,
                isMaster = false,
                remainingTrialSeconds = 0L
            )
            else -> {
                val mins = snap.remainingTrialSeconds / 60L
                val secs = snap.remainingTrialSeconds % 60L
                LicenseStatusInfo(
                    statusLabel = "FREE TRIAL",
                    maskedKey = "TRIAL",
                    detailText = String.format("Remaining: %02d:%02d", mins, secs),
                    isLicensed = false,
                    isMaster = false,
                    remainingTrialSeconds = snap.remainingTrialSeconds
                )
            }
        }
    }

    fun getSnapshot(): LicenseSnapshot {
        val savedKey = getSavedLicenseKey()
        if (savedKey.isNotBlank()) {
            val exp = prefs.getLong(KEY_SAVED_LICENSE_EXPIRES, 0L)
            if (!isMasterKey(savedKey) && exp > 0L && System.currentTimeMillis() > exp) {
                clearSavedLicense()
                prefs.edit().putBoolean(KEY_TRIAL_EXPIRED, true).apply()
                return LicenseSnapshot(isLocked = true, isLicensed = false, remainingTrialSeconds = 0L)
            }
            return LicenseSnapshot(
                isLocked = false,
                isLicensed = true,
                remainingTrialSeconds = 0L
            )
        }

        if (prefs.getBoolean(KEY_TRIAL_EXPIRED, false)) {
            return LicenseSnapshot(
                isLocked = true,
                isLicensed = false,
                remainingTrialSeconds = 0L
            )
        }

        val startMs = prefs.getLong(KEY_TRIAL_START_MS, System.currentTimeMillis())
        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val remainingMs = (TRIAL_DURATION_MS - elapsedMs).coerceAtLeast(0L)

        if (remainingMs <= 0L) {
            prefs.edit().putBoolean(KEY_TRIAL_EXPIRED, true).apply()
            return LicenseSnapshot(
                isLocked = true,
                isLicensed = false,
                remainingTrialSeconds = 0L
            )
        }

        return LicenseSnapshot(
            isLocked = false,
            isLicensed = false,
            remainingTrialSeconds = (remainingMs + 999L) / 1000L
        )
    }

    suspend fun activateLicense(rawKey: String): LicenseCheckResult = withContext(Dispatchers.IO) {
        val candidate = rawKey.trim().uppercase()
        if (candidate.isBlank()) {
            return@withContext LicenseCheckResult.Invalid("Please enter a valid License Key.")
        }

        if (isMasterKey(candidate)) {
            prefs.edit().putString(KEY_SAVED_LICENSE, candidate).apply()
            return@withContext LicenseCheckResult.Valid(candidate, isMaster = true)
        }

        when (val fetch = fetchRemoteLicenseKeys()) {
            is RemoteFetch.Success -> {
                val exp = fetch.activeKeys[candidate]
                if (exp != null) {
                    if (exp > 0L && System.currentTimeMillis() > exp) {
                        LicenseCheckResult.Invalid("This License Key has expired. Contact SK SAGOR to renew.")
                    } else {
                        prefs.edit()
                            .putString(KEY_SAVED_LICENSE, candidate)
                            .putLong(KEY_SAVED_LICENSE_EXPIRES, exp)
                            .apply()
                        LicenseCheckResult.Valid(candidate, isMaster = false)
                    }
                } else {
                    LicenseCheckResult.Invalid("Invalid or deactivated License Key. Contact SK SAGOR.")
                }
            }
            is RemoteFetch.Failure -> {
                LicenseCheckResult.NetworkError(fetch.message)
            }
        }
    }

    /**
     * Checks GitHub licenses.json when online: if the user's saved key was removed or deactivated,
     * revokes local access immediately and locks the app.
     */
    suspend fun revalidateSavedLicense(): Boolean = withContext(Dispatchers.IO) {
        val lockedSaved = prefs.getString(KEY_LOCKED_LICENSE, "")?.trim()?.uppercase().orEmpty()
        val saved = getSavedLicenseKey().uppercase().ifBlank { lockedSaved }
        if (saved.isBlank() || isMasterKey(saved) || saved.startsWith("AUTO-TRX-")) return@withContext true

        when (val fetch = fetchRemoteLicenseKeys()) {
            is RemoteFetch.Success -> {
                val exp = fetch.activeKeys[saved]
                if (exp != null && (exp <= 0L || System.currentTimeMillis() <= exp)) {
                    prefs.edit()
                        .putString(KEY_SAVED_LICENSE, saved)
                        .putLong(KEY_SAVED_LICENSE_EXPIRES, exp)
                        .putBoolean(KEY_TRIAL_EXPIRED, false)
                        .remove(KEY_LOCKED_LICENSE)
                        .apply()
                    true
                } else {
                    prefs.edit()
                        .putString(KEY_LOCKED_LICENSE, saved)
                        .putBoolean(KEY_TRIAL_EXPIRED, true)
                        .apply()
                    clearSavedLicense()
                    false
                }
            }
            is RemoteFetch.Failure -> {
                // Keep current state when offline; only revoke when remote list explicitly confirms removal
                true
            }
        }
    }

    private sealed class RemoteFetch {
        data class Success(val activeKeys: Map<String, Long>) : RemoteFetch()
        data class Failure(val message: String) : RemoteFetch()
    }

    private fun fetchRemoteLicenseKeys(): RemoteFetch {
        var conn: HttpsURLConnection? = null
        return try {
            val url = URL("$LICENSES_JSON_URL?t=${System.currentTimeMillis()}")
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return RemoteFetch.Failure("Could not verify license server (HTTP $code). Check internet & retry.")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val arr = root.optJSONArray("licenses")
            val active = mutableMapOf<String, Long>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val k = obj.optString("key", "").trim().uppercase()
                    val isActive = obj.optBoolean("active", true)
                    val exp = obj.optLong("expiresAt", 0L)
                    if (k.isNotBlank() && isActive) {
                        active[k] = exp
                    }
                }
            }
            RemoteFetch.Success(active)
        } catch (_: Exception) {
            RemoteFetch.Failure("Internet connection required to verify your License Key.")
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        const val TRIAL_DURATION_MS = 20L * 60L * 1000L // 20 minutes
        private const val KEY_TRIAL_START_MS = "trial_start_ms"
        private const val KEY_TRIAL_EXPIRED = "trial_expired_forever"
        private const val KEY_SAVED_LICENSE = "saved_license_key"
        private const val KEY_SAVED_LICENSE_EXPIRES = "saved_license_expires"
        private const val KEY_LOCKED_LICENSE = "locked_license_key"
        private const val KEY_OWNER_GH_TOKEN = "owner_gh_token"
        private const val MASTER_KEY_SHA256 = "dddc2961b688cc038dfd97e6aeb4c90519f90b1cf43d31ee57aa4831edb13c7a"

        private fun isMasterKey(raw: String): Boolean {
            val clean = raw.trim().uppercase()
            if (clean.isEmpty()) return false
            val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }
            return hex == MASTER_KEY_SHA256
        }
        private const val GITHUB_CONTENTS_API_URL =
            "https://api.github.com/repos/lxariyan01608872287-dotcom/SagorAI-Updates/contents/licenses.json"
        private const val LICENSES_JSON_URL =
            "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/licenses.json"
    }
}
