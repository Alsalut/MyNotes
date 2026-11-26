package com.example.mynotes

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit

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
    val sharedPrefs = remember {
        context.getSharedPreferences("my_notes_storage", Context.MODE_PRIVATE)
    }

    var textFieldValue by remember {
        val saved = sharedPrefs.getString("saved_note", "") ?: ""
        mutableStateOf(TextFieldValue(text = saved))
    }

    val scrollState = rememberScrollState()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    // Контроллеры фокуса и клавиатуры
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(imeBottom, textFieldValue.selection) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        val cursorOffset = textFieldValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
        val cursorRect = layout.getCursorRect(cursorOffset)
        val paddedRect = Rect(
            left = cursorRect.left,
            top = cursorRect.top,
            right = cursorRect.right,
            bottom = cursorRect.bottom + 40f
        )
        bringIntoViewRequester.bringIntoView(paddedRect)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // цвет фона
            .background(Color.Black)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(scrollState)
            // Нажатие в любую пустую область экрана передает фокус в поле и открывает клавиатуру
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null // Убираем серую вспышку при нажатии на черный фон
            ) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
            .padding(16.dp)
    ) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                textFieldValue = newValue
                sharedPrefs.edit { putString("saved_note", newValue.text) }
            },
            onTextLayout = { result ->
                textLayoutResult = result
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .bringIntoViewRequester(bringIntoViewRequester),
            textStyle = TextStyle(
                // цвет текста
                color = colorResource(id = R.color.text_red),
                fontSize = 18.sp
            ),
            cursorBrush = SolidColor(colorResource(id = R.color.text_red))
        )
    }
}