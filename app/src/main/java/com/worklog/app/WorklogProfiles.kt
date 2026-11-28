package com.worklog.app

import android.content.Context
import com.worklog.shared.WorklogProfile
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Profile metadata lives outside each journal database so switching cannot expose another profile's records. */
class WorklogProfiles(context: Context) {
    private val prefs = context.getSharedPreferences("worklog_profiles", Context.MODE_PRIVATE)
    @Synchronized fun all(): List<WorklogProfile> {
        val raw = prefs.getString("profiles", null)
        if (raw == null) {
            val initial = listOf(WorklogProfile("work", "Work", "briefcase-business"), WorklogProfile("demo", "Demo", "chart-no-axes-combined"))
            write(initial); prefs.edit().putString("active", "work").apply(); return initial
        }
        return runCatching {
            val json = JSONArray(raw); (0 until json.length()).map { i -> json.getJSONObject(i).let { WorklogProfile(it.getString("id"), it.getString("name"), it.optString("icon", "folder")) } }
        }.getOrDefault(listOf(WorklogProfile("work", "Work", "briefcase-business"))).ifEmpty { listOf(WorklogProfile("work", "Work", "briefcase-business")) }
    }
    @Synchronized fun activeId(): String = prefs.getString("active", null)?.takeIf { id -> all().any { it.id == id } } ?: all().first().id
    @Synchronized fun create(name: String, icon: String): WorklogProfile {
        require(name.trim().length in 1..32) { "Profile names must be 1–32 characters." }
        val current = all(); require(current.none { it.name.equals(name.trim(), true) }) { "A profile with this name already exists." }
        val row = WorklogProfile(UUID.randomUUID().toString(), name.trim(), icon)
        write(current + row); return row
    }
    @Synchronized fun update(row: WorklogProfile) {
        require(row.id in all().map { it.id })
        require(row.name.trim().length in 1..32)
        require(all().none { it.id != row.id && it.name.equals(row.name.trim(), true) }) { "A profile with this name already exists." }
        write(all().map { if (it.id == row.id) row.copy(name = row.name.trim()) else it })
    }
    @Synchronized fun delete(id: String) {
        require(id != activeId()) { "Switch to another profile before deleting this one." }
        require(all().size > 1) { "Keep at least one profile." }
        write(all().filterNot { it.id == id })
    }
    fun select(id: String) { require(all().any { it.id == id }); prefs.edit().putString("active", id).apply() }
    private fun write(rows: List<WorklogProfile>) {
        val json = JSONArray(); rows.forEach { json.put(JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon)) }
        prefs.edit().putString("profiles", json.toString()).apply()
    }
}

fun databaseNameForProfile(id: String): String = if (id == "work") "worklog.db" else "worklog-profile-$id.db"
