package com.example.mynotes

// Главный экран и управление состоянием

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoteScreen()
        }
    }
}

@Composable
fun NoteScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    val storage = remember { NotesStorage(context) }
    val notes = remember {
        mutableStateListOf<NoteItem>().apply {
            addAll(storage.loadNotes())
        }
    }

    var activeMenuNoteId by remember { mutableStateOf<String?>(null) }
    var editingNoteId by remember { mutableStateOf<String?>(null) }

    // Состояния для перетаскивания заметок пальцем
    var draggedNoteId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    fun finishEditing() {
        val currentId = editingNoteId
        if (currentId != null) {
            val index = notes.indexOfFirst { it.id == currentId }
            if (index != -1 && notes[index].text.isBlank()) {
                notes.removeAt(index)
                storage.saveNotes(notes)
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
                    finishEditing()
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    finishEditing()
                    activeMenuNoteId = null
                }
                // Обработка перетаскивания после долгого нажатия
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            val hitItem =
                                listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    offset.y.toInt() in item.offset..(item.offset + item.size)
                                }
                            if (hitItem != null) {
                                finishEditing()
                                draggedNoteId = hitItem.key as? String
                                dragOffsetY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val currentId = draggedNoteId ?: return@detectDragGesturesAfterLongPress
                            dragOffsetY += dragAmount.y

                            // Если пользователь начал двигать палец — закрываем всплывающее меню
                            if (kotlin.math.abs(dragOffsetY) > 15f) {
                                activeMenuNoteId = null
                            }

                            val currentIndex = notes.indexOfFirst { it.id == currentId }
                            if (currentIndex == -1) return@detectDragGesturesAfterLongPress

                            val currentItemInfo = listState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == currentId }
                                ?: return@detectDragGesturesAfterLongPress

                            val currentCenter =
                                currentItemInfo.offset + currentItemInfo.size / 2f + dragOffsetY

                            // Проверяем, пересекли ли мы соседнюю заметку
                            val targetItemInfo =
                                listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    item.key != currentId && currentCenter.toInt() in item.offset..(item.offset + item.size)
                                }

                            if (targetItemInfo != null) {
                                val targetIndex = targetItemInfo.index
                                if (targetIndex in notes.indices && targetIndex != currentIndex) {
                                    val movedItem = notes.removeAt(currentIndex)
                                    notes.add(targetIndex, movedItem)
                                    // Компенсируем смещение, чтобы карточка оставалась строго под пальцем
                                    dragOffsetY += (currentItemInfo.offset - targetItemInfo.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggedNoteId != null) {
                                storage.saveNotes(notes)
                            }
                            draggedNoteId = null
                            dragOffsetY = 0f
                        },
                        onDragCancel = {
                            draggedNoteId = null
                            dragOffsetY = 0f
                        }
                    )
                }
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = notes,
                key = { _, item -> item.id }
            ) { index, note ->
                val isDragging = draggedNoteId == note.id

                NoteCard(
                    index = index,
                    note = note,
                    isMenuOpen = activeMenuNoteId == note.id,
                    isEditing = editingNoteId == note.id,
                    isDragging = isDragging,
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.03f else 1f
                            scaleY = if (isDragging) 1.03f else 1f
                        },
                    textYellow = textYellow,
                    textRed = textRed,
                    onCardClick = {
                        if (editingNoteId != note.id) {
                            finishEditing()
                        }
                        activeMenuNoteId = null
                        editingNoteId = note.id
                    },
                    onCardLongClick = {
                        finishEditing()
                        activeMenuNoteId = if (activeMenuNoteId == note.id) null else note.id
                    },
                    onDismissMenu = { activeMenuNoteId = null },
                    onTextChange = { updatedText ->
                        notes[index] = note.copy(text = updatedText)
                        storage.saveNotes(notes)
                    },
                    onCopy = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Note", note.text)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                        activeMenuNoteId = null
                    },
                    onShare = {
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, note.text)
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, "Поделиться заметкой")
                        context.startActivity(shareIntent)
                        activeMenuNoteId = null
                    },
                    onDelete = {
                        val deletedNote = notes[index]
                        val deletedIndex = index
                        notes.removeAt(index)
                        storage.saveNotes(notes)
                        activeMenuNoteId = null
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "Заметка удалена",
                                actionLabel = "Отменить",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                val safeIndex = deletedIndex.coerceIn(0, notes.size)
                                notes.add(safeIndex, deletedNote)
                                storage.saveNotes(notes)
                            }
                        }
                    }
                )
            }
        }
    }
}