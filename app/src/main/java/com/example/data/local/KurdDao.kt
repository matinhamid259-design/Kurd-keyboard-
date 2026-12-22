package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY pinned DESC, timestamp DESC LIMIT 50")
    fun observeAll(): Flow<List<ClipboardEntity>>

    @Query("SELECT * FROM clipboard_items ORDER BY pinned DESC, timestamp DESC LIMIT 50")
    suspend fun getAll(): List<ClipboardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ClipboardEntity)

    @Query("SELECT * FROM clipboard_items WHERE content = :content LIMIT 1")
    suspend fun findByContent(content: String): ClipboardEntity?

    @Query("UPDATE clipboard_items SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_items WHERE pinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_items")
    suspend fun clearAll()
}

@Dao
interface WordUsageDao {
    @Query(
        "SELECT * FROM word_usage WHERE languageId = :languageId AND word LIKE :prefix || '%' " +
            "ORDER BY count DESC, lastUsed DESC LIMIT 12"
    )
    suspend fun searchByPrefix(languageId: String, prefix: String): List<WordUsageEntity>

    @Query("SELECT * FROM word_usage WHERE languageId = :languageId AND word = :word LIMIT 1")
    suspend fun getWord(languageId: String, word: String): WordUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WordUsageEntity)

    @Query("DELETE FROM word_usage")
    suspend fun clearAll()
}
