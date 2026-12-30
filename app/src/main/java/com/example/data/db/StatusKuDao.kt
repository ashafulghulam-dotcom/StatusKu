package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusKuDao {
    @Query("SELECT * FROM saved_media ORDER BY savedAt DESC")
    fun observeSavedMedia(): Flow<List<SavedMediaEntity>>

    @Query("SELECT originKey FROM saved_media")
    fun observeSavedOriginKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedMedia(entity: SavedMediaEntity): Long

    @Query("SELECT * FROM saved_media")
    suspend fun getAllSavedMediaOnce(): List<SavedMediaEntity>

    @Query("UPDATE saved_media SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM saved_media WHERE id = :id")
    suspend fun deleteSavedMediaById(id: Long)

    @Query("DELETE FROM saved_media WHERE id IN (:ids)")
    suspend fun deleteSavedMediaByIds(ids: List<Long>)

    @Query("SELECT * FROM link_history ORDER BY createdAt DESC LIMIT 20")
    fun observeLinkHistory(): Flow<List<LinkHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinkHistory(entity: LinkHistoryEntity): Long

    @Query("DELETE FROM link_history WHERE id = :id")
    suspend fun deleteLinkHistoryById(id: Long)

    @Query("DELETE FROM link_history")
    suspend fun clearLinkHistory()
}
