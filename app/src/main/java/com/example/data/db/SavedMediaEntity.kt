package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "saved_media",
    indices = [Index(value = ["originKey"], unique = false)]
)
data class SavedMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val savedUri: String,
    val originKey: String,
    val fileName: String,
    val mimeType: String,
    val mediaType: String,
    val source: String,
    val sizeBytes: Long,
    val savedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false
)
