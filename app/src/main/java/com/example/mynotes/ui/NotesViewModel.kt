package com.example.mynotes.ui

// вся логика управления данными, сортировкой и сохранением

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.example.mynotes.data.NotesStorage
import com.example.mynotes.model.NoteItem

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = NotesStorage(application.applicationContext)

    val notes = mutableStateListOf<NoteItem>().apply {
        addAll(storage.loadNotes())
    }

    var activeMenuNoteId by mutableStateOf<String?>(null)
        private set

    var editingNoteId by mutableStateOf<String?>(null)
        private set

    fun addNewNote(): Int {
        finishEditing()
        val newNote = NoteItem(text = "")
        notes.add(newNote)
        editingNoteId = newNote.id
        activeMenuNoteId = null
        return notes.lastIndex
    }

    fun startEditing(noteId: String) {
        if (editingNoteId != noteId) {
            finishEditing()
        }
        activeMenuNoteId = null
        editingNoteId = noteId
    }

    fun updateNoteText(index: Int, newText: String) {
        if (index in notes.indices) {
            notes[index] = notes[index].copy(text = newText)
        }
    }

    fun finishEditing() {
        val currentId = editingNoteId
        if (currentId != null) {
            val index = notes.indexOfFirst { it.id == currentId }
            if (index != -1) {
                if (notes[index].text.isBlank()) {
                    notes.removeAt(index)
                }
                storage.saveNotes(notes)
            }
            editingNoteId = null
        }
    }

    fun toggleMenu(noteId: String) {
        finishEditing()
        activeMenuNoteId = if (activeMenuNoteId == noteId) null else noteId
    }

    fun dismissMenu() {
        activeMenuNoteId = null
    }

    fun moveNote(fromIndex: Int, toIndex: Int) {
        if (fromIndex in notes.indices && toIndex in notes.indices) {
            val movedItem = notes.removeAt(fromIndex)
            notes.add(toIndex, movedItem)
        }
    }

    fun saveOrder() {
        storage.saveNotes(notes)
    }

    fun deleteNote(index: Int): Pair<NoteItem, Int>? {
        if (index !in notes.indices) return null
        val deletedNote = notes[index]
        notes.removeAt(index)
        storage.saveNotes(notes)
        activeMenuNoteId = null
        return deletedNote to index
    }

    fun restoreNote(note: NoteItem, index: Int) {
        val safeIndex = index.coerceIn(0, notes.size)
        notes.add(safeIndex, note)
        storage.saveNotes(notes)
    }

    // Вызывается при сворачивании приложения, чтобы не потерять текущий ввод
    fun saveOnBackground() {
        if (editingNoteId != null) {
            storage.saveNotes(notes)
        }
    }
}