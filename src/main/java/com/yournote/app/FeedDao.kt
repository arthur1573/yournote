package com.yournote.app

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedDao {
    @Query("SELECT * FROM feeds ORDER BY title")
    fun getAll(): Flow<List<Feed>>

    @Query("SELECT * FROM feeds")
    suspend fun getAllOnce(): List<Feed>

    @Query("SELECT * FROM feeds WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): Feed?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(feed: Feed): Long

    @Query("DELETE FROM feeds WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM feeds WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Delete
    suspend fun delete(feed: Feed)

    @Query("UPDATE feeds SET lastFetched=:ts WHERE id=:id")
    suspend fun touch(id: Long, ts: Long)

    // ── Article ledger: what each feed has already delivered ─────────

    /** Returns -1 when this feed already delivered the same article. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItem(item: FeedItem): Long

    @Query("UPDATE feed_items SET noteId = :noteId WHERE feedId = :feedId AND itemKey = :itemKey")
    suspend fun bindItemNote(feedId: Long, itemKey: String, noteId: Long)

    @Query("SELECT * FROM feed_items WHERE feedId = :feedId AND itemKey = :itemKey LIMIT 1")
    suspend fun findItem(feedId: Long, itemKey: String): FeedItem?

    @Query("SELECT COUNT(*) FROM feed_items WHERE feedId = :feedId")
    suspend fun itemCount(feedId: Long): Int

    @Query("DELETE FROM feed_items WHERE feedId = :feedId")
    suspend fun deleteItems(feedId: Long)

    @Query("DELETE FROM feed_items WHERE feedId = :feedId AND itemKey = :itemKey")
    suspend fun deleteItem(feedId: Long, itemKey: String)

    /** Detach a ledger row when its note is permanently deleted. */
    @Query("DELETE FROM feed_items WHERE noteId = :noteId")
    suspend fun deleteItemsForNote(noteId: Int)
}
