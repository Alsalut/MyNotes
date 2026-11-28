package com.example.mynotes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val sharedPrefs = remember {
        context.getSharedPreferences("my_notes_storage", Context.MODE_PRIVATE)
    }

    // Загрузка заметок
    val notes = remember {
        mutableStateListOf<NoteItem>().apply {
            val jsonString = sharedPrefs.getString("notes_list_json", null)
            if (jsonString != null) {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val text = obj.getString("text")
                    if (text.isNotBlank()) { // Не загружаем пустые, если приложение закрылось аварийно
                        add(NoteItem(id = obj.getString("id"), text = text))
                    }
                }
            } else {
                val oldText = sharedPrefs.getString("saved_note", "") ?: ""
                if (oldText.isNotBlank()) {
                    oldText.lines()
                        .map { it.trim().replaceFirst(Regex("^\\d+[.)]\\s*"), "") }
                        .filter { it.isNotEmpty() }
                        .forEach { add(NoteItem(text = it)) }
                }
            }
        }
    }

    // Сохранение списка в память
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

    var activeMenuNoteId by remember { mutableStateOf<String?>(null) }
    var editingNoteId by remember { mutableStateOf<String?>(null) }

    // Улучшение №2 и №3: Завершение редактирования + автоочистка пустых заметок
    fun finishEditing() {
        val currentId = editingNoteId
        if (currentId != null) {
            val index = notes.indexOfFirst { it.id == currentId }
            if (index != -1 && notes[index].text.isBlank()) {
                notes.removeAt(index)
                saveNotes()
            }
            editingNoteId = null
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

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
        // Улучшение №1: Контейнер для всплывающего уведомления с кнопкой "Отменить"
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = Color(0xFF333333),
                    contentColor = Color.White,
                    actionColor = textYellow
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    finishEditing() // Очистим предыдущую пустую заметку, если она была
                    val newNote = NoteItem(text = "")
                    notes.add(newNote)
                    editingNoteId = newNote.id
                    activeMenuNoteId = null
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
                // Нажатие на пустое место экрана завершает ввод и прячет клавиатуру
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    finishEditing()
                    activeMenuNoteId = null
                }
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = notes,
                key = { _, item -> item.id }
            ) { index, note ->
                val isMenuOpen = activeMenuNoteId == note.id
                val isEditing = editingNoteId == note.id

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = if (isMenuOpen || isEditing) 0.14f else 0.06f))
                            .border(
                                width = 1.dp,
                                color = when {
                                    isMenuOpen -> textYellow
                                    isEditing -> textYellow.copy(alpha = 0.5f)
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (editingNoteId != note.id) {
                                        finishEditing()
                                    }
                                    activeMenuNoteId = null
                                    editingNoteId = note.id
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    finishEditing()
                                    activeMenuNoteId = if (isMenuOpen) null else note.id
                                }
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Номер заметки
                        Text(
                            text = "${index + 1}.",
                            color = textYellow.copy(alpha = 0.7f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 10.dp)
                        )

                        // Поле ввода или обычный текст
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
// Улучшение №3: Кнопка с галочкой для завершения ввода
                            IconButton(
                                onClick = { finishEditing() },
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Готово",
                                    tint = textYellow
                                )
                            }
                        } else {
                            Text(
                                text = note.text.ifEmpty { "Нажмите, чтобы ввести текст..." },
                                color = if (note.text.isEmpty()) textYellow.copy(alpha = 0.4f) else textYellow,
                                fontSize = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
// Всплывающее меню действий при долгом нажатии
                    DropdownMenu(
                        expanded = isMenuOpen,
                        onDismissRequest = { activeMenuNoteId = null },
                        containerColor = Color(0xFF2B2B2B)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
// 1. Вверх на место 1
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
// 2. Копировать
                            IconButton(onClick = {
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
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
// 3. Улучшение №4: Поделиться
                            IconButton(onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, note.text)
                                    type = "text/plain"
                                }
                                val shareIntent =
                                    Intent.createChooser(sendIntent, "Поделиться заметкой")
                                context.startActivity(shareIntent)
                                activeMenuNoteId = null
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Поделиться",
                                    tint = textYellow
                                )
                            }
// 4. Улучшение №1: Удалить с возможностью отменить
                            IconButton(onClick = {
                                val deletedNote = notes[index]
                                val deletedIndex = index
                                notes.removeAt(index)
                                saveNotes()
                                activeMenuNoteId = null
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Заметка удалена",
                                        actionLabel = "Отменить",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
// Возвращаем заметку на исходную позицию
                                        val safeIndex = deletedIndex.coerceIn(0, notes.size)
                                        notes.add(safeIndex, deletedNote)
                                        saveNotes()
                                    }
                                }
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