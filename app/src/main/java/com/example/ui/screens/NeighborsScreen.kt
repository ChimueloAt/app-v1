package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.NeighborhoodDoc
import com.example.data.repository.CloudEmergencyRepository

@Composable
fun NeighborsScreen(
  activeNeighborhood: NeighborhoodDoc?,
  onCreateNeighborhood: (name: String, code: String) -> Unit,
  onJoinNeighborhood: (code: String) -> Unit,
  onLeaveNeighborhood: (code: String) -> Unit,
  onSignOut: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current

  var showCreateNetworkDialog by remember { mutableStateOf(false) }
  var showJoinNetworkDialog by remember { mutableStateOf(false) }

  if (showCreateNetworkDialog) {
    CreateNeighborhoodDialog(
      onCreate = { name, code ->
        onCreateNeighborhood(name, code)
        showCreateNetworkDialog = false
      },
      onDismiss = { showCreateNetworkDialog = false },
    )
  }

  if (showJoinNetworkDialog) {
    JoinNeighborhoodDialog(
      onJoin = { code ->
        onJoinNeighborhood(code)
        showJoinNetworkDialog = false
      },
      onDismiss = { showJoinNetworkDialog = false },
    )
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 600.dp).padding(horizontal = 20.dp),
      contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Red de vecinos",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Conexión automática anónima en tiempo real",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.size(48.dp).testTag("sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Logout,
              contentDescription = "Cerrar sesión",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        NeighborhoodCircleCard(
          neighborhood = activeNeighborhood,
          onCopyCode = { code ->
            clipboardManager.setText(AnnotatedString(code))
            onShowMessage("Código $code copiado")
          },
          onCreateClick = { showCreateNetworkDialog = true },
          onJoinClick = { showJoinNetworkDialog = true },
          onLeaveClick = { code -> onLeaveNeighborhood(code) },
        )
      }

      item {
        PrivacyGuaranteeCard()
      }
    }
  }
}

@Composable
private fun NeighborhoodCircleCard(
  neighborhood: NeighborhoodDoc?,
  onCopyCode: (String) -> Unit,
  onCreateClick: () -> Unit,
  onJoinClick: () -> Unit,
  onLeaveClick: (String) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("neighborhood_circle_card"),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Hub,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "RED VECINAL AUTOMÁTICA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = neighborhood?.name ?: "Sin red conectada",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      if (neighborhood == null) {
        Text(
          text =
            "Crea una red o únete con el código de tu barrio para que tus vecinos reciban la alerta SOS en sus teléfonos automáticamente.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onCreateClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("create_network_button"),
          ) {
            Text("Crear red")
          }
          OutlinedButton(
            onClick = onJoinClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("join_network_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.GroupAdd,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Unirme")
          }
        }
      } else {
        Surface(
          onClick = { onCopyCode(neighborhood.id) },
          color = MaterialTheme.colorScheme.surface,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("copy_network_code_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(
                text = "Código para vecinos: ${neighborhood.id}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val count = neighborhood.memberUids.size
              Text(
                text = "$count miembro${if (count == 1) "" else "s"} en esta red",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "Copiar código de red",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onJoinClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("switch_network_button"),
          ) {
            Text("Cambiar de red")
          }
          TextButton(
            onClick = { onLeaveClick(neighborhood.id) },
            modifier = Modifier.height(48.dp).testTag("leave_network_button"),
          ) {
            Text("Salir", color = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }
}

@Composable
private fun PrivacyGuaranteeCard() {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("privacy_guarantee_card"),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Shield,
        contentDescription = "Privacidad protegida",
        tint = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.size(26.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "PRIVACIDAD SIN DATOS PERSONALES",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.tertiary,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            "Las alertas no muestran ni guardan tu nombre, correo, teléfono ni domicilio. Los demás vecinos solo ven el aviso de emergencia y la ubicación de la llamada original.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun CreateNeighborhoodDialog(
  onCreate: (name: String, code: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var code by remember { mutableStateOf(CloudEmergencyRepository.generateDefaultCode()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Crear red vecinal") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Comparte este código una sola vez con tus vecinos para conectar sus teléfonos.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nombre de la red") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_network_name_input"),
        )
        OutlinedTextField(
          value = code,
          onValueChange = { code = it.uppercase() },
          label = { Text("Código de red") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_network_code_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name, code) },
        enabled = name.trim().length >= 2 && code.trim().length >= 3,
        modifier = Modifier.height(48.dp).testTag("confirm_create_network_button"),
      ) {
        Text("Crear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancelar") }
    },
  )
}

@Composable
private fun JoinNeighborhoodDialog(
  onJoin: (code: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var code by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Unirme a una red vecinal") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Ingresa el código de la red creada por un vecino (ej. VEC-4821).",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = code,
          onValueChange = { code = it.uppercase() },
          label = { Text("Código de red") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("join_network_code_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onJoin(code) },
        enabled = code.trim().length >= 3,
        modifier = Modifier.height(48.dp).testTag("confirm_join_network_button"),
      ) {
        Text("Unirme")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancelar") }
    },
  )
}
