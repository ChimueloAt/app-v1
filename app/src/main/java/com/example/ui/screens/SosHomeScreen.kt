package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.NeighborhoodDoc
import com.example.data.remote.SosAlertDoc
import com.example.ui.SosUiState
import com.example.ui.components.EmergencyLocationCard
import com.example.util.AlertShareHelper
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun SosHomeScreen(
  uiState: SosUiState,
  onPermissionResult: (Boolean) -> Unit,
  onRefreshLocation: () -> Unit,
  onTriggerSos: () -> Unit,
  onResolveSos: () -> Unit,
  onToggleSiren: (Boolean) -> Unit,
  onOpenNetworkSettings: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
      val granted =
        result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      onPermissionResult(granted)
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 600.dp).padding(horizontal = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TopStatusBar(
        neighborhood = uiState.activeNeighborhood,
        hasPermission = uiState.hasLocationPermission,
        isFetchingLocation = uiState.isFetchingLocation,
        locationAddress = uiState.currentLocationPreview?.address,
        accuracyMeters = uiState.currentLocationPreview?.accuracyMeters,
        sirenEnabled = uiState.sirenEnabled,
        onRequestLocation = {
          if (uiState.hasLocationPermission) {
            onRefreshLocation()
          } else {
            locationPermissionLauncher.launch(
              arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
              )
            )
          }
        },
        onOpenNetworkSettings = onOpenNetworkSettings,
        onToggleSiren = { onToggleSiren(!uiState.sirenEnabled) },
      )

      AnimatedContent(
        targetState = uiState.activeOutgoingAlert,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        label = "sos_mode_transition",
      ) { activeAlert ->
        if (activeAlert == null) {
          IdleSosContent(
            uiState = uiState,
            onTriggerSos = {
              if (!uiState.hasLocationPermission) {
                locationPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  )
                )
              }
              onTriggerSos()
            },
          )
        } else {
          ActiveEmergencyContent(
            alert = activeAlert,
            neighborhood = uiState.activeNeighborhood,
            onOpenMap = {
              val opened =
                AlertShareHelper.openLocationInMaps(
                  context = context,
                  latitude = activeAlert.latitude,
                  longitude = activeAlert.longitude,
                  locationLabel = activeAlert.locationLabel,
                )
              if (!opened) {
                onShowMessage("No hay ubicación disponible ni app de mapas para abrir")
              }
            },
            onResolveSos = onResolveSos,
          )
        }
      }
    }
  }
}

@Composable
private fun TopStatusBar(
  neighborhood: NeighborhoodDoc?,
  hasPermission: Boolean,
  isFetchingLocation: Boolean,
  locationAddress: String?,
  accuracyMeters: Float?,
  sirenEnabled: Boolean,
  onRequestLocation: () -> Unit,
  onOpenNetworkSettings: () -> Unit,
  onToggleSiren: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Alerta vecinal automática",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          onClick = onOpenNetworkSettings,
          color =
            if (neighborhood != null) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.height(40.dp).testTag("network_status_chip"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Hub,
              contentDescription = "Red vecinal",
              tint =
                if (neighborhood != null) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = neighborhood?.id ?: "Unirse a red",
              style = MaterialTheme.typography.labelLarge,
              color =
                if (neighborhood != null) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }

        IconButton(onClick = onToggleSiren, modifier = Modifier.size(48.dp).testTag("siren_toggle")) {
          Icon(
            imageVector =
              if (sirenEnabled) Icons.Outlined.NotificationsActive
              else Icons.Outlined.NotificationsOff,
            contentDescription = if (sirenEnabled) "Silenciar tono SOS" else "Activar tono SOS",
            tint =
              if (sirenEnabled) MaterialTheme.colorScheme.onBackground
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Surface(
      onClick = onRequestLocation,
      color =
        if (hasPermission) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gps_status_pill"),
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = if (hasPermission) Icons.Filled.GpsFixed else Icons.Filled.GpsOff,
          contentDescription = "Estado de ubicación GPS",
          tint =
            if (hasPermission) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        val statusText =
          when {
            !hasPermission -> stringResource(R.string.gps_permission_needed)
            isFetchingLocation -> stringResource(R.string.gps_fetching)
            locationAddress != null -> {
              val acc = accuracyMeters?.let { " (±${it.toInt()}m)" } ?: ""
              "$locationAddress$acc"
            }
            else -> stringResource(R.string.gps_ready)
          }
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun IdleSosContent(
  uiState: SosUiState,
  onTriggerSos: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Spacer(modifier = Modifier.height(8.dp))

    Box(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      CentralSosButton(
        isSending = uiState.isSendingSos,
        onClick = onTriggerSos,
      )
    }

    val neighborCount = ((uiState.activeNeighborhood?.memberUids?.size ?: 1) - 1).coerceAtLeast(0)
    val statusCaption =
      when {
        uiState.activeNeighborhood == null ->
          "Al presionar SOS se activará tu red vecinal automática."
        neighborCount == 0 ->
          "Red ${uiState.activeNeighborhood.id} lista • Comparte el código desde la pestaña Red."
        else ->
          "Conectado a ${uiState.activeNeighborhood.name} • $neighborCount vecino${if (neighborCount == 1) "" else "s"} recibirán la señal al instante."
      }

    Text(
      text = statusCaption,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
    )
  }
}

@Composable
private fun CentralSosButton(
  isSending: Boolean,
  onClick: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.93f else 1f,
      animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
      label = "sos_press_scale",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "sos_idle_pulse")
  val ring1 by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ring1",
    )
  val ring2 by
    infiniteTransition.animateFloat(
      initialValue = 0.5f,
      targetValue = 1.5f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ring2",
    )

  val primaryColor = MaterialTheme.colorScheme.primary
  val deepColor = Color(0xFF9A0F12)

  Box(modifier = Modifier.size(300.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val maxRadius = size.minDimension / 2f
      val baseRadius = 110.dp.toPx()

      listOf(ring1, ring2 % 1f).forEach { progress ->
        val radius = baseRadius + (maxRadius - baseRadius) * progress
        val alpha = (1f - progress) * 0.42f
        drawCircle(
          color = primaryColor.copy(alpha = alpha),
          radius = radius,
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }

      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(primaryColor.copy(alpha = 0.30f), Color.Transparent),
            radius = maxRadius * 0.92f,
          )
      )
    }

    Box(
      modifier =
        Modifier.size(218.dp)
          .scale(scale)
          .clip(CircleShape)
          .background(
            brush = Brush.radialGradient(colors = listOf(primaryColor, deepColor))
          )
          .clickable(
            enabled = !isSending,
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = Color.White),
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onClick()
            },
          )
          .testTag("sos_button"),
      contentAlignment = Alignment.Center,
    ) {
      if (isSending) {
        CircularProgressIndicator(
          color = Color.White,
          strokeWidth = 3.dp,
          modifier = Modifier.size(48.dp),
        )
      } else {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = stringResource(R.string.sos_button_label),
            style = MaterialTheme.typography.displayLarge,
            color = Color.White,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.sos_button_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
private fun ActiveEmergencyContent(
  alert: SosAlertDoc,
  neighborhood: NeighborhoodDoc?,
  onOpenMap: () -> Unit,
  onResolveSos: () -> Unit,
) {
  val createdMillis = alert.createdAt?.toDate()?.time ?: System.currentTimeMillis()
  var elapsedSeconds by remember(alert.id) {
    mutableLongStateOf(((System.currentTimeMillis() - createdMillis) / 1000L).coerceAtLeast(0L))
  }
  LaunchedEffect(alert.id) {
    while (true) {
      elapsedSeconds = ((System.currentTimeMillis() - createdMillis) / 1000L).coerceAtLeast(0L)
      delay(1000L)
    }
  }

  val blinkTransition = rememberInfiniteTransition(label = "active_alert_blink")
  val bannerAlpha by
    blinkTransition.animateFloat(
      initialValue = 0.72f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "banner_alpha",
    )

  val minutes = elapsedSeconds / 60
  val seconds = elapsedSeconds % 60
  val timerLabel = String.format(Locale.US, "%02d:%02d", minutes, seconds)

  val recipientsCount = (alert.memberUids.size - 1).coerceAtLeast(0)

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.primary.copy(alpha = bannerAlpha),
      shape = MaterialTheme.shapes.large,
      modifier = Modifier.fillMaxWidth().testTag("active_sos_banner"),
    ) {
      Row(
        modifier = Modifier.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Warning,
          contentDescription = "Emergencia activa",
          tint = Color.White,
          modifier = Modifier.size(34.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.sos_active_title),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
          )
          Text(
            text = "Señal transmitida automáticamente • $timerLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
          )
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth().testTag("auto_signal_status_card"),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Sensors,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.size(24.dp),
        )
        Column {
          val networkTitle = neighborhood?.name ?: alert.neighborhoodId
          Text(
            text =
              if (recipientsCount > 0)
                "Alerta enviada a $recipientsCount vecino${if (recipientsCount == 1) "" else "s"} en $networkTitle"
              else "Señal activa en tu red (${alert.neighborhoodId})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              "Los vecinos con la app en tu red reciben tu ubicación de llamada automáticamente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
          )
        }
      }
    }

    EmergencyLocationCard(
      address = alert.locationLabel,
      latitude = alert.latitude,
      longitude = alert.longitude,
      accuracyMeters = alert.accuracyMeters?.toFloat(),
      isActive = true,
      onOpenMaps = onOpenMap,
    )

    Button(
      onClick = onOpenMap,
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_map_button"),
      shape = MaterialTheme.shapes.medium,
    ) {
      Icon(
        imageVector = Icons.Filled.Map,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Ver en el mapa",
        style = MaterialTheme.typography.labelLarge,
      )
    }

    Spacer(modifier = Modifier.height(4.dp))

    OutlinedButton(
      onClick = onResolveSos,
      modifier = Modifier.fillMaxWidth().height(54.dp).testTag("resolve_sos_button"),
      shape = MaterialTheme.shapes.medium,
      colors =
        ButtonDefaults.outlinedButtonColors(
          contentColor = MaterialTheme.colorScheme.tertiary
        ),
    ) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.sos_resolve_button),
        style = MaterialTheme.typography.labelLarge,
      )
    }
  }
}
