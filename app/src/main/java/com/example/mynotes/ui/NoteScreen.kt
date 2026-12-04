package com.example.mynotes.ui

// чистый UI + автосохранение при сворачивании
// добавлен переключатель режимов в шапку и автоматическое сворачивание при клике мимо

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mynotes.ui.components.NoteCard
import com.example.mynotes.ui.theme.CardOverlayActive
import com.example.mynotes.ui.theme.SurfaceSnackbar
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun NoteScreen(
    viewModel: NotesViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.saveOnBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var draggedNoteId by remember { mutableStateOf<String?>(null) }
    var initialDraggedItemOffset by remember { mutableFloatStateOf(0f) }
    var totalDragDeltaY by remember { mutableFloatStateOf(0f) }

    fun closeKeyboardAndCollapse() {
        viewModel.finishEditing()
        viewModel.collapseAll()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun checkAndSwapItems() {
        val currentId = draggedNoteId ?: return
        val currentIndex = viewModel.notes.indexOfFirst { it.id == currentId }
        if (currentIndex == -1) return

        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val currentItemInfo = visibleItems.firstOrNull { it.key == currentId } ?: return

        val visualTop = initialDraggedItemOffset + totalDragDeltaY
        val visualCenter = visualTop + currentItemInfo.size / 2f

        val nextItemInfo = visibleItems.firstOrNull { it.index == currentIndex + 1 }
        if (nextItemInfo != null) {
            val nextCenter = nextItemInfo.offset + nextItemInfo.size / 2f
            if (visualCenter > nextCenter) {
                viewModel.moveNote(currentIndex, currentIndex + 1)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (currentIndex == 0) {
                    coroutineScope.launch { listState.scrollToItem(0, 0) }
                }
                return
            }
        }

        val prevItemInfo = visibleItems.firstOrNull { it.index == currentIndex - 1 }
        if (prevItemInfo != null) {
            val prevCenter = prevItemInfo.offset + prevItemInfo.size / 2f
            if (visualCenter < prevCenter) {
                viewModel.moveNote(currentIndex, currentIndex - 1)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (currentIndex - 1 == 0) {
                    coroutineScope.launch { listState.scrollToItem(0, 0) }
                }
                return
            }
        }
    }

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
            delay(16.milliseconds)
        }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .systemBarsPadding()
            .imePadding(),
        containerColor = bgColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Заметки",
                    color = primaryColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                // Переключатель сценария запуска в одно нажатие
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CardOverlayActive)
                        .border(1.dp, primaryColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .clickable {
                            viewModel.toggleLaunchMode()
                            val msg = if (viewModel.isQuickNoteMode) {
                                "Старт: Быстрая заметка"
                            } else {
                                "Старт: Быстрый просмотр"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (viewModel.isQuickNoteMode) "✎ Быстрая заметка" else "☰ Быстрый просмотр",
                        color = primaryColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceSnackbar,
                    contentColor = Color.White,
                    actionColor = primaryColor
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val targetIndex = viewModel.addNewNote()
                    coroutineScope.launch {
                        listState.animateScrollToItem(targetIndex)
                    }
                },
                containerColor = primaryColor,
                contentColor = MaterialTheme.colorScheme.onPrimary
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
                    closeKeyboardAndCollapse()
                    viewModel.dismissMenu()
                }
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = viewModel.notes,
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
                val itemModifier = if (isDragging) {
                    Modifier
                } else {
                    Modifier.animateItem(placementSpec = tween(durationMillis = 220))
                }
                NoteCard(
                    index = index,
                    note = note,
                    isMenuOpen = viewModel.activeMenuNoteId == note.id,
                    isEditing = viewModel.editingNoteId == note.id,
                    isExpanded = viewModel.expandedNoteId == note.id,
                    isDragging = isDragging,
                    modifier = itemModifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = exactTranslationY
                            scaleX = if (isDragging) 1.03f else 1f
                            scaleY = if (isDragging) 1.03f else 1f
                        },
                    onCardClick = { isOverflowing ->
                        viewModel.handleCardClick(note.id, isOverflowing)
                    },
                    onCardLongClick = { viewModel.toggleMenu(note.id) },
                    onDragStart = {
                        closeKeyboardAndCollapse()
                        val itemInfo = listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.key == note.id }
                        initialDraggedItemOffset = itemInfo?.offset?.toFloat() ?: 0f
                        totalDragDeltaY = 0f
                        draggedNoteId = note.id
                    },
                    onDrag = { deltaY ->
                        totalDragDeltaY += deltaY
                        if (abs(totalDragDeltaY) > 15f) {
                            viewModel.dismissMenu()
                        }
                        checkAndSwapItems()
                    },
                    onDragEnd = {
                        if (draggedNoteId != null) {
                            viewModel.saveOrder()
                        }
                        draggedNoteId = null
                        totalDragDeltaY = 0f
                    },
                    onDismissMenu = { viewModel.dismissMenu() },
                    onTextChange = { updatedText ->
                        viewModel.updateNoteText(index, updatedText)
                    },
                    onCopy = {
                        coroutineScope.launch {
                            clipboard.setClipEntry(
                                ClipData.newPlainText("Note", note.text).toClipEntry()
                            )
                        }
                        Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                        viewModel.dismissMenu()
                    },
                    onShare = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, note.text)
                            type = "text/plain"
                        }
                        context.startActivity(
                            Intent.createChooser(
                                sendIntent,
                                "Поделиться заметкой"
                            )
                        )
                        viewModel.dismissMenu()
                    },
                    onDelete = {
                        val deleted = viewModel.deleteNote(index) ?: return@NoteCard
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "Заметка удалена",
                                actionLabel = "Отменить",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreNote(deleted.first, deleted.second)
                            }
                        }
                    }
                )
            }
        }
    }
}