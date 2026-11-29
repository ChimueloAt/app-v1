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
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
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
      return
    }
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onUnauthenticated()
        return
      }

    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

    scope.launch {
      try {
        val targetContext = context.findActivity() ?: context
        val result = credentialManager.getCredential(targetContext, request)
        val cred = result.credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
          onAuthSuccess()
        } else {
          onUnauthenticated()
        }
      } catch (_: Exception) {
        onUnauthenticated()
      }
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
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onAuthError("Falta la configuración de Google Sign-In (default_web_client_id)")
        return
      }

    val targetContext = context.findActivity() ?: context

    scope.launch {
      try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        val result = credentialManager.getCredential(targetContext, request)
        handleCredentialResult(result.credential, onAuthSuccess, onAuthError)
      } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "GetSignInWithGoogleOption cancelled/aborted: ${e.message}", e)
        try {
          val fallbackOption =
            GetGoogleIdOption.Builder()
              .setFilterByAuthorizedAccounts(false)
              .setServerClientId(clientId)
              .setAutoSelectEnabled(false)
              .build()
          val fallbackRequest =
            GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
          val fallbackResult = credentialManager.getCredential(targetContext, fallbackRequest)
          handleCredentialResult(fallbackResult.credential, onAuthSuccess, onAuthError)
        } catch (fallbackEx: GetCredentialCancellationException) {
          onAuthError("Selección cancelada o rechazada (${fallbackEx.type}): ${fallbackEx.errorMessage ?: fallbackEx.message ?: "sin detalle"}")
        } catch (fallbackEx: GetCredentialException) {
          onAuthError("Error CredentialManager (${fallbackEx.type}): ${fallbackEx.errorMessage ?: fallbackEx.message}")
        } catch (fallbackEx: Exception) {
          onAuthError("Error al iniciar sesión: ${fallbackEx.localizedMessage ?: fallbackEx.javaClass.simpleName}")
        }
      } catch (e: GetCredentialException) {
        Log.e(TAG, "Google Sign-In GetCredentialException", e)
        onAuthError("Error Google (${e.type}): ${e.errorMessage ?: e.message}")
      } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In failed", e)
        onAuthError("Error Firebase/Google: ${e.localizedMessage ?: e.javaClass.simpleName}")
      }
    }
  }

  private suspend fun handleCredentialResult(
    cred: androidx.credentials.Credential,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
  ) {
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
      val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
      Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
      onAuthSuccess()
    } else {
      onAuthError("Tipo de credencial inesperado: ${cred.type}")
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
