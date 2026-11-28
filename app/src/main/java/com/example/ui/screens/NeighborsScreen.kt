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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NeighborContactEntity
import com.example.util.AlertShareHelper

@Composable
fun NeighborsScreen(
  userName: String,
  houseReference: String,
  neighbors: List<NeighborContactEntity>,
  onUpdateProfile: (name: String, houseRef: String) -> Unit,
  onAddNeighbor: (name: String, phone: String, houseRef: String) -> Unit,
  onDeleteNeighbor: (Long) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showAddNeighborDialog by remember { mutableStateOf(false) }
  var showProfileDialog by remember { mutableStateOf(false) }

  if (showAddNeighborDialog) {
    AddNeighborDialog(
      onAdd = { name, phone, house ->
        onAddNeighbor(name, phone, house)
        showAddNeighborDialog = false
      },
      onDismiss = { showAddNeighborDialog = false },
    )
  }

  if (showProfileDialog) {
    EditProfileDialog(
      initialName = userName,
      initialHouse = houseReference,
      onSave = { name, house ->
        onUpdateProfile(name, house)
        showProfileDialog = false
      },
      onDismiss = { showProfileDialog = false },
    )
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddNeighborDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_neighbor_fab"),
      ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = "Agregar vecino")
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp).padding(horizontal = 20.dp)) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)) {
          Text(
            text = "Red de vecinos",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Contactos de confianza para tus alertas SOS",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        ProfileIdentityCard(
          userName = userName,
          houseReference = houseReference,
          onEdit = { showProfileDialog = true },
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (neighbors.isEmpty()) {
          EmptyNeighborsState(modifier = Modifier.weight(1f).fillMaxWidth())
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(items = neighbors, key = { it.id }) { neighbor ->
              NeighborContactCard(
                neighbor = neighbor,
                onCall = {
                  val dialed = AlertShareHelper.dialPhone(context, neighbor.phone)
                  if (!dialed) {
                    onShowMessage("No se pudo abrir el marcador telefónico")
                  }
                },
                onDelete = { onDeleteNeighbor(neighbor.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileIdentityCard(
  userName: String,
  houseReference: String,
  onEdit: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("profile_identity_card"),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Home,
        contentDescription = "Tu identidad vecinal",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "TU IDENTIDAD EN ALERTAS",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = userName.ifBlank { "Sin nombre configurado" },
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = houseReference.ifBlank { "Agrega tu casa, depto o calle" },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onEdit,
        modifier = Modifier.size(48.dp).testTag("edit_profile_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = "Editar identidad",
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun EmptyNeighborsState(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = Icons.Filled.Group,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
      modifier = Modifier.size(64.dp),
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = stringResource(R.string.neighbors_empty_title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.neighbors_empty_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun NeighborContactCard(
  neighbor: NeighborContactEntity,
  onCall: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("neighbor_card_${neighbor.id}"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = MaterialTheme.shapes.medium,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Person,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = neighbor.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        val details =
          if (neighbor.houseReference.isNotBlank()) "${neighbor.houseReference} • ${neighbor.phone}"
          else neighbor.phone
        Text(
          text = details,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onCall,
        modifier = Modifier.size(48.dp).testTag("call_neighbor_${neighbor.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Call,
          contentDescription = "Llamar a ${neighbor.name}",
          tint = MaterialTheme.colorScheme.tertiary,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.size(48.dp).testTag("delete_neighbor_${neighbor.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = "Eliminar a ${neighbor.name}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun AddNeighborDialog(
  onAdd: (name: String, phone: String, houseRef: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var house by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Agregar vecino") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nombre") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("neighbor_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Teléfono") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("neighbor_phone_input"),
        )
        OutlinedTextField(
          value = house,
          onValueChange = { house = it },
          label = { Text("Casa / Depto (opcional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("neighbor_house_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onAdd(name, phone, house) },
        enabled = name.isNotBlank() && phone.isNotBlank(),
        modifier = Modifier.height(48.dp).testTag("save_neighbor_button"),
      ) {
        Text("Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancelar") }
    },
  )
}

@Composable
private fun EditProfileDialog(
  initialName: String,
  initialHouse: String,
  onSave: (name: String, houseRef: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var house by remember { mutableStateOf(initialHouse) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tu identidad vecinal") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Este nombre y referencia aparecerán cuando envíes una alerta SOS.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Tu nombre") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
        )
        OutlinedTextField(
          value = house,
          onValueChange = { house = it },
          label = { Text("Casa, depto o referencia") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_house_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, house) },
        modifier = Modifier.height(48.dp).testTag("save_profile_button"),
      ) {
        Text("Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancelar") }
    },
  )
}
