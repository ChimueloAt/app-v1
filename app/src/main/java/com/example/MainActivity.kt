package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.local.VecinoSosDatabase
import com.example.data.location.LocationTracker
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.EmergencyRepository
import com.example.ui.SosViewModel
import com.example.ui.VecinoSosApp
import com.example.ui.theme.VecinoSosTheme
import com.example.util.EmergencyFeedbackManager

class MainActivity : ComponentActivity() {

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
    viewModel.handleIncomingDeepLink(intent?.data)
    setContent {
      VecinoSosTheme(darkTheme = true) {
        VecinoSosApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    viewModel.handleIncomingDeepLink(intent.data)
  }
}
