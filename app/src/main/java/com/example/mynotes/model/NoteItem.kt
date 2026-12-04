package com.example.mynotes.model

import java.util.UUID

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String
)