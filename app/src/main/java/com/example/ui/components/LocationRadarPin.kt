package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import java.util.Locale

@Composable
fun EmergencyLocationCard(
  address: String,
  latitude: Double?,
  longitude: Double?,
  accuracyMeters: Float?,
  isActive: Boolean,
  onOpenMaps: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor =
    if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

  val infiniteTransition = rememberInfiniteTransition(label = "radar_pin")
  val pulseProgress by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse",
    )

  Card(
    modifier = modifier.fillMaxWidth().testTag("active_location_card"),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
          Canvas(modifier = Modifier.size(56.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            // Subtle tactical radar grid rings
            drawCircle(
              color = accentColor.copy(alpha = 0.16f),
              radius = maxR * 0.9f,
              center = center,
              style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
              color = accentColor.copy(alpha = 0.25f),
              radius = maxR * 0.55f,
              center = center,
              style = Stroke(width = 1.dp.toPx()),
            )
            if (isActive) {
              drawCircle(
                color = accentColor.copy(alpha = (1f - pulseProgress) * 0.55f),
                radius = maxR * (0.25f + 0.75f * pulseProgress),
                center = center,
              )
            }
            drawCircle(
              color = accentColor.copy(alpha = 0.22f),
              radius = maxR * 0.42f,
              center = center,
            )
          }
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = "Ubicación de emergencia",
            tint = accentColor,
            modifier = Modifier.size(26.dp),
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "UBICACIÓN DE LA LLAMADA SOS",
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = address,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (latitude != null && longitude != null) {
            val coordsText =
              String.format(Locale.US, "%.5f, %.5f", latitude, longitude) +
                (accuracyMeters?.let { " • ±${it.toInt()} m" } ?: "")
            Text(
              text = coordsText,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (latitude != null && longitude != null) {
        OutlinedButton(
          onClick = onOpenMaps,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_map_button"),
          shape = MaterialTheme.shapes.medium,
          colors =
            ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.onSurface
            ),
        ) {
          Icon(
            imageVector = Icons.Outlined.Map,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.sos_open_map))
        }
      }
    }
  }
}
