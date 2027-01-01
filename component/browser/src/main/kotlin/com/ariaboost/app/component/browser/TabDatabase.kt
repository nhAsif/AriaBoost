package com.ariaboost.app.component.browser

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "browser_tabs")
data class TabEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val title: String = "",
    @ColumnInfo(name = "order_index")
    val orderIndex: Int = 0,
    @ColumnInfo(name = "is_desktop_mode")
    val isDesktopMode: Boolean = false,
    @ColumnInfo(name = "is_muted")
    val isMuted: Boolean = false,
    @ColumnInfo(name = "history_state", typeAffinity = ColumnInfo.BLOB)
    val historyState: ByteArray? = null,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String? = null,
    @ColumnInfo(name = "load_time_ms")
    val loadTimeMs: Long? = null,
    @ColumnInfo(name = "last_active_at")
    val lastActiveAt: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TabEntity) return false
        return id == other.id &&
            url == other.url &&
            title == other.title &&
            orderIndex == other.orderIndex &&
            isDesktopMode == other.isDesktopMode &&
            isMuted == other.isMuted &&
            (historyState?.contentEquals(other.historyState) ?: (other.historyState == null)) &&
            thumbnailPath == other.thumbnailPath &&
            loadTimeMs == other.loadTimeMs &&
            lastActiveAt == other.lastActiveAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + url.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + orderIndex
        result = 31 * result + isDesktopMode.hashCode()
        result = 31 * result + isMuted.hashCode()
        result = 31 * result + (historyState?.contentHashCode() ?: 0)
        result = 31 * result + (thumbnailPath?.hashCode() ?: 0)
        result = 31 * result + (loadTimeMs?.hashCode() ?: 0)
        result = 31 * result + lastActiveAt.hashCode()
        return result
    }
}

@Entity(tableName = "url_to_app_mappings")
data class UrlToAppMappingEntity(
    @PrimaryKey
    val pattern: String,
    @ColumnInfo(name = "package_names_csv")
    val packageNamesCsv: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun packageList(): List<String> = packageNamesCsv
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}

@Dao
interface TabDao {
    @Query("SELECT * FROM browser_tabs ORDER BY order_index ASC")
    suspend fun getAllTabs(): List<TabEntity>

    @Query("SELECT * FROM browser_tabs ORDER BY order_index ASC")
    fun observeAllTabs(): Flow<List<TabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: TabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<TabEntity>)

    @Query("DELETE FROM browser_tabs WHERE id = :id")
    suspend fun deleteTab(id: String)

    @Query("DELETE FROM browser_tabs")
    suspend fun deleteAllTabs()

    @Query("UPDATE browser_tabs SET order_index = :orderIndex WHERE id = :id")
    suspend fun updateOrder(id: String, orderIndex: Int)
}

@Dao
interface UrlToAppMappingDao {
    @Query("SELECT * FROM url_to_app_mappings ORDER BY priority DESC, pattern ASC")
    suspend fun getAllMappings(): List<UrlToAppMappingEntity>

    @Query("SELECT * FROM url_to_app_mappings ORDER BY priority DESC, pattern ASC")
    fun observeAllMappings(): Flow<List<UrlToAppMappingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mapping: UrlToAppMappingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(mappings: List<UrlToAppMappingEntity>)

    @Query("DELETE FROM url_to_app_mappings WHERE pattern = :pattern")
    suspend fun delete(pattern: String)

    @Query("DELETE FROM url_to_app_mappings")
    suspend fun deleteAll()
}

@Database(
    entities = [
        TabEntity::class,
        UrlToAppMappingEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        ShortcutTileEntity::class,
        NewsHiddenEntity::class,
        SavedPageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun urlToAppMappingDao(): UrlToAppMappingDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun shortcutTileDao(): ShortcutTileDao
    abstract fun newsHiddenDao(): NewsHiddenDao
    abstract fun savedPageDao(): SavedPageDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_STATEMENTS.forEach { sql -> db.execSQL(sql) }
            }
        }

        val MIGRATION_1_2_STATEMENTS: List<String> = listOf(
            """
            CREATE TABLE IF NOT EXISTS `bookmarks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `is_folder` INTEGER NOT NULL,
                `parent_id` INTEGER NOT NULL,
                `sort_order` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS `index_bookmarks_parent_id` ON `bookmarks` (`parent_id`)",
            "CREATE INDEX IF NOT EXISTS `index_bookmarks_url` ON `bookmarks` (`url`)",
            """
            CREATE TABLE IF NOT EXISTS `browser_history` (
                `url` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `visited_at` INTEGER NOT NULL,
                `visit_count` INTEGER NOT NULL,
                PRIMARY KEY(`url`)
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS `index_browser_history_visited_at` ON `browser_history` (`visited_at`)",
            """
            CREATE TABLE IF NOT EXISTS `shortcut_tiles` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `target_url` TEXT NOT NULL,
                `icon_path` TEXT,
                `circle_crop` INTEGER NOT NULL,
                `sort_order` INTEGER NOT NULL,
                `is_internal_route` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS `news_hidden_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `kind` TEXT NOT NULL,
                `value` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL
            )
            """.trimIndent(),
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_news_hidden_items_kind_value` ON `news_hidden_items` (`kind`, `value`)",
            """
            CREATE TABLE IF NOT EXISTS `saved_pages` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `source_url` TEXT NOT NULL,
                `local_path` TEXT NOT NULL,
                `size_bytes` INTEGER NOT NULL,
                `mime_type` TEXT NOT NULL,
                `saved_at` INTEGER NOT NULL
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS `index_saved_pages_saved_at` ON `saved_pages` (`saved_at`)",
            "CREATE INDEX IF NOT EXISTS `index_saved_pages_source_url` ON `saved_pages` (`source_url`)",
        )

        @Volatile
        private var instance: BrowserDatabase? = null

        fun getInstance(context: Context): BrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "browser.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
