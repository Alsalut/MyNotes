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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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

    // Состояния для точного перетаскивания заметок
    var draggedNoteId by remember { mutableStateOf<String?>(null) }
    var initialDraggedItemOffset by remember { mutableFloatStateOf(0f) }
    var totalDragDeltaY by remember { mutableFloatStateOf(0f) }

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

    // Проверка и перестановка соседних заметок без дребезга и срыва на 1-м месте
    fun checkAndSwapItems() {
        val currentId = draggedNoteId ?: return
        val currentIndex = notes.indexOfFirst { it.id == currentId }
        if (currentIndex == -1) return

        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val currentItemInfo = visibleItems.firstOrNull { it.key == currentId } ?: return

        val visualTop = initialDraggedItemOffset + totalDragDeltaY
        val visualCenter = visualTop + currentItemInfo.size / 2f

        // 1. Проверяем движение ВНИЗ (сосед снизу)
        val nextItemInfo = visibleItems.firstOrNull { it.index == currentIndex + 1 }
        if (nextItemInfo != null) {
            val nextCenter = nextItemInfo.offset + nextItemInfo.size / 2f
            if (visualCenter > nextCenter) {
                val movedItem = notes.removeAt(currentIndex)
                notes.add(currentIndex + 1, movedItem)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                // Если уходим с самого первого места — удерживаем список от скачка
                if (currentIndex == 0) {
                    coroutineScope.launch {
                        listState.scrollToItem(0, 0)
                    }
                }
                return
            }
        }

        // 2. Проверяем движение ВВЕРХ (сосед сверху)
        val prevItemInfo = visibleItems.firstOrNull { it.index == currentIndex - 1 }
        if (prevItemInfo != null) {
            val prevCenter = prevItemInfo.offset + prevItemInfo.size / 2f
            if (visualCenter < prevCenter) {
                val movedItem = notes.removeAt(currentIndex)
                notes.add(currentIndex - 1, movedItem)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                // Если встали на самое первое место — фиксируем список на начале, чтобы он не уезжал вниз
                if (currentIndex - 1 == 0) {
                    coroutineScope.launch {
                        listState.scrollToItem(0, 0)
                    }
                }
                return
            }
        }
    }

    // Автопрокрутка списка у краев экрана без потери контакта с карточкой
    LaunchedEffect(draggedNoteId) {
        val currentId = draggedNoteId ?: return@LaunchedEffect
        while (isActive) {
            val currentItemInfo = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == currentId }

            if (currentItemInfo != null) {
                val viewportTop = listState.layoutInfo.viewportStartOffset
                val viewportBottom = listState.layoutInfo.viewportEndOffset
                val edgeThreshold = 160f

                val visualTop = initialDraggedItemOffset + totalDragDeltaY
                val visualBottom = visualTop + currentItemInfo.size

                val scrollDelta = when {
                    visualTop < viewportTop + edgeThreshold -> {
                        val intensity =
                            ((viewportTop + edgeThreshold - visualTop) / edgeThreshold).coerceIn(
                                0f,
                                1f
                            )
                        -24f * intensity
                    }

                    visualBottom > viewportBottom - edgeThreshold -> {
                        val intensity =
                            ((visualBottom - (viewportBottom - edgeThreshold)) / edgeThreshold).coerceIn(
                                0f,
                                1f
                            )
                        24f * intensity
                    }

                    else -> 0f
                }

                if (scrollDelta != 0f) {
                    val consumed = listState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        checkAndSwapItems()
                    }
                }
            }
            delay(16)
        }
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
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = notes,
                key = { _, item -> item.id }
            ) { index, note ->
                val isDragging = draggedNoteId == note.id

                val currentItemOffset = if (isDragging) {
                    listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == note.id }
                        ?.offset?.toFloat() ?: initialDraggedItemOffset
                } else {
                    0f
                }

                val exactTranslationY = if (isDragging) {
                    (initialDraggedItemOffset + totalDragDeltaY) - currentItemOffset
                } else {
                    0f
                }

                // Применяем анимацию только к карточкам, которые не удерживаются пальцем
                val itemModifier = if (isDragging) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        placementSpec = tween(durationMillis = 220)
                    )
                }

                NoteCard(
                    index = index,
                    note = note,
                    isMenuOpen = activeMenuNoteId == note.id,
                    isEditing = editingNoteId == note.id,
                    isDragging = isDragging,
                    modifier = itemModifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = exactTranslationY
                            scaleX = if (isDragging) 1.03f else 1f
                            scaleY = if (isDragging) 1.03f else 1f
                        },
                    textYellow = textYellow,
                    textRed = textRed,
                    // ... остальные параметры без изменений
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
                    onDragStart = {
                        finishEditing()
                        val itemInfo = listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.key == note.id }
                        initialDraggedItemOffset = itemInfo?.offset?.toFloat() ?: 0f
                        totalDragDeltaY = 0f
                        draggedNoteId = note.id
                    },
                    onDrag = { deltaY ->
                        totalDragDeltaY += deltaY
                        if (kotlin.math.abs(totalDragDeltaY) > 15f) {
                            activeMenuNoteId = null
                        }
                        checkAndSwapItems()
                    },
                    onDragEnd = {
                        if (draggedNoteId != null) {
                            storage.saveNotes(notes)
                        }
                        draggedNoteId = null
                        totalDragDeltaY = 0f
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