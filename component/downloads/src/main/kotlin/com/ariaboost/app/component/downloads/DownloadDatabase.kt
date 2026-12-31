package com.ariaboost.app.component.downloads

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
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val aria2Gid: String?,
    val url: String,
    val mirrorsJson: String,
    val fileName: String,
    val saveDir: String,
    val safTreeUri: String?,
    val stagingDir: String?,
    val category: String,
    val kind: String,
    val status: String,
    val totalBytes: Long,
    val completedBytes: Long,
    val uploadedBytes: Long,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val connections: Int,
    val activeConnections: Int,
    val seeders: Int,
    val maxSpeedBytesPerSec: Long,
    val queueOrder: Int,
    val errorCode: String?,
    val errorMessage: String?,
    val encryptedAuthJson: String,
    val infoHash: String?,
    val seedRatio: Double,
    val seedTimeMinutes: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    @ColumnInfo(defaultValue = "''") val referer: String = "",
    @ColumnInfo(defaultValue = "'DEFAULT'") val userAgentPreset: String = "DEFAULT",
    @ColumnInfo(defaultValue = "1") val retryEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "999999") val retryCount: Int = 999999,
    @ColumnInfo(defaultValue = "0") val useProxy: Boolean = false,
    @ColumnInfo(defaultValue = "0") val wifiOnly: Boolean = false,
    @ColumnInfo(defaultValue = "0") val hiddenFile: Boolean = false,
    @ColumnInfo(defaultValue = "0") val disableFileMove: Boolean = false,
    @ColumnInfo(defaultValue = "0") val useSystemDownloader: Boolean = false,
    @ColumnInfo(defaultValue = "1") val advanceMethod: Boolean = true,
    @ColumnInfo(defaultValue = "0") val sequential: Boolean = false,
    @ColumnInfo(defaultValue = "0") val firstLastPieces: Boolean = false,
    @ColumnInfo(defaultValue = "0") val uploadLimitBytesPerSec: Long = 0L,
    @ColumnInfo(defaultValue = "NULL") val decryptionKeyBase64: String? = null,
    @ColumnInfo(defaultValue = "NULL") val decryptionIvBase64: String? = null,
    @ColumnInfo(defaultValue = "0") val usePageTitle: Boolean = false,
    @ColumnInfo(defaultValue = "'ARIA2'") val engineType: String = "ARIA2",
    @ColumnInfo(defaultValue = "NULL") val systemDownloadId: Long? = null,
    @ColumnInfo(defaultValue = "0") val averageSpeed: Long = 0L,
    @ColumnInfo(defaultValue = "0") val totalActiveTimeMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val customOrder: Int = 0,
    @ColumnInfo(defaultValue = "0") val isScheduled: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val scheduleId: String? = null,
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    suspend fun getAll(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE aria2Gid = :gid LIMIT 1")
    suspend fun getByGid(gid: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE systemDownloadId = :systemId LIMIT 1")
    suspend fun getBySystemDownloadId(systemId: Long): DownloadEntity?

    @Query("SELECT COALESCE(MAX(queueOrder), 0) FROM downloads")
    suspend fun maxQueueOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DownloadEntity>)

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("UPDATE downloads SET customOrder = :order WHERE id = :id")
    suspend fun updateCustomOrder(id: String, order: Int)

    @Query("UPDATE downloads SET status = :status, downloadSpeed = 0, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun updateStatusBatch(ids: List<String>, status: String, updatedAt: Long)

    @Query("DELETE FROM downloads WHERE status = 'COMPLETE'")
    suspend fun deleteAllComplete()

    @Query("DELETE FROM downloads WHERE createdAt < :cutoffMs AND (:onlyFinished = 0 OR status = 'COMPLETE')")
    suspend fun deleteOlderThan(cutoffMs: Long, onlyFinished: Boolean): Int

    @Query("UPDATE downloads SET isScheduled = :scheduled, scheduleId = :scheduleId, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun updateScheduledBatch(ids: List<String>, scheduled: Boolean, scheduleId: String?, updatedAt: Long)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}

@Database(
    entities = [
        DownloadEntity::class,
        DomainPartLimitEntity::class,
        WebsiteDownloadLimitEntity::class,
        SavedHttpCredentialEntity::class,
        ScheduleConfigEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class DownloadDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun domainPartLimitDao(): DomainPartLimitDao
    abstract fun websiteDownloadLimitDao(): WebsiteDownloadLimitDao
    abstract fun savedHttpCredentialDao(): SavedHttpCredentialDao
    abstract fun scheduleConfigDao(): ScheduleConfigDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN referer TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN userAgentPreset TEXT NOT NULL DEFAULT 'DEFAULT'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN retryEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 999999")
                db.execSQL("ALTER TABLE downloads ADD COLUMN useProxy INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN wifiOnly INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN hiddenFile INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN disableFileMove INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN useSystemDownloader INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN advanceMethod INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE downloads ADD COLUMN sequential INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN firstLastPieces INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN uploadLimitBytesPerSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN decryptionKeyBase64 TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE downloads ADD COLUMN decryptionIvBase64 TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE downloads ADD COLUMN usePageTitle INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN engineType TEXT NOT NULL DEFAULT 'ARIA2'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN systemDownloadId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE downloads ADD COLUMN averageSpeed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN totalActiveTimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN customOrder INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `domain_part_limits` (
                        `domain` TEXT NOT NULL,
                        `maxParts` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`domain`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `website_download_limits` (
                        `domain` TEXT NOT NULL,
                        `maxConcurrent` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`domain`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_http_credentials` (
                        `id` TEXT NOT NULL,
                        `hostPattern` TEXT NOT NULL,
                        `includeSubdomains` INTEGER NOT NULL,
                        `username` TEXT NOT NULL,
                        `encryptedPassword` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN isScheduled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN scheduleId TEXT DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_configs` (
                        `id` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `startHour` INTEGER NOT NULL,
                        `startMinute` INTEGER NOT NULL,
                        `stopEnabled` INTEGER NOT NULL,
                        `stopHour` INTEGER NOT NULL,
                        `stopMinute` INTEGER NOT NULL,
                        `recurrenceType` TEXT NOT NULL,
                        `interval` INTEGER NOT NULL,
                        `daysOfWeekCsv` TEXT NOT NULL,
                        `monthlyDay` INTEGER NOT NULL,
                        `monthlyNthWeek` INTEGER NOT NULL,
                        `monthlyWeekday` INTEGER NOT NULL,
                        `endType` TEXT NOT NULL,
                        `endMaxEvents` INTEGER NOT NULL,
                        `endUntilEpochMs` INTEGER DEFAULT NULL,
                        `eventsFired` INTEGER NOT NULL,
                        `useAlarmClock` INTEGER NOT NULL,
                        `wifiOnly` INTEGER NOT NULL,
                        `switchWifiOnBeforeStart` INTEGER NOT NULL,
                        `switchWifiOffAfterStop` INTEGER NOT NULL,
                        `customRetryCount` INTEGER NOT NULL,
                        `silentMode` INTEGER NOT NULL,
                        `enableVibration` INTEGER NOT NULL,
                        `enableSound` INTEGER NOT NULL,
                        `ringtoneUri` TEXT NOT NULL,
                        `speedLimitKbps` INTEGER NOT NULL,
                        `lastTriggerEpochMs` INTEGER DEFAULT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: DownloadDatabase? = null

        fun getDao(context: Context): DownloadDao = getInstance(context).downloadDao()
        fun getDomainPartLimitDao(context: Context): DomainPartLimitDao = getInstance(context).domainPartLimitDao()
        fun getWebsiteDownloadLimitDao(context: Context): WebsiteDownloadLimitDao = getInstance(context).websiteDownloadLimitDao()
        fun getSavedHttpCredentialDao(context: Context): SavedHttpCredentialDao = getInstance(context).savedHttpCredentialDao()
        fun getScheduleConfigDao(context: Context): ScheduleConfigDao = getInstance(context).scheduleConfigDao()

        fun getInstance(context: Context): DownloadDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DownloadDatabase::class.java,
                    "ariaboost.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
