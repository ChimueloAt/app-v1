package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emergency_alerts")
data class EmergencyAlertEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val senderName: String,
  val houseReference: String,
  val emergencyType: String,
  val latitude: Double?,
  val longitude: Double?,
  val accuracyMeters: Float?,
  val address: String,
  val note: String = "",
  val isIncomingNeighbor: Boolean = false,
  val isActive: Boolean = true,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val resolvedAtMillis: Long? = null,
)
