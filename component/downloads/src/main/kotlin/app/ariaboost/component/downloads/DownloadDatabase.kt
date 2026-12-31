package app.ariaboost.component.downloads

import android.content.Context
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
}

@Database(
    entities = [DownloadEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DownloadDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: DownloadDatabase? = null

        fun getDao(context: Context): DownloadDao = getInstance(context).downloadDao()

        fun getInstance(context: Context): DownloadDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DownloadDatabase::class.java,
                    "ariaboost.db",
                ).build().also { instance = it }
            }
        }
    }
}
