package com.reminderyourfuture.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

enum class Repeat(val label: String) { Never("Once"), Daily("Daily"), Weekly("Weekly"), Monthly("Monthly"), Yearly("Yearly") }

data class Reminder(
    val id: Int, val title: String, val note: String,
    val start: LocalDateTime, val repeat: Repeat,
    val due: LocalDateTime = start, val done: Boolean = false
) {
    fun dueMillis(): Long = due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** The next repeat after now, counted from the first date so that the 31st stays the 31st. */
    fun next(now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        if (repeat == Repeat.Never) return null
        var k = 0L
        var t = start
        while (!t.isAfter(now) || !t.isAfter(due)) {
            k++
            t = when (repeat) {
                Repeat.Daily -> start.plusDays(k)
                Repeat.Weekly -> start.plusWeeks(k)
                Repeat.Monthly -> start.plusMonths(k)
                else -> start.plusYears(k)
            }
        }
        return t
    }
}

/** All reminders stay on this phone. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun all(): List<Reminder> {
        val list = JSONArray(prefs.getString("list", "[]") ?: "[]")
        return (0 until list.length()).map { read(list.getJSONObject(it)) }.sortedBy { it.due }
    }

    fun find(id: Int) = all().firstOrNull { it.id == id }

    fun put(r: Reminder) = write(all().filter { it.id != r.id } + r)

    fun remove(id: Int) = write(all().filter { it.id != id })

    fun newId(): Int = prefs.getInt("lastId", 0).plus(1).also { prefs.edit().putInt("lastId", it).apply() }

    private fun write(items: List<Reminder>) {
        val json = JSONArray(items.map {
            JSONObject().put("id", it.id).put("title", it.title).put("note", it.note)
                .put("start", it.start.toString()).put("repeat", it.repeat.name)
                .put("due", it.due.toString()).put("done", it.done)
        })
        prefs.edit().putString("list", json.toString()).apply()
    }

    private fun read(o: JSONObject) = Reminder(
        o.getInt("id"), o.getString("title"), o.getString("note"),
        LocalDateTime.parse(o.getString("start")), Repeat.valueOf(o.getString("repeat")),
        LocalDateTime.parse(o.getString("due")), o.getBoolean("done")
    )
}
