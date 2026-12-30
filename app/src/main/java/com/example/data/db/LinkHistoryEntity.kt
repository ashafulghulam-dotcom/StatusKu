package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "link_history")
data class LinkHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val platform: String,
    val mediaType: String,
    val succeeded: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)
