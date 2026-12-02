package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.example.data.local.VecinoSosDatabase
import com.example.data.location.LocationTracker
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.EmergencyRepository
import com.example.ui.AppContent
import com.example.ui.SosViewModel
import com.example.ui.VecinoSosApp
import com.example.ui.theme.VecinoSosTheme
import com.example.util.EmergencyFeedbackManager
import com.google.firebase.messaging.FirebaseMessaging

class MainActivity : ComponentActivity() {

  private val requestPermissionLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { _ -> }

  private val viewModel: SosViewModel by viewModels {
    val db = VecinoSosDatabase.getInstance(applicationContext)
    SosViewModel.Factory(
      repository = EmergencyRepository(db.vecinoSosDao()),
      preferencesRepository = UserPreferencesRepository(applicationContext),
      locationTracker = LocationTracker(applicationContext),
      feedbackManager = EmergencyFeedbackManager(applicationContext),
    )
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setupSosNotifications()
    viewModel.handleIncomingDeepLink(intent?.data)
    setContent {
      VecinoSosTheme(darkTheme = true) {
        VecinoSosApp(viewModel = viewModel)
        AppContent()
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    viewModel.handleIncomingDeepLink(intent.data)
  }

  private fun setupSosNotifications() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
      ) {
        requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
    FirebaseMessaging.getInstance().subscribeToTopic("vecinos_sos")
  }
}
