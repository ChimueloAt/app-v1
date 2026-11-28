package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VecinoSosDao {
  @Query("SELECT * FROM emergency_alerts ORDER BY createdAtMillis DESC")
  fun observeAllAlerts(): Flow<List<EmergencyAlertEntity>>

  @Query(
    "SELECT * FROM emergency_alerts WHERE isActive = 1 AND isIncomingNeighbor = 0 ORDER BY createdAtMillis DESC LIMIT 1"
  )
  fun observeActiveOutgoingAlert(): Flow<EmergencyAlertEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAlert(alert: EmergencyAlertEntity): Long

  @Query(
    "UPDATE emergency_alerts SET latitude = :latitude, longitude = :longitude, accuracyMeters = :accuracyMeters, address = :address WHERE id = :alertId"
  )
  suspend fun updateAlertLocation(
    alertId: Long,
    latitude: Double?,
    longitude: Double?,
    accuracyMeters: Float?,
    address: String,
  )

  @Query(
    "UPDATE emergency_alerts SET isActive = 0, resolvedAtMillis = :resolvedAtMillis WHERE id = :alertId"
  )
  suspend fun resolveAlert(alertId: Long, resolvedAtMillis: Long)

  @Query("DELETE FROM emergency_alerts WHERE id = :alertId")
  suspend fun deleteAlertById(alertId: Long)

  @Query("SELECT * FROM neighbor_contacts ORDER BY name ASC")
  fun observeNeighbors(): Flow<List<NeighborContactEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNeighbor(contact: NeighborContactEntity): Long

  @Query("DELETE FROM neighbor_contacts WHERE id = :contactId")
  suspend fun deleteNeighborById(contactId: Long)
}
