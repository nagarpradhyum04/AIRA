package com.aira.delhi.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_stations")
data class CachedStationEntity(
    @PrimaryKey val stationId: Int,
    val payloadJson: String,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_alerts")
data class CachedAlertEntity(
    @PrimaryKey val alertId: Int,
    val payloadJson: String,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "pending_reports")
data class PendingReportEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val addressText: String?,
    val localImagePath: String?,
    val createdAtEpochMs: Long,
    val retryCount: Int = 0,
    val lastError: String? = null,
)

@Dao
interface AiraDao {
    @Query("SELECT * FROM cached_stations ORDER BY stationId ASC")
    suspend fun getAllStations(): List<CachedStationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStations(items: List<CachedStationEntity>)

    @Query("DELETE FROM cached_stations")
    suspend fun clearStations()

    @Query("SELECT * FROM cached_alerts ORDER BY alertId DESC")
    suspend fun getAllAlerts(): List<CachedAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(items: List<CachedAlertEntity>)

    @Query("SELECT * FROM pending_reports ORDER BY createdAtEpochMs DESC")
    fun observePendingReports(): Flow<List<PendingReportEntity>>

    @Query("SELECT * FROM pending_reports ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingReports(): List<PendingReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingReport(report: PendingReportEntity): Long

    @Query("UPDATE pending_reports SET retryCount = retryCount + 1, lastError = :err WHERE localId = :id")
    suspend fun markReportRetryFailed(id: Long, err: String)

    @Query("DELETE FROM pending_reports WHERE localId = :id")
    suspend fun deletePendingReport(id: Long)
}

@Database(
    entities = [CachedStationEntity::class, CachedAlertEntity::class, PendingReportEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AiraDatabase : RoomDatabase() {
    abstract fun dao(): AiraDao
}
