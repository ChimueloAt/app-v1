package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri

object AlertShareHelper {

  fun openLocationInMaps(
    context: Context,
    latitude: Double?,
    longitude: Double?,
  ): Boolean {
    val lat = latitude ?: return false
    val lng = longitude ?: return false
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
}
