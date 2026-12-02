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
    val lat = latitude
    val lng = longitude

    if (lat != null && lng != null) {
      val label = Uri.encode("Emergencia SOS")
      val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
      val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
      if (runCatching { context.startActivity(geoIntent) }.isSuccess) {
        return true
      }
      val webUri = Uri.parse("https://maps.google.com/?q=$lat,$lng")
      return runCatching {
          context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
          true
        }
        .getOrDefault(false)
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
    val searchGeoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encodedQuery"))
    if (runCatching { context.startActivity(searchGeoIntent) }.isSuccess) {
      return true
    }

    val searchWebUri = Uri.parse("https://maps.google.com/?q=$encodedQuery")
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, searchWebUri))
        true
      }
      .getOrDefault(false)
  }
}
