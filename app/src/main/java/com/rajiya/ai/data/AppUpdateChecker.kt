package com.rajiya.ai.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

object AppUpdateChecker {
    private const val VERSION_CHECK_URL =
        "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/version.json"
    private const val DEFAULT_APK_URL =
        "https://github.com/lxariyan01608872287-dotcom/SagorAI-Updates/releases/latest/download/SagorAI.apk"

    fun checkForUpdate(context: Context): AppUpdateInfo? {
        return try {
            val currentVersionCode = getInstalledVersionCode(context)
            val conn = (URL("$VERSION_CHECK_URL?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                useCaches = false
                setRequestProperty("Connection", "close")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", "").trim()
            val apkUrl = json.optString("apkUrl", "").trim().ifBlank { DEFAULT_APK_URL }
            val notes = json.optString("notes", "").trim()

            if (remoteCode > currentVersionCode && apkUrl.startsWith("https://")) {
                AppUpdateInfo(
                    versionCode = remoteCode,
                    versionName = remoteName.ifBlank { remoteCode.toString() },
                    apkUrl = apkUrl,
                    notes = notes
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun downloadAndInstallUpdate(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                withContext(Dispatchers.Main) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(permIntent)
                }
                return@withContext Result.failure(
                    IllegalStateException("Allow 'Install unknown apps' permission, then tap Update again.")
                )
            }

            var currentUrl = apkUrl
            var conn: HttpURLConnection? = null
            for (hop in 0 until 6) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    useCaches = false
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) break
                    currentUrl = loc
                } else {
                    conn = c
                    break
                }
            }

            val activeConn = conn ?: return@withContext Result.failure(
                IllegalStateException("Could not connect to update server.")
            )
            if (activeConn.responseCode !in 200..299) {
                val code = activeConn.responseCode
                activeConn.disconnect()
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }

            val totalBytes = activeConn.contentLengthLong
            val outFile = File(context.cacheDir, "SagorAI-update.apk")
            if (outFile.exists()) outFile.delete()
            activeConn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastPct = -1
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            activeConn.disconnect()

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }
            Result.success("Installing...")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledVersionCode(context: Context): Int {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode.toInt()
        } else {
            pkgInfo.versionCode
        }
    }
}
