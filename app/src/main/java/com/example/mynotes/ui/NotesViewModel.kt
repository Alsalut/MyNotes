package com.example.mynotes.ui

// вся логика управления данными, сортировкой и сохранением
// добавлена логика развёрнутой карточки и режимов старта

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

    var isQuickNoteMode by mutableStateOf(storage.isQuickNoteMode)
        private set

    var activeMenuNoteId by mutableStateOf<String?>(null)
        private set

    var editingNoteId by mutableStateOf<String?>(null)
        private set

    var expandedNoteId by mutableStateOf<String?>(null)
        private set

    init {
        // Если включён режим «Быстрая заметка», сразу создаём пустую карточку сверху
        if (isQuickNoteMode) {
            val newNote = NoteItem(text = "")
            notes.add(0, newNote)
            editingNoteId = newNote.id
        }
    }

    fun toggleLaunchMode() {
        isQuickNoteMode = !isQuickNoteMode
        storage.isQuickNoteMode = isQuickNoteMode
    }

    fun addNewNote(): Int {
        finishEditing()
        expandedNoteId = null
        val newNote = NoteItem(text = "")
        // В режиме быстрой заметки добавляем в начало, иначе в конец
        val targetIndex = if (isQuickNoteMode) 0 else notes.size
        notes.add(targetIndex, newNote)
        editingNoteId = newNote.id
        activeMenuNoteId = null
        return targetIndex
    }

    fun handleCardClick(noteId: String, isTextOverflowing: Boolean) {
        activeMenuNoteId = null

        // Если текст обрезан и карточка ещё не развёрнута — сначала разворачиваем её
        if (isTextOverflowing && expandedNoteId != noteId && editingNoteId != noteId) {
            finishEditing()
            expandedNoteId = noteId
            return
        }

        // Если карточка уже развёрнута или помещается целиком — открываем редактирование
        if (editingNoteId != noteId) {
            finishEditing()
        }
        expandedNoteId = noteId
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

    fun collapseAll() {
        expandedNoteId = null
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
        if (expandedNoteId == deletedNote.id) {
            expandedNoteId = null
        }
        return deletedNote to index
    }

    fun restoreNote(note: NoteItem, index: Int) {
        val safeIndex = index.coerceIn(0, notes.size)
        notes.add(safeIndex, note)
        storage.saveNotes(notes)
    }

    fun saveOnBackground() {
        if (editingNoteId != null) {
            storage.saveNotes(notes)
        }
    }
}