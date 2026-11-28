package com.example.mynotes

// Внешний вид одного блока и его меню

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    index: Int,
    note: NoteItem,
    isMenuOpen: Boolean,
    isEditing: Boolean,
    textYellow: Color,
    textRed: Color,
    onCardClick: () -> Unit,
    onCardLongClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onTextChange: (String) -> Unit,
    onFinishEditing: () -> Unit,
    onMoveToTop: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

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
                    onClick = onCardClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCardLongClick()
                    }
                )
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
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }

                BasicTextField(
                    value = note.text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(
                        color = textYellow,
                        fontSize = 18.sp
                    ),
                    cursorBrush = SolidColor(textRed)
                )

                // Кнопка завершения ввода (Галочка)
                IconButton(
                    onClick = onFinishEditing,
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
                // 1. Вверх на место 1
                if (index > 0) {
                    IconButton(onClick = onMoveToTop) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Наверх",
                            tint = textYellow
                        )
                    }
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