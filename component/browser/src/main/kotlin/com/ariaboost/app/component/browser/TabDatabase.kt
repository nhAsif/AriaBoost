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
    entities = [TabEntity::class, UrlToAppMappingEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun urlToAppMappingDao(): UrlToAppMappingDao

    companion object {
        @Volatile
        private var instance: BrowserDatabase? = null

        fun getInstance(context: Context): BrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "browser.db",
                ).build().also { instance = it }
            }
        }
    }
}
