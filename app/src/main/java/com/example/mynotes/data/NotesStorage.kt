package com.example.mynotes.data

// Работа с памятью

import android.content.Context
import androidx.core.content.edit
import com.example.mynotes.model.NoteItem
import org.json.JSONArray
import org.json.JSONObject

class NotesStorage(context: Context) {
    private val sharedPrefs = context.getSharedPreferences("my_notes_storage", Context.MODE_PRIVATE)

    // Загрузка списка заметок
    fun loadNotes(): List<NoteItem> {
        val loadedList = mutableListOf<NoteItem>()
        val jsonString = sharedPrefs.getString("notes_list_json", null)

        if (jsonString != null) {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val text = obj.getString("text")
                // Защита от пустых блоков при аварийном закрытии
                if (text.isNotBlank()) {
                    loadedList.add(NoteItem(id = obj.getString("id"), text = text))
                }
            }
        } else {
            // Миграция из самой первой версии приложения
            val oldText = sharedPrefs.getString("saved_note", "") ?: ""
            if (oldText.isNotBlank()) {
                oldText.lines()
                    .map { it.trim().replaceFirst(Regex("^\\d+[.)]\\s*"), "") }
                    .filter { it.isNotEmpty() }
                    .forEach { loadedList.add(NoteItem(text = it)) }
            }
        }
        return loadedList
    }

    // Сохранение списка заметок
    fun saveNotes(notes: List<NoteItem>) {
        val jsonArray = JSONArray()
        notes.forEach { note ->
            val obj = JSONObject().apply {
                put("id", note.id)
                put("text", note.text)
            }
            jsonArray.put(obj)
        }
        sharedPrefs.edit { putString("notes_list_json", jsonArray.toString()) }
    }
}