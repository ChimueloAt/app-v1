package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EmergencyAlertEntity
import com.example.data.local.NeighborContactEntity
import com.example.data.location.CapturedLocation
import com.example.data.location.LocationTracker
import com.example.data.model.EmergencyType
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserProfilePrefs
import com.example.data.repository.EmergencyRepository
import com.example.util.AlertShareHelper
import com.example.util.EmergencyFeedbackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SosUiState(
  val activeAlert: EmergencyAlertEntity? = null,
  val alertsHistory: List<EmergencyAlertEntity> = emptyList(),
  val neighbors: List<NeighborContactEntity> = emptyList(),
  val selectedEmergencyType: EmergencyType = EmergencyType.GENERAL,
  val userName: String = "",
  val houseReference: String = "",
  val sirenEnabled: Boolean = true,
  val hasLocationPermission: Boolean = false,
  val currentLocationPreview: CapturedLocation? = null,
  val isFetchingLocation: Boolean = false,
  val incomingAlertModal: EmergencyAlertEntity? = null,
  val snackbarMessage: String? = null,
)

private data class TransientUiState(
  val selectedEmergencyType: EmergencyType = EmergencyType.GENERAL,
  val hasLocationPermission: Boolean = false,
  val currentLocationPreview: CapturedLocation? = null,
  val isFetchingLocation: Boolean = false,
  val incomingAlertModal: EmergencyAlertEntity? = null,
  val snackbarMessage: String? = null,
)

class SosViewModel(
  private val repository: EmergencyRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val locationTracker: LocationTracker,
  private val feedbackManager: EmergencyFeedbackManager,
) : ViewModel() {

  private val transientState =
    MutableStateFlow(
      TransientUiState(hasLocationPermission = locationTracker.hasLocationPermission())
    )

  val uiState: StateFlow<SosUiState> =
    combine(
        repository.activeOutgoingAlert,
        repository.allAlerts,
        repository.neighbors,
        preferencesRepository.userProfileFlow,
        transientState,
      ) {
        activeAlert,
        alertsHistory,
        neighbors,
        profile: UserProfilePrefs,
        transient: TransientUiState ->
        SosUiState(
          activeAlert = activeAlert,
          alertsHistory = alertsHistory,
          neighbors = neighbors,
          selectedEmergencyType = transient.selectedEmergencyType,
          userName = profile.userName,
          houseReference = profile.houseReference,
          sirenEnabled = profile.sirenEnabled,
          hasLocationPermission = transient.hasLocationPermission,
          currentLocationPreview = transient.currentLocationPreview,
          isFetchingLocation = transient.isFetchingLocation,
          incomingAlertModal = transient.incomingAlertModal,
          snackbarMessage = transient.snackbarMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SosUiState(hasLocationPermission = locationTracker.hasLocationPermission()),
      )

  init {
    if (locationTracker.hasLocationPermission()) {
      refreshLocationPreview()
    }
  }

  fun onPermissionResult(granted: Boolean) {
    val hasPerm = granted || locationTracker.hasLocationPermission()
    transientState.update { it.copy(hasLocationPermission = hasPerm) }
    if (hasPerm) {
      refreshLocationPreview()
    }
  }

  fun refreshLocationPreview() {
    if (!locationTracker.hasLocationPermission()) {
      transientState.update { it.copy(hasLocationPermission = false, isFetchingLocation = false) }
      return
    }
    viewModelScope.launch {
      transientState.update { it.copy(isFetchingLocation = true) }
      val captured = locationTracker.captureCurrentLocation()
      transientState.update { state ->
        state.copy(
          hasLocationPermission = true,
          currentLocationPreview = captured ?: state.currentLocationPreview,
          isFetchingLocation = false,
        )
      }
    }
  }

  fun selectEmergencyType(type: EmergencyType) {
    transientState.update { it.copy(selectedEmergencyType = type) }
  }

  fun triggerSos(note: String = "") {
    val snapshot = uiState.value
    if (snapshot.activeAlert != null) return

    feedbackManager.triggerSosFeedback(playTone = snapshot.sirenEnabled)

    val senderName = snapshot.userName.ifBlank { "Vecino" }
    val previewLoc = snapshot.currentLocationPreview
    val initialAddress =
      when {
        previewLoc != null -> previewLoc.address
        snapshot.hasLocationPermission -> "Obteniendo ubicación exacta…"
        else -> "Ubicación GPS sin permiso"
      }

    viewModelScope.launch {
      val alertId =
        repository.createAlert(
          EmergencyAlertEntity(
            senderName = senderName,
            houseReference = snapshot.houseReference,
            emergencyType = snapshot.selectedEmergencyType.name,
            latitude = previewLoc?.latitude,
            longitude = previewLoc?.longitude,
            accuracyMeters = previewLoc?.accuracyMeters,
            address = initialAddress,
            note = note.trim(),
            isIncomingNeighbor = false,
            isActive = true,
          )
        )

      if (locationTracker.hasLocationPermission()) {
        transientState.update { it.copy(isFetchingLocation = true) }
        val fresh = locationTracker.captureCurrentLocation()
        if (fresh != null) {
          repository.updateAlertLocation(
            alertId = alertId,
            latitude = fresh.latitude,
            longitude = fresh.longitude,
            accuracyMeters = fresh.accuracyMeters,
            address = fresh.address,
          )
          transientState.update {
            it.copy(currentLocationPreview = fresh, isFetchingLocation = false)
          }
        } else {
          if (previewLoc == null) {
            repository.updateAlertLocation(
              alertId = alertId,
              latitude = null,
              longitude = null,
              accuracyMeters = null,
              address = "Señal GPS no disponible en este momento",
            )
          }
          transientState.update { it.copy(isFetchingLocation = false) }
        }
      }
    }
  }

  fun resolveActiveAlert() {
    val current = uiState.value.activeAlert ?: return
    viewModelScope.launch {
      repository.resolveAlert(current.id)
      transientState.update {
        it.copy(snackbarMessage = "Emergencia finalizada y guardada en el historial")
      }
    }
  }

  fun resolveAlertById(alertId: Long) {
    viewModelScope.launch {
      repository.resolveAlert(alertId)
      transientState.update { it.copy(snackbarMessage = "Alerta marcada como resuelta") }
    }
  }

  fun deleteAlert(alertId: Long) {
    viewModelScope.launch { repository.deleteAlert(alertId) }
  }

  fun addNeighbor(name: String, phone: String, houseRef: String) {
    if (name.isBlank() || phone.isBlank()) return
    viewModelScope.launch {
      repository.addNeighbor(name = name, phone = phone, houseReference = houseRef)
      transientState.update { it.copy(snackbarMessage = "Vecino agregado a tu red") }
    }
  }

  fun deleteNeighbor(contactId: Long) {
    viewModelScope.launch {
      repository.deleteNeighbor(contactId)
      transientState.update { it.copy(snackbarMessage = "Contacto eliminado") }
    }
  }

  fun updateProfile(name: String, houseRef: String) {
    viewModelScope.launch {
      preferencesRepository.updateProfile(name = name, houseReference = houseRef)
      transientState.update { it.copy(snackbarMessage = "Identidad vecinal guardada") }
    }
  }

  fun toggleSiren(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setSirenEnabled(enabled) }
  }

  fun handleIncomingDeepLink(uri: Uri?) {
    if (uri == null) return
    importAlertFromText(uri.toString())
  }

  fun importAlertFromText(rawText: String): Boolean {
    val parsed = AlertShareHelper.parseIncomingAlertTextOrUri(rawText) ?: return false
    viewModelScope.launch {
      val insertedId = repository.createAlert(parsed)
      val savedAlert = parsed.copy(id = insertedId)
      feedbackManager.triggerSosFeedback(playTone = uiState.value.sirenEnabled)
      transientState.update { it.copy(incomingAlertModal = savedAlert) }
    }
    return true
  }

  fun dismissIncomingModal() {
    transientState.update { it.copy(incomingAlertModal = null) }
  }

  fun showSnackbar(message: String) {
    transientState.update { it.copy(snackbarMessage = message) }
  }

  fun consumeSnackbar() {
    transientState.update { it.copy(snackbarMessage = null) }
  }

  class Factory(
    private val repository: EmergencyRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val locationTracker: LocationTracker,
    private val feedbackManager: EmergencyFeedbackManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return SosViewModel(
        repository = repository,
        preferencesRepository = preferencesRepository,
        locationTracker = locationTracker,
        feedbackManager = feedbackManager,
      ) as T
    }
  }
}
