package com.developers_stop.smartcalc.data

import android.content.Context
import com.developers_stop.smartcalc.engine.HistoryItem

/** Saves calculation history offline in SharedPreferences (no database, no permissions). */
class HistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun load(): List<HistoryItem> {
        val text = prefs.getString(KEY, "").orEmpty()
        if (text.isEmpty()) return emptyList()
        return text.split(ENTRY_SEP).mapNotNull { line ->
            val parts = line.split(FIELD_SEP)
            when (parts.size) {
                2 -> HistoryItem(parts[0], parts[1], degrees = true) // saved before the angle mode was stored
                3 -> HistoryItem(parts[0], parts[1], degrees = parts[2] != "R")
                else -> null
            }
        }
    }

    fun save(items: List<HistoryItem>) {
        val text = items.joinToString(ENTRY_SEP.toString()) { "${it.expression}$FIELD_SEP${it.result}$FIELD_SEP${if (it.degrees) "D" else "R"}" }
        prefs.edit().putString(KEY, text).apply()
    }

    private companion object {
        const val KEY = "items"
        const val ENTRY_SEP = '\n'
        const val FIELD_SEP = '\u001F'
    }
}
