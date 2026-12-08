package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri

object AlertShareHelper {

  fun openLocationInMaps(
    context: Context,
    latitude: Double?,
    longitude: Double?,
    locationLabel: String? = null,
  ): Boolean {
    val label = Uri.encode("Emergencia SOS")

    if (latitude != null && longitude != null) {
      val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($label)")
      val gmapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (runCatching { context.startActivity(gmapsIntent) }.isSuccess) {
        return true
      }

      val genericGeoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (runCatching { context.startActivity(genericGeoIntent) }.isSuccess) {
        return true
      }

      val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
      val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      return runCatching {
        context.startActivity(Intent.createChooser(webIntent, "Abrir ubicación con"))
        true
      }.getOrDefault(false)
    }

    val queryText = locationLabel
      ?.trim()
      ?.takeIf {
        it.isNotBlank() &&
          !it.contains("sin permiso", ignoreCase = true) &&
          !it.contains("no disponible", ignoreCase = true) &&
          !it.contains("desconocida", ignoreCase = true)
      }
      ?: return false

    val encodedQuery = Uri.encode(queryText)
    val searchUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQuery")
    val searchIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
      context.startActivity(Intent.createChooser(searchIntent, "Buscar ubicación con"))
      true
    }.getOrDefault(false)
  }
}
