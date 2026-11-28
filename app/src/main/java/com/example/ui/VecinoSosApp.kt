package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CrisisAlert
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.CrisisAlert
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.IncomingAlertDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.NeighborsScreen
import com.example.ui.screens.SosHomeScreen
import com.example.util.AlertShareHelper

object NavRoutes {
  const val SOS = "sos_home"
  const val ALERTS = "alerts_history"
  const val NEIGHBORS = "neighbors_directory"
}

private data class NavDestinationItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val navItems =
  listOf(
    NavDestinationItem(
      route = NavRoutes.SOS,
      label = "SOS",
      selectedIcon = Icons.Filled.CrisisAlert,
      unselectedIcon = Icons.Outlined.CrisisAlert,
      testTag = "nav_sos",
    ),
    NavDestinationItem(
      route = NavRoutes.ALERTS,
      label = "Alertas",
      selectedIcon = Icons.Filled.Notifications,
      unselectedIcon = Icons.Outlined.Notifications,
      testTag = "nav_alerts",
    ),
    NavDestinationItem(
      route = NavRoutes.NEIGHBORS,
      label = "Vecinos",
      selectedIcon = Icons.Filled.Group,
      unselectedIcon = Icons.Outlined.Group,
      testTag = "nav_neighbors",
    ),
  )

@Composable
fun VecinoSosApp(viewModel: SosViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current

  LaunchedEffect(uiState.snackbarMessage) {
    val msg = uiState.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSnackbar()
    }
  }

  uiState.incomingAlertModal?.let { incomingAlert ->
    IncomingAlertDialog(
      alert = incomingAlert,
      onOpenInMaps = {
        val opened = AlertShareHelper.openLocationInMaps(context, incomingAlert)
        if (!opened) {
          viewModel.showSnackbar("No se encontró una app de mapas instalada")
        }
      },
      onDismiss = { viewModel.dismissIncomingModal() },
    )
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val activeAlertsCount = uiState.alertsHistory.count { it.isActive }

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == item.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = {
                  NavIconWithBadge(
                    item = item,
                    selected = selected,
                    badgeCount = if (item.route == NavRoutes.ALERTS) activeAlertsCount else 0,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == item.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(item.route) },
                icon = {
                  NavIconWithBadge(
                    item = item,
                    selected = selected,
                    badgeCount = if (item.route == NavRoutes.ALERTS) activeAlertsCount else 0,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = NavRoutes.SOS,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable(NavRoutes.SOS) {
            SosHomeScreen(
              uiState = uiState,
              onPermissionResult = viewModel::onPermissionResult,
              onRefreshLocation = viewModel::refreshLocationPreview,
              onSelectEmergencyType = viewModel::selectEmergencyType,
              onTriggerSos = { viewModel.triggerSos() },
              onResolveSos = viewModel::resolveActiveAlert,
              onToggleSiren = viewModel::toggleSiren,
              onShowMessage = viewModel::showSnackbar,
            )
          }

          composable(NavRoutes.ALERTS) {
            AlertsScreen(
              alerts = uiState.alertsHistory,
              onResolveAlert = viewModel::resolveAlertById,
              onDeleteAlert = viewModel::deleteAlert,
              onImportAlertText = viewModel::importAlertFromText,
              onShowMessage = viewModel::showSnackbar,
            )
          }

          composable(NavRoutes.NEIGHBORS) {
            NeighborsScreen(
              userName = uiState.userName,
              houseReference = uiState.houseReference,
              neighbors = uiState.neighbors,
              onUpdateProfile = viewModel::updateProfile,
              onAddNeighbor = viewModel::addNeighbor,
              onDeleteNeighbor = viewModel::deleteNeighbor,
              onShowMessage = viewModel::showSnackbar,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NavIconWithBadge(
  item: NavDestinationItem,
  selected: Boolean,
  badgeCount: Int,
) {
  val icon = if (selected) item.selectedIcon else item.unselectedIcon
  if (badgeCount > 0) {
    BadgedBox(
      badge = {
        Badge(containerColor = MaterialTheme.colorScheme.primary) {
          Text(badgeCount.toString())
        }
      }
    ) {
      Icon(imageVector = icon, contentDescription = item.label)
    }
  } else {
    Icon(imageVector = icon, contentDescription = item.label)
  }
}
