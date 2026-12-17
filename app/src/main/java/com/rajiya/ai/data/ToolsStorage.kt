package com.rajiya.ai.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExpenseEntry(
    val id: Long,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val date: String
)

data class HabitEntry(
    val id: Long,
    val title: String,
    val done: Boolean
)

data class VaultNote(
    val id: Long,
    val label: String,
    val secret: String
)

data class QuickNote(
    val id: Long,
    val title: String,
    val body: String
)

object ToolsStorage {
    private const val PREFS = "sagor_tools_hub_prefs"
    private const val KEY_EXPENSES = "expenses_json"
    private const val KEY_HABITS = "habits_json"
    private const val KEY_VAULT = "vault_json"
    private const val KEY_NOTES = "notes_json"
    private const val KEY_PIN = "app_pin_code"
    private const val KEY_AI_MODE = "custom_ai_mode"
    private const val KEY_WELCOME_ENABLED = "voice_welcome_enabled"
    private const val KEY_WELCOME_NAME = "voice_welcome_name"
    private const val KEY_AD_REWARD_COUNT = "ad_reward_count"
    private const val KEY_AD_REWARD_DATE = "ad_reward_date"
    private const val KEY_OWNER_BKASH = "owner_bkash_number_v2"
    private const val KEY_OWNER_NAGAD = "owner_nagad_number_v2"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // --- App PIN Lock ---
    fun getPin(context: Context): String = prefs(context).getString(KEY_PIN, "") ?: ""
    fun isPinEnabled(context: Context): Boolean = getPin(context).length == 4
    fun setPin(context: Context, pin: String) {
        prefs(context).edit().putString(KEY_PIN, pin.trim()).apply()
    }
    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_PIN).apply()
    }

    // --- Custom AI Mode ---
    fun getAiMode(context: Context): String =
        prefs(context).getString(KEY_AI_MODE, "Default") ?: "Default"

    fun setAiMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_AI_MODE, mode).apply()
    }

    fun getAiModePrefix(context: Context): String = when (getAiMode(context)) {
        "Teacher" -> "[Act as a patient, step-by-step Bangla & English Teacher] "
        "Coder" -> "[Act as an expert Senior Software & Android Developer] "
        "Friend" -> "[Act as a warm, cheerful Bengali best friend] "
        "Islamic" -> "[Act as a respectful, authentic Islamic knowledge helper] "
        else -> ""
    }

    // --- Personal Voice Welcome ---
    fun isVoiceWelcomeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WELCOME_ENABLED, false)

    fun setVoiceWelcome(context: Context, enabled: Boolean, name: String) {
        prefs(context).edit()
            .putBoolean(KEY_WELCOME_ENABLED, enabled)
            .putString(KEY_WELCOME_NAME, name.trim())
            .apply()
    }

    fun getWelcomeName(context: Context): String =
        prefs(context).getString(KEY_WELCOME_NAME, "Sagor") ?: "Sagor"

    // --- Owner bKash & Nagad Numbers ---
    fun getOwnerBkashNumber(context: Context): String =
        prefs(context).getString(KEY_OWNER_BKASH, "01937697314") ?: "01937697314"

    fun setOwnerBkashNumber(context: Context, number: String) {
        prefs(context).edit().putString(KEY_OWNER_BKASH, number.trim()).apply()
    }

    fun getOwnerNagadNumber(context: Context): String =
        prefs(context).getString(KEY_OWNER_NAGAD, "01608872287") ?: "01608872287"

    fun setOwnerNagadNumber(context: Context, number: String) {
        prefs(context).edit().putString(KEY_OWNER_NAGAD, number.trim()).apply()
    }

    // --- Daily Ad Reward Counter ---
    fun getTodayRewardCount(context: Context): Int {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val savedDate = prefs(context).getString(KEY_AD_REWARD_DATE, "")
        return if (savedDate == today) prefs(context).getInt(KEY_AD_REWARD_COUNT, 0) else 0
    }

    fun incrementRewardCount(context: Context): Int {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val next = getTodayRewardCount(context) + 1
        prefs(context).edit()
            .putString(KEY_AD_REWARD_DATE, today)
            .putInt(KEY_AD_REWARD_COUNT, next)
            .apply()
        return next
    }

    // --- Expenses ---
    fun getExpenses(context: Context): List<ExpenseEntry> {
        val raw = prefs(context).getString(KEY_EXPENSES, "[]") ?: "[]"
        val list = mutableListOf<ExpenseEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ExpenseEntry(
                        id = o.optLong("id"),
                        title = o.optString("title"),
                        amount = o.optDouble("amount"),
                        isIncome = o.optBoolean("isIncome"),
                        date = o.optString("date")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun addExpense(context: Context, title: String, amount: Double, isIncome: Boolean) {
        val list = getExpenses(context).toMutableList()
        val date = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date())
        list.add(0, ExpenseEntry(System.currentTimeMillis(), title, amount, isIncome, date))
        saveExpenses(context, list)
    }

    fun deleteExpense(context: Context, id: Long) {
        saveExpenses(context, getExpenses(context).filterNot { it.id == id })
    }

    private fun saveExpenses(context: Context, list: List<ExpenseEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("amount", it.amount)
                put("isIncome", it.isIncome)
                put("date", it.date)
            })
        }
        prefs(context).edit().putString(KEY_EXPENSES, arr.toString()).apply()
    }

    // --- Habits ---
    fun getHabits(context: Context): List<HabitEntry> {
        val raw = prefs(context).getString(KEY_HABITS, "[]") ?: "[]"
        val list = mutableListOf<HabitEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(HabitEntry(o.optLong("id"), o.optString("title"), o.optBoolean("done")))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun addHabit(context: Context, title: String) {
        val list = getHabits(context).toMutableList()
        list.add(0, HabitEntry(System.currentTimeMillis(), title, false))
        saveHabits(context, list)
    }

    fun toggleHabit(context: Context, id: Long) {
        saveHabits(context, getHabits(context).map { if (it.id == id) it.copy(done = !it.done) else it })
    }

    fun deleteHabit(context: Context, id: Long) {
        saveHabits(context, getHabits(context).filterNot { it.id == id })
    }

    private fun saveHabits(context: Context, list: List<HabitEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("done", it.done)
            })
        }
        prefs(context).edit().putString(KEY_HABITS, arr.toString()).apply()
    }

    // --- Secret Vault ---
    fun getVaultNotes(context: Context): List<VaultNote> {
        val raw = prefs(context).getString(KEY_VAULT, "[]") ?: "[]"
        val list = mutableListOf<VaultNote>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(VaultNote(o.optLong("id"), o.optString("label"), o.optString("secret")))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun addVaultNote(context: Context, label: String, secret: String) {
        val list = getVaultNotes(context).toMutableList()
        list.add(0, VaultNote(System.currentTimeMillis(), label, secret))
        saveVaultNotes(context, list)
    }

    fun deleteVaultNote(context: Context, id: Long) {
        saveVaultNotes(context, getVaultNotes(context).filterNot { it.id == id })
    }

    private fun saveVaultNotes(context: Context, list: List<VaultNote>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("label", it.label)
                put("secret", it.secret)
            })
        }
        prefs(context).edit().putString(KEY_VAULT, arr.toString()).apply()
    }

    // --- Offline Quick Notes ---
    fun getQuickNotes(context: Context): List<QuickNote> {
        val raw = prefs(context).getString(KEY_NOTES, "[]") ?: "[]"
        val list = mutableListOf<QuickNote>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(QuickNote(o.optLong("id"), o.optString("title"), o.optString("body")))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun addQuickNote(context: Context, title: String, body: String) {
        val list = getQuickNotes(context).toMutableList()
        list.add(0, QuickNote(System.currentTimeMillis(), title, body))
        saveQuickNotes(context, list)
    }

    fun deleteQuickNote(context: Context, id: Long) {
        saveQuickNotes(context, getQuickNotes(context).filterNot { it.id == id })
    }

    private fun saveQuickNotes(context: Context, list: List<QuickNote>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("body", it.body)
            })
        }
        prefs(context).edit().putString(KEY_NOTES, arr.toString()).apply()
    }
}
