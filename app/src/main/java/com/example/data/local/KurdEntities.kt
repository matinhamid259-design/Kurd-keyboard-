package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clipboard_items",
    indices = [Index(value = ["content"], unique = true)]
)
data class ClipboardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val pinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "word_usage",
    primaryKeys = ["languageId", "word"]
)
data class WordUsageEntity(
    val languageId: String,
    val word: String,
    val count: Int = 1,
    val lastUsed: Long = System.currentTimeMillis()
)
