package com.ariaboost.app.component.browser

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE parent_id = :parentId ORDER BY sort_order ASC, id ASC")
    fun observeChildren(parentId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE parent_id = :parentId ORDER BY sort_order ASC, id ASC")
    suspend fun getChildren(parentId: Long): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE is_folder = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllFolders(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookmarkEntity?

    @Query("SELECT * FROM bookmarks WHERE is_folder = 0 AND url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Query(
        "SELECT * FROM bookmarks WHERE is_folder = 0 AND (title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%') " +
            "ORDER BY sort_order ASC, id ASC LIMIT :limit",
    )
    suspend fun search(query: String, limit: Int = 50): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookmarks: List<BookmarkEntity>): List<Long>

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET parent_id = :newParentId, updated_at = :updatedAt WHERE id IN (:ids)")
    suspend fun moveToFolder(ids: List<Long>, newParentId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE bookmarks SET sort_order = :sortOrder, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE bookmarks SET url = :newUrl, title = :newTitle, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateBookmarkDetails(id: Long, newTitle: String, newUrl: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bookmarks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun count(): Int
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM browser_history ORDER BY visited_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browser_history ORDER BY visited_at DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 200): List<HistoryEntity>

    @Query("SELECT * FROM browser_history ORDER BY visited_at ASC LIMIT :limit")
    suspend fun getOldest(limit: Int = 200): List<HistoryEntity>

    @Query("SELECT * FROM browser_history ORDER BY title COLLATE NOCASE ASC, visited_at DESC LIMIT :limit")
    suspend fun getByTitleAsc(limit: Int = 200): List<HistoryEntity>

    @Query("SELECT * FROM browser_history ORDER BY title COLLATE NOCASE DESC, visited_at DESC LIMIT :limit")
    suspend fun getByTitleDesc(limit: Int = 200): List<HistoryEntity>

    @Query(
        "SELECT * FROM browser_history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' " +
            "ORDER BY visited_at DESC LIMIT :limit",
    )
    suspend fun search(query: String, limit: Int = 100): List<HistoryEntity>

    @Query("SELECT * FROM browser_history WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HistoryEntity)

    @Query("DELETE FROM browser_history WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM browser_history WHERE url IN (:urls)")
    suspend fun deleteByUrls(urls: List<String>)

    @Query("DELETE FROM browser_history WHERE visited_at >= :sinceMs")
    suspend fun deleteSince(sinceMs: Long): Int

    @Query("DELETE FROM browser_history")
    suspend fun deleteAll()
}

@Dao
interface ShortcutTileDao {
    @Query("SELECT * FROM shortcut_tiles ORDER BY sort_order ASC, created_at ASC")
    fun observeAll(): Flow<List<ShortcutTileEntity>>

    @Query("SELECT * FROM shortcut_tiles ORDER BY sort_order ASC, created_at ASC")
    suspend fun getAll(): List<ShortcutTileEntity>

    @Query("SELECT COUNT(*) FROM shortcut_tiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tile: ShortcutTileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tiles: List<ShortcutTileEntity>)

    @Query("UPDATE shortcut_tiles SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM shortcut_tiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shortcut_tiles WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM shortcut_tiles")
    suspend fun deleteAll()
}

@Dao
interface NewsHiddenDao {
    @Query("SELECT * FROM news_hidden_items ORDER BY created_at DESC")
    fun observeAll(): Flow<List<NewsHiddenEntity>>

    @Query("SELECT * FROM news_hidden_items ORDER BY created_at DESC")
    suspend fun getAll(): List<NewsHiddenEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: NewsHiddenEntity): Long

    @Query("DELETE FROM news_hidden_items WHERE kind = :kind AND value = :value")
    suspend fun delete(kind: String, value: String)

    @Query("DELETE FROM news_hidden_items")
    suspend fun deleteAll()
}

@Dao
interface SavedPageDao {
    @Query("SELECT * FROM saved_pages ORDER BY saved_at DESC")
    fun observeAll(): Flow<List<SavedPageEntity>>

    @Query("SELECT * FROM saved_pages ORDER BY saved_at DESC")
    suspend fun getAll(): List<SavedPageEntity>

    @Query(
        "SELECT * FROM saved_pages WHERE title LIKE '%' || :query || '%' OR source_url LIKE '%' || :query || '%' " +
            "ORDER BY saved_at DESC",
    )
    suspend fun search(query: String): List<SavedPageEntity>

    @Query("SELECT * FROM saved_pages WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedPageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: SavedPageEntity): Long

    @Query("UPDATE saved_pages SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("DELETE FROM saved_pages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_pages WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM saved_pages")
    suspend fun deleteAll()
}
