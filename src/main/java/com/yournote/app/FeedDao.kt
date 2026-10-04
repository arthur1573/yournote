package com.yournote.app

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedDao {
    @Query("SELECT * FROM feeds ORDER BY title")
    fun getAll(): Flow<List<Feed>>

    @Query("SELECT * FROM feeds")
    suspend fun getAllOnce(): List<Feed>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(feed: Feed): Long

    @Delete
    suspend fun delete(feed: Feed)

    @Query("UPDATE feeds SET lastFetched=:ts WHERE id=:id")
    suspend fun touch(id: Long, ts: Long)
}
