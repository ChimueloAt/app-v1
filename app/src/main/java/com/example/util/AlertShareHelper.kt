package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.EmergencyAlertEntity
import com.example.data.local.NeighborContactEntity
import com.example.data.model.EmergencyType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AlertShareHelper {

  fun buildDeepLinkUri(alert: EmergencyAlertEntity): Uri {
    val builder =
      Uri.Builder()
        .scheme("vecinosos")
        .authority("alerta")
        .appendQueryParameter("name", alert.senderName)
        .appendQueryParameter("house", alert.houseReference)
        .appendQueryParameter("type", alert.emergencyType)
        .appendQueryParameter("addr", alert.address)
        .appendQueryParameter("ts", alert.createdAtMillis.toString())

    if (alert.latitude != null && alert.longitude != null) {
      builder.appendQueryParameter("lat", alert.latitude.toString())
      builder.appendQueryParameter("lng", alert.longitude.toString())
    }
    if (alert.accuracyMeters != null) {
      builder.appendQueryParameter("acc", alert.accuracyMeters.toInt().toString())
    }
    return builder.build()
  }

  fun parseIncomingAlertTextOrUri(rawInput: String): EmergencyAlertEntity? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return null

    // Extract vecinosos://alerta?... even if pasted inside a full WhatsApp/SMS message
    val uriMatch = Regex("""vecinosos://alerta[^\s]*""").find(trimmed)?.value ?: trimmed
    val uri = runCatching { Uri.parse(uriMatch) }.getOrNull() ?: return null

    if (uri.scheme == "vecinosos" && uri.host == "alerta") {
      val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: "Vecino"
      val house = uri.getQueryParameter("house").orEmpty()
      val type = EmergencyType.fromNameOrDefault(uri.getQueryParameter("type")).name
      val lat = uri.getQueryParameter("lat")?.toDoubleOrNull()
      val lng = uri.getQueryParameter("lng")?.toDoubleOrNull()
      val acc = uri.getQueryParameter("acc")?.toFloatOrNull()
      val addr =
        uri.getQueryParameter("addr")?.takeIf { it.isNotBlank() }
          ?: if (lat != null && lng != null) String.format(Locale.US, "%.5f, %.5f", lat, lng)
          else "Ubicación no especificada"
      val ts = uri.getQueryParameter("ts")?.toLongOrNull() ?: System.currentTimeMillis()

      return EmergencyAlertEntity(
        senderName = name,
        houseReference = house,
        emergencyType = type,
        latitude = lat,
        longitude = lng,
        accuracyMeters = acc,
        address = addr,
        isIncomingNeighbor = true,
        isActive = true,
        createdAtMillis = ts,
      )
    }
    return null
  }

  fun buildShareText(alert: EmergencyAlertEntity): String {
    val typeLabel = EmergencyType.fromNameOrDefault(alert.emergencyType).displayName
    val senderLabel =
      if (alert.houseReference.isNotBlank()) "${alert.senderName} (${alert.houseReference})"
      else alert.senderName
    val timeLabel =
      SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(alert.createdAtMillis))

    val sb = StringBuilder()
    sb.appendLine("🚨 ALERTA SOS VECINAL 🚨")
    sb.appendLine("Vecino: $senderLabel")
    sb.appendLine("Tipo de emergencia: $typeLabel")
    sb.appendLine("Hora de llamada: $timeLabel")
    sb.appendLine("Ubicación: ${alert.address}")
    if (alert.latitude != null && alert.longitude != null) {
      val latStr = String.format(Locale.US, "%.6f", alert.latitude)
      val lngStr = String.format(Locale.US, "%.6f", alert.longitude)
      sb.appendLine("Mapa: https://maps.google.com/?q=$latStr,$lngStr")
    }
    sb.appendLine("Abrir en VecinoSOS: ${buildDeepLinkUri(alert)}")
    return sb.toString().trim()
  }

  fun shareAlert(context: Context, alert: EmergencyAlertEntity) {
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "🚨 ALERTA SOS VECINAL")
        putExtra(Intent.EXTRA_TEXT, buildShareText(alert))
      }
    val chooser = Intent.createChooser(shareIntent, "Alertar a vecinos mediante…")
    context.startActivity(chooser)
  }

  fun sendSmsToNeighbors(
    context: Context,
    alert: EmergencyAlertEntity,
    neighbors: List<NeighborContactEntity>,
  ): Boolean {
    val phones = neighbors.map { it.phone.trim() }.filter { it.isNotEmpty() }
    if (phones.isEmpty()) return false
    val smsUri = Uri.parse("smsto:${phones.joinToString(";")}")
    val intent =
      Intent(Intent.ACTION_SENDTO, smsUri).apply {
        putExtra("sms_body", buildShareText(alert))
      }
    return runCatching {
        context.startActivity(intent)
        true
      }
      .getOrDefault(false)
  }

  fun openLocationInMaps(context: Context, alert: EmergencyAlertEntity): Boolean {
    val lat = alert.latitude ?: return false
    val lng = alert.longitude ?: return false
    val label = Uri.encode("SOS ${alert.senderName}")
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

  fun dialPhone(context: Context, phone: String): Boolean {
    val cleanPhone = phone.trim()
    if (cleanPhone.isEmpty()) return false
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
    return runCatching {
        context.startActivity(intent)
        true
      }
      .getOrDefault(false)
  }
}
