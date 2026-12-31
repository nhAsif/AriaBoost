package com.ariaboost.app.component.downloads

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "domain_part_limits")
data class DomainPartLimitEntity(
    @PrimaryKey val domain: String,
    val maxParts: Int,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "website_download_limits")
data class WebsiteDownloadLimitEntity(
    @PrimaryKey val domain: String,
    val maxConcurrent: Int,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_http_credentials")
data class SavedHttpCredentialEntity(
    @PrimaryKey val id: String,
    val hostPattern: String,
    val includeSubdomains: Boolean,
    val username: String,
    val encryptedPassword: String,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun decryptedPassword(): String = CredentialVault.decrypt(encryptedPassword)

    companion object {
        fun create(
            id: String,
            hostPattern: String,
            includeSubdomains: Boolean,
            username: String,
            plainPassword: String,
            updatedAt: Long = System.currentTimeMillis(),
        ): SavedHttpCredentialEntity = SavedHttpCredentialEntity(
            id = id,
            hostPattern = hostPattern.trim().lowercase(java.util.Locale.US),
            includeSubdomains = includeSubdomains,
            username = username.trim(),
            encryptedPassword = CredentialVault.encrypt(plainPassword),
            updatedAt = updatedAt,
        )
    }
}

@Dao
interface DomainPartLimitDao {
    @Query("SELECT * FROM domain_part_limits ORDER BY domain ASC")
    fun observeAll(): Flow<List<DomainPartLimitEntity>>

    @Query("SELECT * FROM domain_part_limits ORDER BY domain ASC")
    suspend fun getAll(): List<DomainPartLimitEntity>

    @Query("SELECT * FROM domain_part_limits WHERE domain LIKE '%' || :query || '%' ORDER BY domain ASC")
    fun search(query: String): Flow<List<DomainPartLimitEntity>>

    @Query("SELECT * FROM domain_part_limits WHERE domain = :domain LIMIT 1")
    suspend fun getByDomain(domain: String): DomainPartLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DomainPartLimitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DomainPartLimitEntity>)

    @Query("DELETE FROM domain_part_limits WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("DELETE FROM domain_part_limits")
    suspend fun deleteAll()
}

@Dao
interface WebsiteDownloadLimitDao {
    @Query("SELECT * FROM website_download_limits ORDER BY domain ASC")
    fun observeAll(): Flow<List<WebsiteDownloadLimitEntity>>

    @Query("SELECT * FROM website_download_limits ORDER BY domain ASC")
    suspend fun getAll(): List<WebsiteDownloadLimitEntity>

    @Query("SELECT * FROM website_download_limits WHERE domain LIKE '%' || :query || '%' ORDER BY domain ASC")
    fun search(query: String): Flow<List<WebsiteDownloadLimitEntity>>

    @Query("SELECT * FROM website_download_limits WHERE domain = :domain LIMIT 1")
    suspend fun getByDomain(domain: String): WebsiteDownloadLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WebsiteDownloadLimitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WebsiteDownloadLimitEntity>)

    @Query("DELETE FROM website_download_limits WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)

    @Query("DELETE FROM website_download_limits")
    suspend fun deleteAll()
}

@Dao
interface SavedHttpCredentialDao {
    @Query("SELECT * FROM saved_http_credentials ORDER BY hostPattern ASC")
    fun observeAll(): Flow<List<SavedHttpCredentialEntity>>

    @Query("SELECT * FROM saved_http_credentials ORDER BY hostPattern ASC")
    suspend fun getAll(): List<SavedHttpCredentialEntity>

    @Query(
        "SELECT * FROM saved_http_credentials " +
            "WHERE hostPattern LIKE '%' || :query || '%' OR username LIKE '%' || :query || '%' " +
            "ORDER BY hostPattern ASC",
    )
    fun search(query: String): Flow<List<SavedHttpCredentialEntity>>

    @Query("SELECT * FROM saved_http_credentials WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedHttpCredentialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedHttpCredentialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SavedHttpCredentialEntity>)

    @Query("DELETE FROM saved_http_credentials WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_http_credentials")
    suspend fun deleteAll()
}
