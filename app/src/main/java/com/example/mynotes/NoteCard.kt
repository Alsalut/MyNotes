package com.example.mynotes

// Внешний вид одного блока и его меню

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    index: Int,
    note: NoteItem,
    isMenuOpen: Boolean,
    isEditing: Boolean,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    textYellow: Color,
    textRed: Color,
    onCardClick: () -> Unit,
    onCardLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDismissMenu: () -> Unit,
    onTextChange: (String) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Color.White.copy(
                        alpha = when {
                            isDragging -> 0.22f
                            isMenuOpen || isEditing -> 0.14f
                            else -> 0.06f
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isDragging || isMenuOpen -> textYellow
                        isEditing -> textYellow.copy(alpha = 0.5f)
                        else -> Color.Transparent
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                // Обработка обычного клика
                .pointerInput(note.id) {
                    detectTapGestures(
                        onTap = { onCardClick() }
                    )
                }
                // Обработка долгого нажатия (открытие меню) + перетаскивания
                .pointerInput(note.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCardLongClick()
                            onDragStart()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.y)
                        },
                        onDragEnd = {
                            onDragEnd()
                        },
                        onDragCancel = {
                            onDragEnd()
                        }
                    )
                }
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Автоматический номер заметки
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

                var textFieldValue by remember {
                    mutableStateOf(
                        TextFieldValue(
                            text = note.text,
                            selection = TextRange(note.text.length)
                        )
                    )
                }

                LaunchedEffect(note.text) {
                    if (textFieldValue.text != note.text) {
                        textFieldValue = textFieldValue.copy(
                            text = note.text,
                            selection = TextRange(note.text.length)
                        )
                    }
                }

                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                    delay(150)
                    bringIntoViewRequester.bringIntoView()
                }

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValue = newValue
                        onTextChange(newValue.text)
                        coroutineScope.launch {
                            bringIntoViewRequester.bringIntoView()
                        }
                    },
                    onTextLayout = { layoutResult ->
                        val cursorRect = layoutResult.getCursorRect(textFieldValue.selection.end)
                        coroutineScope.launch {
                            bringIntoViewRequester.bringIntoView(cursorRect)
                        }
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

        // Всплывающее меню со значками
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = onDismissMenu,
            containerColor = Color(0xFF2B2B2B)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Две полоски (подсказка и активация перетаскивания)
                IconButton(
                    onClick = {
                        onDismissMenu()
                        onDragStart()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = "Переместить",
                        tint = textYellow
                    )
                }

                // 2. Копировать
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Копировать",
                        tint = textYellow
                    )
                }

                // 3. Поделиться
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Поделиться",
                        tint = textYellow
                    )
                }

                // 4. Удалить
                IconButton(onClick = onDelete) {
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