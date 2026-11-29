package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object GoogleAuthHelper {
  private const val TAG = "Auth"

  private tailrec fun Context.findActivity(): Activity? =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.findActivity()
      else -> null
    }

  fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
  ) {
    if (Firebase.auth.currentUser != null) {
      onAuthSuccess()
    } else {
      onUnauthenticated()
    }
  }

  fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope,
  ) {
    val activity = context.findActivity()
    if (activity == null) {
      onAuthError("No se pudo obtener la Activity para iniciar sesión.")
      return
    }

    val provider =
      OAuthProvider.newBuilder("google.com")
        .addCustomParameter("prompt", "select_account")
        .build()

    val pending = Firebase.auth.pendingAuthResult
    if (pending != null) {
      pending
        .addOnSuccessListener { onAuthSuccess() }
        .addOnFailureListener { e ->
          Log.e(TAG, "Pending Google Sign-In failed", e)
          onAuthError("Error al completar acceso: ${e.localizedMessage ?: e.message}")
        }
      return
    }

    Firebase.auth
      .startActivityForSignInWithProvider(activity, provider)
      .addOnSuccessListener {
        onAuthSuccess()
      }
      .addOnFailureListener { e ->
        Log.e(TAG, "Google Sign-In failed", e)
        val msg = e.localizedMessage ?: e.message ?: "Error al iniciar sesión con Google"
        if (msg.contains("canceled", ignoreCase = true) || msg.contains("cancelled", ignoreCase = true)) {
          onAuthCancelled()
        } else {
          onAuthError(msg)
        }
      }
  }

  fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
  ) {
    scope.launch {
      withContext(NonCancellable) {
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w(TAG, "Failed to clear credential state: ${e.message}")
        } finally {
          Firebase.auth.signOut()
          onSignOutComplete()
        }
      }
    }
  }
}
