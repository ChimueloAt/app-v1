package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EmergencyAlertEntity
import com.example.data.model.EmergencyType
import com.example.util.AlertShareHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlertsScreen(
  alerts: List<EmergencyAlertEntity>,
  onResolveAlert: (Long) -> Unit,
  onDeleteAlert: (Long) -> Unit,
  onImportAlertText: (String) -> Boolean,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showPasteDialog by remember { mutableStateOf(false) }

  if (showPasteDialog) {
    PasteAlertLinkDialog(
      onImport = { rawText ->
        val ok = onImportAlertText(rawText)
        if (ok) {
          showPasteDialog = false
        } else {
          onShowMessage("No se encontró un enlace vecinosos://alerta válido")
        }
      },
      onDismiss = { showPasteDialog = false },
    )
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp).padding(horizontal = 20.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Alertas vecinales",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Historial de emergencias y ubicaciones",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        FilledTonalButton(
          onClick = { showPasteDialog = true },
          modifier = Modifier.height(48.dp).testTag("paste_alert_link_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AddLink,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Abrir enlace")
        }
      }

      if (alerts.isEmpty()) {
        EmptyAlertsState(modifier = Modifier.weight(1f).fillMaxWidth())
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(items = alerts, key = { it.id }) { alert ->
            AlertHistoryCard(
              alert = alert,
              onOpenMaps = {
                val opened = AlertShareHelper.openLocationInMaps(context, alert)
                if (!opened) {
                  onShowMessage("No se encontró una app de mapas instalada")
                }
              },
              onShare = { AlertShareHelper.shareAlert(context, alert) },
              onResolve = { onResolveAlert(alert.id) },
              onDelete = { onDeleteAlert(alert.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyAlertsState(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.padding(vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_neighborhood_shield_1795898395648),
      contentDescription = "Ilustración de protección vecinal",
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxWidth()
          .height(180.dp)
          .clip(MaterialTheme.shapes.large),
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
      text = stringResource(R.string.alerts_empty_title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.alerts_empty_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 12.dp),
    )
  }
}

@Composable
private fun AlertHistoryCard(
  alert: EmergencyAlertEntity,
  onOpenMaps: () -> Unit,
  onShare: () -> Unit,
  onResolve: () -> Unit,
  onDelete: () -> Unit,
) {
  val emergencyType = EmergencyType.fromNameOrDefault(alert.emergencyType)
  val formattedDate =
    SimpleDateFormat("dd MMM • HH:mm", Locale("es", "ES")).format(Date(alert.createdAtMillis))

  Card(
    modifier = Modifier.fillMaxWidth().testTag("alert_card_${alert.id}"),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (alert.isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surface
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color =
              if (alert.isActive) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.tertiaryContainer,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              text = if (alert.isActive) "ACTIVA" else "RESUELTA",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (alert.isActive) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onTertiaryContainer,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }

          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              text = if (alert.isIncomingNeighbor) "VECINO" else "TU SOS",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = formattedDate,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(40.dp).testTag("delete_alert_${alert.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Eliminar alerta",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Warning,
          contentDescription = null,
          tint =
            if (alert.isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        val sender =
          if (alert.houseReference.isNotBlank()) "${alert.senderName} (${alert.houseReference})"
          else alert.senderName
        Text(
          text = "$sender • ${emergencyType.displayName}",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.LocationOn,
          contentDescription = "Ubicación",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Column {
          Text(
            text = alert.address,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (alert.latitude != null && alert.longitude != null) {
            Text(
              text = String.format(Locale.US, "%.5f, %.5f", alert.latitude, alert.longitude),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (alert.latitude != null && alert.longitude != null) {
          OutlinedButton(
            onClick = onOpenMaps,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.LocationOn,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Mapa")
          }
        }

        OutlinedButton(
          onClick = onShare,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Share,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Compartir")
        }

        if (alert.isActive) {
          Button(
            onClick = onResolve,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Resolver")
          }
        }
      }
    }
  }
}

@Composable
private fun PasteAlertLinkDialog(onImport: (String) -> Unit, onDismiss: () -> Unit) {
  var rawText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Abrir alerta de vecino") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Pega aquí el mensaje o enlace vecinosos://alerta que compartió tu vecino para ver su ubicación original.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = rawText,
          onValueChange = { rawText = it },
          label = { Text("Mensaje o enlace SOS") },
          placeholder = { Text("vecinosos://alerta?...") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("paste_alert_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onImport(rawText) },
        enabled = rawText.isNotBlank(),
        modifier = Modifier.height(48.dp).testTag("confirm_import_alert_button"),
      ) {
        Text("Ver alerta")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancelar") }
    },
  )
}
