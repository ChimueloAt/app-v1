package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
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

    val webClientId = context.getString(R.string.default_web_client_id)
    if (webClientId.isBlank()) {
      onAuthError("Falta configurar default_web_client_id en google-services.json.")
      return
    }

    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(false)
        .build()

    val request =
      GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
      try {
        val result = credentialManager.getCredential(context = activity, request = request)
        val credential = result.credential

        if (
          credential is CustomCredential &&
          credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
          val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
          val firebaseCredential =
            GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
          Firebase.auth.signInWithCredential(firebaseCredential).await()
          withContext(NonCancellable) {
            onAuthSuccess()
          }
        } else {
          onAuthError("Tipo de credencial inesperado: ${credential.type}")
        }
      } catch (_: GetCredentialCancellationException) {
        onAuthCancelled()
      } catch (e: GetCredentialException) {
        Log.e(TAG, "Credential Manager sign-in failed", e)
        val rawMsg = e.errorMessage?.toString() ?: e.localizedMessage ?: e.message ?: ""
        if (
          rawMsg.contains("cancel", ignoreCase = true) ||
          e.type.contains("CANCELLATION", ignoreCase = true)
        ) {
          onAuthCancelled()
        } else {
          onAuthError(rawMsg.ifBlank { "Error al obtener cuenta de Google" })
        }
      } catch (e: GoogleIdTokenParsingException) {
        Log.e(TAG, "Failed to parse Google ID token", e)
        onAuthError("Error al leer el token de Google.")
      } catch (e: Exception) {
        Log.e(TAG, "Firebase signInWithCredential failed", e)
        onAuthError(e.localizedMessage ?: e.message ?: "Error al iniciar sesión con Google")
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
