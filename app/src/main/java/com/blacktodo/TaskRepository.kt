package com.blacktodo

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Persists the task list as one JSON array in SharedPreferences. */
class TaskRepository(private val prefs: SharedPreferences) {

    fun load(): MutableList<Task> {
        val raw = prefs.getString(KEY, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Task(
                    o.getLong("id"),
                    o.getString("text"),
                    o.getBoolean("done"),
                    o.optLong("remindAt", 0),
                    Repeat.from(o.optString("repeat", "none"))
                )
            }
        } catch (e: JSONException) {
            mutableListOf()
        }
    }

    fun save(tasks: List<Task>) {
        val arr = JSONArray()
        for (task in tasks) {
            arr.put(
                JSONObject()
                    .put("id", task.id)
                    .put("text", task.text)
                    .put("done", task.done)
                    .put("remindAt", task.remindAt)
                    .put("repeat", task.repeat.name)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "tasks_json"
    }
}
