package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class CapturedLocation(
  val latitude: Double,
  val longitude: Double,
  val accuracyMeters: Float?,
  val address: String,
)

class LocationTracker(private val context: Context) {
  private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasFineLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  suspend fun captureCurrentLocation(): CapturedLocation? {
    if (!hasLocationPermission()) return null

    val priority =
      if (hasFineLocationPermission()) Priority.PRIORITY_HIGH_ACCURACY
      else Priority.PRIORITY_BALANCED_POWER_ACCURACY

    val location: Location? =
      withTimeoutOrNull(7000L) { fetchFusedCurrentLocation(priority) }
        ?: fetchLastKnownFusedLocation()
        ?: fetchSystemLastKnownLocation()

    return location?.let { loc ->
      val address = reverseGeocode(loc.latitude, loc.longitude)
      CapturedLocation(
        latitude = loc.latitude,
        longitude = loc.longitude,
        accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
        address = address,
      )
    }
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFusedCurrentLocation(priority: Int): Location? =
    suspendCancellableCoroutine { cont ->
      val cts = CancellationTokenSource()
      cont.invokeOnCancellation { cts.cancel() }
      fusedClient
        .getCurrentLocation(priority, cts.token)
        .addOnSuccessListener { location ->
          if (cont.isActive) cont.resume(location)
        }
        .addOnFailureListener {
          if (cont.isActive) cont.resume(null)
        }
    }

  @SuppressLint("MissingPermission")
  private suspend fun fetchLastKnownFusedLocation(): Location? =
    suspendCancellableCoroutine { cont ->
      fusedClient.lastLocation
        .addOnSuccessListener { location ->
          if (cont.isActive) cont.resume(location)
        }
        .addOnFailureListener {
          if (cont.isActive) cont.resume(null)
        }
    }

  @SuppressLint("MissingPermission")
  private fun fetchSystemLastKnownLocation(): Location? {
    val locationManager =
      context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers =
      listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
      )
    var best: Location? = null
    for (provider in providers) {
      val candidate = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
      if (candidate != null && (best == null || candidate.time > best.time)) {
        best = candidate
      }
    }
    return best
  }

  private suspend fun reverseGeocode(latitude: Double, longitude: Double): String {
    if (!Geocoder.isPresent()) {
      return formatCoordinateFallback(latitude, longitude)
    }
    val geocoder = Geocoder(context, Locale("es", "ES"))
    val addresses: List<Address> =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        withTimeoutOrNull(3500L) {
          suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(latitude, longitude, 1) { list ->
              if (cont.isActive) cont.resume(list)
            }
          }
        } ?: emptyList()
      } else {
        withContext(Dispatchers.IO) {
          @Suppress("DEPRECATION")
          runCatching { geocoder.getFromLocation(latitude, longitude, 1) ?: emptyList() }
            .getOrDefault(emptyList())
        }
      }

    val first = addresses.firstOrNull() ?: return formatCoordinateFallback(latitude, longitude)
    val parts =
      listOfNotNull(
          first.thoroughfare?.let { street ->
            listOfNotNull(street, first.subThoroughfare).joinToString(" ")
          },
          first.subLocality ?: first.locality,
          first.adminArea,
        )
        .filter { it.isNotBlank() }
        .distinct()

    return if (parts.isNotEmpty()) {
      parts.joinToString(", ")
    } else {
      first.getAddressLine(0) ?: formatCoordinateFallback(latitude, longitude)
    }
  }

  companion object {
    fun formatCoordinateFallback(latitude: Double, longitude: Double): String =
      String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
  }
}
