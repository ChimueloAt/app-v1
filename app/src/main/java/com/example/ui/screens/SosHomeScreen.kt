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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EmergencyAlertEntity
import com.example.data.model.EmergencyType
import com.example.ui.SosUiState
import com.example.ui.components.EmergencyLocationCard
import com.example.ui.components.LocalModeInfoDialog
import com.example.util.AlertShareHelper
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun SosHomeScreen(
  uiState: SosUiState,
  onPermissionResult: (Boolean) -> Unit,
  onRefreshLocation: () -> Unit,
  onSelectEmergencyType: (EmergencyType) -> Unit,
  onTriggerSos: () -> Unit,
  onResolveSos: () -> Unit,
  onToggleSiren: (Boolean) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showLocalModeInfo by remember { mutableStateOf(false) }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
      val granted =
        result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      onPermissionResult(granted)
    }

  if (showLocalModeInfo) {
    LocalModeInfoDialog(onDismiss = { showLocalModeInfo = false })
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 600.dp).padding(horizontal = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TopStatusBar(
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
        onShowLocalModeInfo = { showLocalModeInfo = true },
        onToggleSiren = { onToggleSiren(!uiState.sirenEnabled) },
      )

      AnimatedContent(
        targetState = uiState.activeAlert,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        label = "sos_mode_transition",
      ) { activeAlert ->
        if (activeAlert == null) {
          IdleSosContent(
            uiState = uiState,
            onSelectEmergencyType = onSelectEmergencyType,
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
            neighborsCount = uiState.neighbors.size,
            onShareNeighbors = { AlertShareHelper.shareAlert(context, activeAlert) },
            onSmsNeighbors = {
              val launched =
                AlertShareHelper.sendSmsToNeighbors(context, activeAlert, uiState.neighbors)
              if (!launched) {
                onShowMessage("No se pudo abrir la app de SMS en este dispositivo")
              }
            },
            onOpenMap = {
              val opened = AlertShareHelper.openLocationInMaps(context, activeAlert)
              if (!opened) {
                onShowMessage("No se encontró una app de mapas instalada")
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
  hasPermission: Boolean,
  isFetchingLocation: Boolean,
  locationAddress: String?,
  accuracyMeters: Float?,
  sirenEnabled: Boolean,
  onRequestLocation: () -> Unit,
  onShowLocalModeInfo: () -> Unit,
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
      Column {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Botón de emergencia vecinal",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          onClick = onShowLocalModeInfo,
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.height(40.dp).testTag("local_mode_chip"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CloudOff,
              contentDescription = "Modo local",
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.local_mode_badge),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleSosContent(
  uiState: SosUiState,
  onSelectEmergencyType: (EmergencyType) -> Unit,
  onTriggerSos: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Top spacer for visual centering of the SOS button
    Spacer(modifier = Modifier.height(8.dp))

    // Center Hero: Giant Pulsing SOS Button
    Box(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      CentralSosButton(onClick = onTriggerSos)
    }

    // Bottom quick controls: Emergency Type & Identity Tag
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Tipo de emergencia",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        EmergencyType.entries.forEach { type ->
          val selected = type == uiState.selectedEmergencyType
          FilterChip(
            selected = selected,
            onClick = { onSelectEmergencyType(type) },
            label = { Text(type.displayName) },
            leadingIcon = {
              Icon(
                imageVector = emergencyIcon(type),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
              ),
            modifier = Modifier.height(48.dp).testTag("emergency_type_${type.name.lowercase()}"),
          )
        }
      }

      val senderInfo =
        if (uiState.userName.isNotBlank()) {
          val house =
            if (uiState.houseReference.isNotBlank()) " • ${uiState.houseReference}" else ""
          "Alerta a nombre de: ${uiState.userName}$house"
        } else {
          "Tip: Configura tu nombre y casa en la pestaña Vecinos"
        }

      Text(
        text = senderInfo,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 8.dp),
      )
    }
  }
}

@Composable
private fun CentralSosButton(onClick: () -> Unit) {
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

  Box(modifier = Modifier.size(288.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val maxRadius = size.minDimension / 2f
      val baseRadius = 104.dp.toPx()

      listOf(ring1, ring2 % 1f).forEach { progress ->
        val radius = baseRadius + (maxRadius - baseRadius) * progress
        val alpha = (1f - progress) * 0.42f
        drawCircle(
          color = primaryColor.copy(alpha = alpha),
          radius = radius,
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }

      // Soft ambient crimson halo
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
        Modifier.size(206.dp)
          .scale(scale)
          .clip(CircleShape)
          .background(
            brush =
              Brush.radialGradient(
                colors = listOf(primaryColor, deepColor)
              )
          )
          .clickable(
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

@Composable
private fun ActiveEmergencyContent(
  alert: EmergencyAlertEntity,
  neighborsCount: Int,
  onShareNeighbors: () -> Unit,
  onSmsNeighbors: () -> Unit,
  onOpenMap: () -> Unit,
  onResolveSos: () -> Unit,
) {
  var elapsedSeconds by remember(alert.id) {
    mutableLongStateOf(((System.currentTimeMillis() - alert.createdAtMillis) / 1000L).coerceAtLeast(0L))
  }
  LaunchedEffect(alert.id) {
    while (true) {
      elapsedSeconds =
        ((System.currentTimeMillis() - alert.createdAtMillis) / 1000L).coerceAtLeast(0L)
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
  val emergencyType = EmergencyType.fromNameOrDefault(alert.emergencyType)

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
            text = "Tipo: ${emergencyType.displayName} • Activa $timerLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
          )
        }
      }
    }

    EmergencyLocationCard(
      address = alert.address,
      latitude = alert.latitude,
      longitude = alert.longitude,
      accuracyMeters = alert.accuracyMeters,
      isActive = true,
      onOpenMaps = onOpenMap,
    )

    Button(
      onClick = onShareNeighbors,
      modifier = Modifier.fillMaxWidth().height(56.dp).testTag("share_alert_button"),
      shape = MaterialTheme.shapes.medium,
      contentPadding = PaddingValues(horizontal = 20.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
        ),
    ) {
      Icon(
        imageVector = Icons.Filled.Share,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = stringResource(R.string.sos_share_neighbors),
        style = MaterialTheme.typography.titleMedium,
      )
    }

    if (neighborsCount > 0) {
      OutlinedButton(
        onClick = onSmsNeighbors,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sms_neighbors_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(
          imageVector = Icons.Filled.Sms,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "Enviar SMS a $neighborsCount vecino${if (neighborsCount == 1) "" else "s"}",
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedButton(
      onClick = onResolveSos,
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("resolve_sos_button"),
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

private fun emergencyIcon(type: EmergencyType): ImageVector =
  when (type) {
    EmergencyType.GENERAL -> Icons.Filled.Warning
    EmergencyType.MEDICAL -> Icons.Filled.MedicalServices
    EmergencyType.SECURITY -> Icons.Filled.Security
    EmergencyType.FIRE -> Icons.Filled.LocalFireDepartment
  }
