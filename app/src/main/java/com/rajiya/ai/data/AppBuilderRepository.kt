package com.rajiya.ai.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BuiltAppItem(
    val id: String,
    val title: String,
    val category: String,
    val filePath: String,
    val createdAt: String
)

class AppBuilderRepository(private val context: Context) {

    private val appsDir: File
        get() = File(context.filesDir, "sagor_apps").apply { mkdirs() }

    private val indexFile: File
        get() = File(appsDir, "apps_index.json")

    fun listApps(): List<BuiltAppItem> {
        return try {
            if (!indexFile.exists()) return emptyList()
            val raw = indexFile.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            val list = mutableListOf<BuiltAppItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val path = obj.optString("filePath", "")
                if (path.isNotBlank() && File(path).exists()) {
                    list.add(
                        BuiltAppItem(
                            id = obj.optString("id"),
                            title = obj.optString("title", "SAGOR App"),
                            category = obj.optString("category", "Web App"),
                            filePath = path,
                            createdAt = obj.optString("createdAt", "")
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveIndex(list: List<BuiltAppItem>) {
        val arr = JSONArray()
        list.take(40).forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("category", item.category)
                    .put("filePath", item.filePath)
                    .put("createdAt", item.createdAt)
            )
        }
        indexFile.writeText(arr.toString())
    }

    fun injectLicenseGuard(htmlCode: String, licenseKey: String): String {
        val cleanKey = licenseKey.trim().ifBlank { "FREE_TRIAL" }
        if (cleanKey.equals("OWNER", ignoreCase = true)) return htmlCode
        if (htmlCode.contains("SAGOR_AI_REMOTE_GUARD")) return htmlCode
        val guardScript = """
<script id="SAGOR_AI_REMOTE_GUARD">
(function(){
  var K = ${JSONObject.quote(cleanKey)};
  var U = "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/licenses.json";
  function showLock(msg){
    var el = document.getElementById("sagor-lock-overlay");
    if(!el){
      el = document.createElement("div");
      el.id = "sagor-lock-overlay";
      el.style.cssText = "position:fixed;inset:0;z-index:2147483647;background:#03060e;color:#ff6e6e;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:24px;font-family:sans-serif;";
      document.body.appendChild(el);
    }
    el.innerHTML = "<div style='font-size:40px;margin-bottom:12px;'>🔒</div><div style='font-size:20px;font-weight:700;margin-bottom:8px;'>Access Locked by SAGOR AI</div><div style='font-size:14px;color:#cbd5e1;'>" + msg + "</div>";
  }
  function hideLock(){
    var el = document.getElementById("sagor-lock-overlay");
    if(el) el.remove();
  }
  function check(){
    if(K === "FREE_TRIAL"){ showLock("ফ্রি ট্রায়ালে বানানো অ্যাপ। অনুমোদিত VIP License Key প্রয়োজন।"); return; }
    fetch(U + "?t=" + Date.now(), {cache:"no-store"}).then(function(r){ return r.json(); }).then(function(d){
      var list = (d && d.licenses) || [];
      var hit = list.find(function(x){ return (x.key||"").toUpperCase() === K.toUpperCase(); });
      var exp = hit && hit.expiresAt ? Number(hit.expiresAt) : 0;
      if(!hit || !hit.active || (exp > 0 && exp <= Date.now())){
        try{ localStorage.setItem("sagor_guard_locked","1"); }catch(e){}
        showLock("Owner কর্তৃক এই অ্যাপটি লক করা হয়েছে বা লাইসেন্সের মেয়াদ শেষ।");
      } else {
        try{ localStorage.removeItem("sagor_guard_locked"); }catch(e){}
        hideLock();
      }
    }).catch(function(){
      try{ if(localStorage.getItem("sagor_guard_locked")==="1") showLock("Owner কর্তৃক এই অ্যাপটি লক করা হয়েছে।"); }catch(e){}
    });
  }
  if(document.readyState==="loading"){ document.addEventListener("DOMContentLoaded", check); } else { check(); }
  setInterval(check, 30000);
})();
</script>
""".trimIndent()
        return if (htmlCode.contains("</body>", ignoreCase = true)) {
            htmlCode.replace("</body>", "$guardScript\n</body>", ignoreCase = true)
        } else {
            "$htmlCode\n$guardScript"
        }
    }

    fun saveApp(title: String, category: String, htmlCode: String, licenseKey: String = "OWNER"): BuiltAppItem {
        val id = System.currentTimeMillis().toString()
        val safeTitle = title.trim().ifBlank { "SAGOR App" }
        val safeCat = category.trim().ifBlank { "Web App" }
        val file = File(appsDir, "app_$id.html")
        val cleanHtml = injectLicenseGuard(extractHtml(htmlCode), licenseKey)
        file.writeText(cleanHtml, Charsets.UTF_8)
        val ts = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        val item = BuiltAppItem(
            id = id,
            title = safeTitle,
            category = safeCat,
            filePath = file.absolutePath,
            createdAt = ts
        )
        val next = listOf(item) + listApps()
        saveIndex(next)
        return item
    }

    fun deleteApp(id: String): List<BuiltAppItem> {
        val current = listApps()
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val next = current.filterNot { it.id == id }
        saveIndex(next)
        return next
    }

    companion object {
        fun extractHtml(raw: String): String {
            val trimmed = raw.trim()
            val fenced = Regex("```html\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(trimmed)
            if (fenced != null) return fenced.groupValues[1].trim()
            val genericFence = Regex("```\\s*([\\s\\S]*?)```").find(trimmed)
            if (genericFence != null && genericFence.groupValues[1].contains("<html", ignoreCase = true)) {
                return genericFence.groupValues[1].trim()
            }
            return trimmed
        }

        fun exportToDownloads(context: Context, title: String, filePath: String): Pair<Boolean, String> {
            val src = File(filePath)
            if (!src.exists()) return false to "App file not found."
            val cleanName = title.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "SagorApp" }
            val fileName = "${cleanName}_${System.currentTimeMillis() / 1000}.html"
            return try {
                val bytes = src.readBytes()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "text/html")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return false to "Could not create HTML file."
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    true to "Saved to Downloads/$fileName"
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dir.mkdirs()
                    FileOutputStream(File(dir, fileName)).use { it.write(bytes) }
                    true to "Saved to Downloads/$fileName"
                }
            } catch (e: Exception) {
                false to (e.localizedMessage ?: "Export failed.")
            }
        }

        fun shareHtml(context: Context, title: String, filePath: String) {
            val src = File(filePath)
            if (!src.exists()) return
            try {
                val shareCopy = File(context.cacheDir, "SagorApp_Share.html")
                src.copyTo(shareCopy, overwrite = true)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareCopy)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/html"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, "$title — Built with SAGOR AI")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share App / Platform").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }
}
