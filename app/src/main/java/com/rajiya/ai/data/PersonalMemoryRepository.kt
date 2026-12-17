package com.rajiya.ai.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class MemoryItem(
    val id: String,
    val category: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class RoutineItem(
    val id: String,
    val title: String,
    val timeHint: String = "",
    val isDone: Boolean = false
)

data class PersonalMemorySnapshot(
    val memories: List<MemoryItem> = emptyList(),
    val routines: List<RoutineItem> = emptyList()
)

class PersonalMemoryRepository(private val context: Context) {

    private val memoryFile: File
        get() = File(context.filesDir, "rajiya_personal_memory.json")

    @Synchronized
    fun load(): PersonalMemorySnapshot {
        return try {
            if (!memoryFile.exists()) return PersonalMemorySnapshot()
            val raw = memoryFile.readText()
            if (raw.isBlank()) return PersonalMemorySnapshot()
            val root = JSONObject(raw)

            val memList = mutableListOf<MemoryItem>()
            val memArr = root.optJSONArray("memories")
            if (memArr != null) {
                for (i in 0 until memArr.length()) {
                    val obj = memArr.optJSONObject(i) ?: continue
                    val content = obj.optString("content", "").trim()
                    if (content.isNotBlank()) {
                        memList.add(
                            MemoryItem(
                                id = obj.optString("id", "${System.currentTimeMillis()}_$i"),
                                category = obj.optString("category", "Note"),
                                content = content,
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }

            val routineList = mutableListOf<RoutineItem>()
            val routineArr = root.optJSONArray("routines")
            if (routineArr != null) {
                for (i in 0 until routineArr.length()) {
                    val obj = routineArr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        routineList.add(
                            RoutineItem(
                                id = obj.optString("id", "${System.currentTimeMillis()}_r$i"),
                                title = title,
                                timeHint = obj.optString("timeHint", ""),
                                isDone = obj.optBoolean("isDone", false)
                            )
                        )
                    }
                }
            }

            PersonalMemorySnapshot(memories = memList, routines = routineList)
        } catch (_: Exception) {
            PersonalMemorySnapshot()
        }
    }

    @Synchronized
    private fun save(snapshot: PersonalMemorySnapshot) {
        try {
            val memArr = JSONArray()
            snapshot.memories.forEach { m ->
                memArr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("category", m.category)
                        .put("content", m.content)
                        .put("createdAt", m.createdAt)
                )
            }

            val routineArr = JSONArray()
            snapshot.routines.forEach { r ->
                routineArr.put(
                    JSONObject()
                        .put("id", r.id)
                        .put("title", r.title)
                        .put("timeHint", r.timeHint)
                        .put("isDone", r.isDone)
                )
            }

            val root = JSONObject()
                .put("memories", memArr)
                .put("routines", routineArr)

            memoryFile.writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun addMemory(category: String, content: String): PersonalMemorySnapshot {
        val clean = content.trim()
        if (clean.isEmpty()) return load()
        val cur = load()
        val deduped = cur.memories.filterNot { it.content.equals(clean, ignoreCase = true) }
        val next = cur.copy(
            memories = listOf(
                MemoryItem(
                    id = "${System.currentTimeMillis()}_m",
                    category = category.ifBlank { "Note" },
                    content = clean
                )
            ) + deduped
        )
        save(next)
        return next
    }

    @Synchronized
    fun deleteMemory(id: String): PersonalMemorySnapshot {
        val cur = load()
        val next = cur.copy(memories = cur.memories.filterNot { it.id == id })
        save(next)
        return next
    }

    @Synchronized
    fun addRoutine(title: String, timeHint: String = ""): PersonalMemorySnapshot {
        val clean = title.trim()
        if (clean.isEmpty()) return load()
        val cur = load()
        val next = cur.copy(
            routines = cur.routines + RoutineItem(
                id = "${System.currentTimeMillis()}_r",
                title = clean,
                timeHint = timeHint.trim(),
                isDone = false
            )
        )
        save(next)
        return next
    }

    @Synchronized
    fun toggleRoutine(id: String): PersonalMemorySnapshot {
        val cur = load()
        val next = cur.copy(
            routines = cur.routines.map {
                if (it.id == id) it.copy(isDone = !it.isDone) else it
            }
        )
        save(next)
        return next
    }

    @Synchronized
    fun completeRoutineByTitle(query: String): Pair<PersonalMemorySnapshot, Boolean> {
        val q = query.trim().lowercase()
        val cur = load()
        var matched = false
        val updated = cur.routines.map {
            if (it.title.lowercase().contains(q) || q.contains(it.title.lowercase())) {
                matched = true
                it.copy(isDone = true)
            } else {
                it
            }
        }
        val next = cur.copy(routines = updated)
        if (matched) save(next)
        return next to matched
    }

    @Synchronized
    fun deleteRoutine(id: String): PersonalMemorySnapshot {
        val cur = load()
        val next = cur.copy(routines = cur.routines.filterNot { it.id == id })
        save(next)
        return next
    }

    fun buildMemoryContextForPrompt(): String {
        val snap = load()
        if (snap.memories.isEmpty() && snap.routines.isEmpty()) return ""
        return buildString {
            append("\n[User Personal Memory & Routine]\n")
            if (snap.memories.isNotEmpty()) {
                append("Saved facts about the user:\n")
                snap.memories.take(25).forEach { m ->
                    append("- (${m.category}) ${m.content}\n")
                }
            }
            if (snap.routines.isNotEmpty()) {
                append("Daily routine / tasks:\n")
                snap.routines.take(20).forEach { r ->
                    val status = if (r.isDone) "DONE" else "PENDING"
                    val timePart = if (r.timeHint.isNotBlank()) " [${r.timeHint}]" else ""
                    append("- [$status] ${r.title}$timePart\n")
                }
            }
            append("Use this context naturally when helpful without repeating it unnecessarily.")
        }
    }
}
