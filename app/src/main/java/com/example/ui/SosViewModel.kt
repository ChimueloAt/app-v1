package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.location.CapturedLocation
import com.example.data.location.LocationTracker
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserProfilePrefs
import com.example.data.remote.NeighborhoodDoc
import com.example.data.remote.SosAlertDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.repository.CloudEmergencyRepository
import com.example.util.EmergencyFeedbackManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CloudStreamState<out T> {
  data object Loading : CloudStreamState<Nothing>
  data class Success<T>(val data: T) : CloudStreamState<T>
  data class Error(val message: String) : CloudStreamState<Nothing>
}

data class SosUiState(
  val currentUserId: String = "",
  val activeNeighborhood: NeighborhoodDoc? = null,
  val activeOutgoingAlert: SosAlertDoc? = null,
  val alertsHistory: List<SosAlertDoc> = emptyList(),
  val sirenEnabled: Boolean = true,
  val hasLocationPermission: Boolean = false,
  val currentLocationPreview: CapturedLocation? = null,
  val isFetchingLocation: Boolean = false,
  val isSendingSos: Boolean = false,
  val incomingAlertModal: SosAlertDoc? = null,
  val cloudError: String? = null,
  val snackbarMessage: String? = null,
)

private data class TransientUiState(
  val hasLocationPermission: Boolean = false,
  val currentLocationPreview: CapturedLocation? = null,
  val isFetchingLocation: Boolean = false,
  val isSendingSos: Boolean = false,
  val incomingAlertModal: SosAlertDoc? = null,
  val snackbarMessage: String? = null,
)

class SosViewModel(
  private val currentUserId: String,
  private val cloudRepository: CloudEmergencyRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val locationTracker: LocationTracker,
  private val feedbackManager: EmergencyFeedbackManager,
) : ViewModel() {

  private val transientState =
    MutableStateFlow(
      TransientUiState(hasLocationPermission = locationTracker.hasLocationPermission())
    )

  private val seenIncomingAlertIds = mutableSetOf<String>()

  private val userProfileStream: StateFlow<CloudStreamState<UserProfileDoc?>> =
    cloudRepository
      .observeUserProfile(currentUserId)
      .combine(MutableStateFlow(Unit)) { doc, _ ->
        CloudStreamState.Success(doc) as CloudStreamState<UserProfileDoc?>
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing user profile", root)
        emit(CloudStreamState.Error(root.localizedMessage ?: "Error al cargar membresía"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudStreamState.Loading,
      )

  private val neighborhoodsStream: StateFlow<CloudStreamState<List<NeighborhoodDoc>>> =
    cloudRepository
      .observeUserNeighborhoods(currentUserId)
      .combine(MutableStateFlow(Unit)) { list, _ ->
        CloudStreamState.Success(list) as CloudStreamState<List<NeighborhoodDoc>>
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing neighborhoods", root)
        emit(CloudStreamState.Error(root.localizedMessage ?: "Error al cargar red vecinal"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudStreamState.Loading,
      )

  private val alertsStream: StateFlow<CloudStreamState<List<SosAlertDoc>>> =
    cloudRepository
      .observeSosAlerts(currentUserId)
      .combine(MutableStateFlow(Unit)) { list, _ ->
        CloudStreamState.Success(list) as CloudStreamState<List<SosAlertDoc>>
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing SOS alerts", root)
        emit(CloudStreamState.Error(root.localizedMessage ?: "Error al observar alertas"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudStreamState.Loading,
      )

  val uiState: StateFlow<SosUiState> =
    combine(
        userProfileStream,
        neighborhoodsStream,
        alertsStream,
        preferencesRepository.userProfileFlow,
        transientState,
      ) { profileState, neighborhoodsState, alertsState, prefs, transient ->
        val profileDoc = (profileState as? CloudStreamState.Success)?.data
        val neighborhoods = (neighborhoodsState as? CloudStreamState.Success)?.data ?: emptyList()
        val alerts = (alertsState as? CloudStreamState.Success)?.data ?: emptyList()

        val activeNeighborhood =
          neighborhoods.firstOrNull { it.id == profileDoc?.neighborhoodId }
            ?: neighborhoods.firstOrNull()

        val activeOutgoing =
          alerts.firstOrNull { it.senderUid == currentUserId && it.status == "ACTIVE" }

        val cloudError =
          (alertsState as? CloudStreamState.Error)?.message
            ?: (neighborhoodsState as? CloudStreamState.Error)?.message
            ?: (profileState as? CloudStreamState.Error)?.message

        SosUiState(
          currentUserId = currentUserId,
          activeNeighborhood = activeNeighborhood,
          activeOutgoingAlert = activeOutgoing,
          alertsHistory = alerts,
          sirenEnabled = prefs.sirenEnabled,
          hasLocationPermission = transient.hasLocationPermission,
          currentLocationPreview = transient.currentLocationPreview,
          isFetchingLocation = transient.isFetchingLocation,
          isSendingSos = transient.isSendingSos,
          incomingAlertModal = transient.incomingAlertModal,
          cloudError = cloudError,
          snackbarMessage = transient.snackbarMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue =
          SosUiState(
            currentUserId = currentUserId,
            hasLocationPermission = locationTracker.hasLocationPermission(),
          ),
      )

  init {
    viewModelScope.launch { cloudRepository.ensureUserProfile() }
    if (locationTracker.hasLocationPermission()) {
      refreshLocationPreview()
    }
    observeIncomingNeighborAlerts()
  }

  private fun observeIncomingNeighborAlerts() {
    viewModelScope.launch {
      alertsStream.collect { state ->
        if (state is CloudStreamState.Success) {
          val incoming =
            state.data.firstOrNull { alert ->
              alert.status == "ACTIVE" &&
                alert.senderUid != currentUserId &&
                !seenIncomingAlertIds.contains(alert.id)
            }
          if (incoming != null) {
            seenIncomingAlertIds.add(incoming.id)
            feedbackManager.triggerSosFeedback(playTone = uiState.value.sirenEnabled)
            transientState.update { it.copy(incomingAlertModal = incoming) }
          }
        }
      }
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

  fun triggerSos() {
    val snapshot = uiState.value
    if (snapshot.activeOutgoingAlert != null || snapshot.isSendingSos) return

    feedbackManager.triggerSosFeedback(playTone = snapshot.sirenEnabled)

    viewModelScope.launch {
      transientState.update { it.copy(isSendingSos = true) }

      val location: CapturedLocation? =
        if (locationTracker.hasLocationPermission()) {
          locationTracker.captureCurrentLocation() ?: snapshot.currentLocationPreview
        } else {
          snapshot.currentLocationPreview
        }

      if (location != null) {
        transientState.update { it.copy(currentLocationPreview = location) }
      }

      var neighborhood = snapshot.activeNeighborhood
      if (neighborhood == null) {
        val code = CloudEmergencyRepository.generateDefaultCode()
        val created = cloudRepository.createNeighborhood(name = "Mi Red Vecinal", rawCode = code)
        if (created.isSuccess) {
          neighborhood =
            NeighborhoodDoc(
              id = code,
              ownerUid = currentUserId,
              name = "Mi Red Vecinal",
              memberUids = listOf(currentUserId),
            )
        }
      }

      if (neighborhood == null) {
        transientState.update {
          it.copy(
            isSendingSos = false,
            snackbarMessage = "No se pudo conectar con la red vecinal. Revisa tu conexión.",
          )
        }
        return@launch
      }

      val fallbackLabel =
        if (locationTracker.hasLocationPermission()) "Señal GPS no disponible en este momento"
        else "Ubicación GPS sin permiso"

      val result =
        cloudRepository.sendSosAlert(
          neighborhood = neighborhood,
          location = location,
          fallbackLocationLabel = fallbackLabel,
        )

      transientState.update { state ->
        state.copy(
          isSendingSos = false,
          snackbarMessage =
            result.fold(
              onSuccess = {
                val neighborCount = (neighborhood.memberUids.size - 1).coerceAtLeast(0)
                if (neighborCount > 0) {
                  "Señal SOS enviada automáticamente a $neighborCount vecino${if (neighborCount == 1) "" else "s"}"
                } else {
                  "Alerta SOS activa. Comparte el código ${neighborhood.id} con tus vecinos para que la reciban automáticamente."
                }
              },
              onFailure = { err ->
                err.localizedMessage ?: "No se pudo enviar la señal SOS"
              },
            ),
        )
      }
    }
  }

  fun resolveActiveAlert() {
    val active = uiState.value.activeOutgoingAlert ?: return
    resolveAlertById(active.id)
  }

  fun resolveAlertById(alertId: String) {
    viewModelScope.launch {
      val result = cloudRepository.resolveSosAlert(alertId)
      transientState.update { state ->
        state.copy(
          snackbarMessage =
            result.fold(
              onSuccess = { "Emergencia finalizada" },
              onFailure = { it.localizedMessage ?: "No se pudo finalizar la alerta" },
            )
        )
      }
    }
  }

  fun deleteAlert(alertId: String) {
    viewModelScope.launch {
      val result = cloudRepository.deleteSosAlert(alertId)
      if (result.isFailure) {
        transientState.update {
          it.copy(snackbarMessage = result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar")
        }
      }
    }
  }

  fun createNeighborhood(name: String, code: String) {
    viewModelScope.launch {
      val result = cloudRepository.createNeighborhood(name, code)
      transientState.update { state ->
        state.copy(
          snackbarMessage =
            result.fold(
              onSuccess = { createdCode -> "Red vecinal $createdCode creada" },
              onFailure = { it.localizedMessage ?: "No se pudo crear la red" },
            )
        )
      }
    }
  }

  fun joinNeighborhood(code: String) {
    viewModelScope.launch {
      val result = cloudRepository.joinNeighborhood(code)
      transientState.update { state ->
        state.copy(
          snackbarMessage =
            result.fold(
              onSuccess = { joinedCode -> "Te uniste a la red $joinedCode" },
              onFailure = { it.localizedMessage ?: "No se pudo unir a la red" },
            )
        )
      }
    }
  }

  fun leaveNeighborhood(code: String) {
    viewModelScope.launch {
      val result = cloudRepository.leaveNeighborhood(code)
      transientState.update { state ->
        state.copy(
          snackbarMessage =
            result.fold(
              onSuccess = { "Saliste de la red $code" },
              onFailure = { it.localizedMessage ?: "No se pudo salir de la red" },
            )
        )
      }
    }
  }

  fun toggleSiren(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setSirenEnabled(enabled) }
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
    private val currentUserId: String,
    private val cloudRepository: CloudEmergencyRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val locationTracker: LocationTracker,
    private val feedbackManager: EmergencyFeedbackManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return SosViewModel(
        currentUserId = currentUserId,
        cloudRepository = cloudRepository,
        preferencesRepository = preferencesRepository,
        locationTracker = locationTracker,
        feedbackManager = feedbackManager,
      ) as T
    }
  }

  private companion object {
    const val TAG = "SosViewModel"
  }
}
