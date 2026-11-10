package com.yournote.app

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One article already pulled in from a feed.
 *
 * Refresh used to re-insert every article it saw, so every refresh doubled the
 * notes. The (feedId, itemKey) pair is unique, which turns "have I already
 * imported this?" into a single insert that reports a conflict instead of
 * writing a second copy of the same article.
 */
@Entity(
    tableName = "feed_items",
    indices = [Index(value = ["feedId", "itemKey"], unique = true)]
)
data class FeedItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedId: Long,
    /** Article link when the feed provides one, otherwise title + summary hash. */
    val itemKey: String,
    /** Note created for this article, so a feed can be removed later on. */
    val noteId: Long = 0,
    val addedAt: Long = 0
)
