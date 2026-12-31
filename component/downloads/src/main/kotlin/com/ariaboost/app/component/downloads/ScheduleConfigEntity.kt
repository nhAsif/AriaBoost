package com.ariaboost.app.component.downloads

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "schedule_configs")
data class ScheduleConfigEntity(
    @PrimaryKey val id: String = "default",
    val enabled: Boolean = false,
    val startHour: Int = 2,
    val startMinute: Int = 0,
    val stopEnabled: Boolean = false,
    val stopHour: Int = 6,
    val stopMinute: Int = 0,
    val recurrenceType: String = "DAILY",
    val interval: Int = 1,
    val daysOfWeekCsv: String = "",
    val monthlyDay: Int = 1,
    val monthlyNthWeek: Int = 1,
    val monthlyWeekday: Int = 1,
    val endType: String = "FOREVER",
    val endMaxEvents: Int = 1,
    val endUntilEpochMs: Long? = null,
    val eventsFired: Int = 0,
    val useAlarmClock: Boolean = false,
    val wifiOnly: Boolean = false,
    val switchWifiOnBeforeStart: Boolean = false,
    val switchWifiOffAfterStop: Boolean = false,
    val customRetryCount: Int = 0,
    val silentMode: Boolean = false,
    val enableVibration: Boolean = false,
    val enableSound: Boolean = false,
    val ringtoneUri: String = "",
    val speedLimitKbps: Int = 0,
    val lastTriggerEpochMs: Long? = null,
    val updatedAt: Long = 0L,
)

@Dao
interface ScheduleConfigDao {
    @Query("SELECT * FROM schedule_configs WHERE id = :id LIMIT 1")
    fun observeConfig(id: String = "default"): Flow<ScheduleConfigEntity?>

    @Query("SELECT * FROM schedule_configs WHERE id = :id LIMIT 1")
    suspend fun getConfig(id: String = "default"): ScheduleConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleConfigEntity)

    @Query("UPDATE schedule_configs SET eventsFired = :count, lastTriggerEpochMs = :lastTrigger, updatedAt = :updatedAt WHERE id = :id")
    suspend fun recordTrigger(id: String, count: Int, lastTrigger: Long, updatedAt: Long)

    @Query("DELETE FROM schedule_configs WHERE id = :id")
    suspend fun deleteById(id: String)
}
