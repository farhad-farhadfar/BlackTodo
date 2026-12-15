package com.blacktodo

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Persists the task list as one JSON array in SharedPreferences (v3 schema, v1/v2 readable). */
class TaskRepository(private val prefs: SharedPreferences) {

    fun load(): MutableList<Task> {
        val raw = prefs.getString(KEY, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i -> readTask(arr.getJSONObject(i)) }
        } catch (e: JSONException) {
            mutableListOf()
        }
    }

    fun save(tasks: List<Task>) {
        prefs.edit().putString(KEY, toJson(tasks)).apply()
    }

    /** Full backup as a JSON document (the same array) for clipboard export. */
    fun exportJson(tasks: List<Task>): String = toJson(tasks)

    /** Reads tasks from an exported document; null when it is not a task array. */
    fun importJson(raw: String): List<Task>? = try {
        val arr = JSONArray(raw.trim())
        val list = ArrayList<Task>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!o.has("text")) continue
            list.add(readTask(o))
        }
        list
    } catch (e: JSONException) {
        null
    }

    private fun toJson(tasks: List<Task>): String {
        val arr = JSONArray()
        for (task in tasks) {
            val sub = JSONArray()
            for (s in task.subtasks) {
                sub.put(JSONObject().put("id", s.id).put("text", s.text).put("done", s.done))
            }
            arr.put(
                JSONObject()
                    .put("id", task.id)
                    .put("text", task.text)
                    .put("done", task.done)
                    .put("remindAt", task.remindAt)
                    .put("repeat", task.repeat.name)
                    .put("notes", task.notes)
                    .put("priority", task.priority.name)
                    .put("category", task.category)
                    .put("subtasks", sub)
                    .put("createdAt", task.createdAt)
                    .put("completedAt", task.completedAt)
            )
        }
        return arr.toString()
    }

    private fun readTask(o: JSONObject): Task {
        val subs = ArrayList<Subtask>()
        val arr = o.optJSONArray("subtasks")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                subs.add(
                    Subtask(
                        s.optLong("id", 0),
                        s.optString("text", ""),
                        s.optBoolean("done", false)
                    )
                )
            }
        }
        return Task(
            id = o.getLong("id"),
            text = o.getString("text"),
            done = o.getBoolean("done"),
            remindAt = o.optLong("remindAt", 0),
            repeat = Repeat.from(o.optString("repeat", "none")),
            notes = o.optString("notes", ""),
            priority = Priority.from(o.optString("priority", "none")),
            category = o.optString("category", ""),
            subtasks = subs,
            createdAt = o.optLong("createdAt", 0),
            completedAt = o.optLong("completedAt", 0)
        )
    }

    companion object {
        private const val KEY = "tasks_json"
    }
}
