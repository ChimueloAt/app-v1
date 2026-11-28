package com.example.data.repository

import com.example.data.local.EmergencyAlertEntity
import com.example.data.local.NeighborContactEntity
import com.example.data.local.VecinoSosDao
import kotlinx.coroutines.flow.Flow

class EmergencyRepository(private val dao: VecinoSosDao) {
  val allAlerts: Flow<List<EmergencyAlertEntity>> = dao.observeAllAlerts()
  val activeOutgoingAlert: Flow<EmergencyAlertEntity?> = dao.observeActiveOutgoingAlert()
  val neighbors: Flow<List<NeighborContactEntity>> = dao.observeNeighbors()

  suspend fun createAlert(alert: EmergencyAlertEntity): Long = dao.insertAlert(alert)

  suspend fun updateAlertLocation(
    alertId: Long,
    latitude: Double?,
    longitude: Double?,
    accuracyMeters: Float?,
    address: String,
  ) {
    dao.updateAlertLocation(
      alertId = alertId,
      latitude = latitude,
      longitude = longitude,
      accuracyMeters = accuracyMeters,
      address = address,
    )
  }

  suspend fun resolveAlert(alertId: Long) {
    dao.resolveAlert(alertId = alertId, resolvedAtMillis = System.currentTimeMillis())
  }

  suspend fun deleteAlert(alertId: Long) {
    dao.deleteAlertById(alertId)
  }

  suspend fun addNeighbor(name: String, phone: String, houseReference: String): Long =
    dao.insertNeighbor(
      NeighborContactEntity(
        name = name.trim(),
        phone = phone.trim(),
        houseReference = houseReference.trim(),
      )
    )

  suspend fun deleteNeighbor(contactId: Long) {
    dao.deleteNeighborById(contactId)
  }
}
