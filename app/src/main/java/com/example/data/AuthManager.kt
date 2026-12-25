package com.example.data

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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Recursive ContextWrapper unwrapper so Credential Manager always receives a host Activity.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent Google Sign-In attempt on cold start (single credential option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val alreadySignedIn = try {
        Firebase.auth.currentUser != null
    } catch (_: IllegalStateException) {
        onUnauthenticated()
        return
    }
    if (alreadySignedIn) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val response = withTimeoutOrNull(3_000L) {
                credentialManager.getCredential(activity, request)
            }
            val cred = response?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In flow using GetSignInWithGoogleOption first,
 * falling back to a separate single-option GetGoogleIdOption request when Play Services
 * rejects or auto-cancels the primary prompt.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("No se pudo abrir Google Sign-In sin una Activity activa.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Falta la configuración de Google Sign-In (default_web_client_id).")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    val fallbackOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(false)
        .build()
    val fallbackRequest = GetCredentialRequest.Builder()
        .addCredentialOption(fallbackOption)
        .build()

    scope.launch {
        val startedMs = System.currentTimeMillis()
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (primaryEx: CancellationException) {
                throw primaryEx
            } catch (primaryEx: GetCredentialCancellationException) {
                val elapsedMs = System.currentTimeMillis() - startedMs
                val msg = primaryEx.message.orEmpty()
                val looksLikeSystemAutoCancel =
                    elapsedMs < 450L ||
                        msg.contains("blocked", ignoreCase = true) ||
                        msg.contains("16", ignoreCase = true) ||
                        msg.contains("Cannot", ignoreCase = true) ||
                        msg.contains("reauth", ignoreCase = true) ||
                        msg.contains("NoCredential", ignoreCase = true)
                if (!looksLikeSystemAutoCancel) {
                    throw primaryEx
                }
                Log.w("Auth", "Primary Google prompt auto-cancelled ($elapsedMs ms): $msg; trying fallback")
                credentialManager.getCredential(activity, fallbackRequest).credential
            } catch (primaryEx: GetCredentialException) {
                Log.w("Auth", "Primary GetSignInWithGoogleOption failed (${primaryEx.type}): ${primaryEx.message}", primaryEx)
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipo de credencial inesperado al iniciar sesión.")
            }
        } catch (e: GetCredentialCancellationException) {
            val msg = e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: $msg", e)
            if (msg.contains("blocked", ignoreCase = true)) {
                onAuthError("Google bloqueó temporalmente el acceso por demasiados intentos cancelados. Espera unos minutos o usa Invitado.")
            } else if (System.currentTimeMillis() - startedMs < 450L) {
                onAuthError("Google Play Services canceló el inicio automático (${msg.ifBlank { "sin cuenta Google o SHA-1" }}). Puedes usar 'Jugar como invitado'.")
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.e("Auth", "No Google credentials available", e)
            onAuthError("No hay cuentas de Google disponibles en este dispositivo o falta actualizar Google Play Services.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Sign-In failed (${e.type})", e)
            onAuthError("Error de Google Sign-In (${e.type}): ${e.localizedMessage ?: "verifica tu cuenta Google y Play Services"}")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "No se pudo iniciar sesión con Google. Inténtalo de nuevo.")
        }
    }
}

/**
 * Safely clears Credential Manager state and signs out inside NonCancellable to avoid teardown races.
 */
fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
