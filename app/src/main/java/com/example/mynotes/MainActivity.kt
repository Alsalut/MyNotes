package com.example.mynotes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// Модель одной заметки с уникальным ID для корректной анимации и работы списка
data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoteScreen()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val sharedPrefs = remember {
        context.getSharedPreferences("my_notes_storage", Context.MODE_PRIVATE)
    }

    // Загрузка заметок (с поддержкой переноса старой сплошной заметки)
    val notes = remember {
        mutableStateListOf<NoteItem>().apply {
            val jsonString = sharedPrefs.getString("notes_list_json", null)
            if (jsonString != null) {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    add(NoteItem(id = obj.getString("id"), text = obj.getString("text")))
                }
            } else {
                // Миграция из старой версии приложения
                val oldText = sharedPrefs.getString("saved_note", "") ?: ""
                if (oldText.isNotBlank()) {
                    oldText.lines()
                        .map { it.trim().replaceFirst(Regex("^\\d+[.)]\\s*"), "") } // убираем старую ручную нумерацию
                        .filter { it.isNotEmpty() }
                        .forEach { add(NoteItem(text = it)) }
                }
            }
        }
    }

    // Функция сохранения списка в память
    fun saveNotes() {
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

    // ID заметки, для которой открыто меню действий (при долгом нажатии)
    var activeMenuNoteId by remember { mutableStateOf<String?>(null) }
    // ID заметки, которая сейчас редактируется
    var editingNoteId by remember { mutableStateOf<String?>(null) }

    val bgColor = colorResource(R.color.background_dark_grey)
    val textYellow = colorResource(R.color.text_yellow)
    val textRed = colorResource(R.color.text_red)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .systemBarsPadding()
            .imePadding(),
        containerColor = bgColor,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val newNote = NoteItem(text = "")
                    notes.add(newNote)
                    editingNoteId = newNote.id
                    activeMenuNoteId = null
                    saveNotes()
                    coroutineScope.launch {
                        listState.animateScrollToItem(notes.lastIndex)
                    }
                },
                containerColor = textYellow,
                contentColor = Color.Black
            ) {
                Icon(Icons.Default.Add, contentDescription = "Добавить заметку")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp), // отступ снизу под кнопку "+"
            verticalArrangement = Arrangement.spacedBy(12.dp) // Пункт 2: отступ между блоками
        ) {
            itemsIndexed(
                items = notes,
                key = { _, item -> item.id }
            ) { index, note ->
                val isMenuOpen = activeMenuNoteId == note.id
                val isEditing = editingNoteId == note.id

                Box(modifier = Modifier.fillMaxWidth()) {
                    // Блок одной заметки (Пункт 1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = if (isMenuOpen) 0.14f else 0.06f))
                            .border(
                                width = 1.dp,
                                color = if (isMenuOpen) textYellow else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    activeMenuNoteId = null
                                    editingNoteId = note.id
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    editingNoteId = null
                                    activeMenuNoteId = if (isMenuOpen) null else note.id
                                }
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Пункт 3: Автоматическая нумерация от 1 и далее
                        Text(
                            text = "${index + 1}.",
                            color = textYellow.copy(alpha = 0.7f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 10.dp)
                        )

                        // Текст заметки или поле редактирования
                        if (isEditing) {
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(Unit) {
                                focusRequester.requestFocus()
                            }

                            BasicTextField(
                                value = note.text,
                                onValueChange = { updatedText ->
                                    notes[index] = note.copy(text = updatedText)
                                    saveNotes()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester),
                                textStyle = TextStyle(
                                    color = textYellow,
                                    fontSize = 18.sp
                                ),
                                cursorBrush = SolidColor(textRed)
                            )
                        } else {
                            Text(
                                text = note.text.ifEmpty { "Нажмите, чтобы ввести текст..." },
                                color = if (note.text.isEmpty()) textYellow.copy(alpha = 0.4f) else textYellow,
                                fontSize = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Пункты 5 и 6: Всплывающее меню со значками при долгом нажатии
                    DropdownMenu(
                        expanded = isMenuOpen,
                        onDismissRequest = { activeMenuNoteId = null },
                        containerColor = Color(0xFF2B2B2B)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
// Действие 1: Вверх на место 1
                            if (index > 0) {
                                IconButton(onClick = {
                                    val movedItem = notes.removeAt(index)
                                    notes.add(0, movedItem)
                                    saveNotes()
                                    activeMenuNoteId = null
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(0)
                                    }
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Наверх",
                                        tint = textYellow
                                    )
                                }
                            }
// Действие 2: Копировать
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Note", note.text)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                                activeMenuNoteId = null
                            }) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Копировать",
                                    tint = textYellow
                                )
                            }
// Действие 3: Удалить
                            IconButton(onClick = {
                                notes.removeAt(index)
                                saveNotes()
                                activeMenuNoteId = null
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Удалить",
                                    tint = textRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}