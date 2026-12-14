package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.UnknownHostException

data class PlayerAccount(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?
)

fun FirebaseUser.toPlayerAccount(): PlayerAccount = PlayerAccount(
    uid = uid,
    displayName = displayName?.takeIf { it.isNotBlank() }
        ?: email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Driver",
    email = email,
    photoUrl = photoUrl?.toString()
)

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
}

fun launchGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Google Sign-In is not configured in this build. You can Play as Guest.")
        return
    }
    if (!isDeviceOnline(context)) {
        onAuthError("You are offline. Connect to the internet to sign in with Google.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to open Google Sign-In from this screen. Please try again.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration is missing. You can Play as Guest.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
                val result = Firebase.auth.signInWithCredential(firebaseCred).await()
                val user = result.user
                if (user != null) {
                    onAuthSuccess(user)
                } else {
                    onAuthError("Google Sign-In completed without a user profile. Please try again.")
                }
            } else {
                onAuthError("Unexpected sign-in credential received. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials found on device: ${e.message}", e)
            onAuthError("No Google account is available on this device. Add an account or Play as Guest.")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e("Auth", "Credential provider misconfigured", e)
            onAuthError("Google Sign-In is not configured on this device right now.")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e("Auth", "Credential Manager unsupported", e)
            onAuthError("Google Sign-In is unsupported on this device. You can Play as Guest.")
        } catch (e: FirebaseNetworkException) {
            Log.w("Auth", "Network error during Google Sign-In", e)
            onAuthError("Network error while signing in. Check your connection and try again.")
        } catch (e: UnknownHostException) {
            Log.w("Auth", "Offline during Google Sign-In", e)
            onAuthError("You are offline. Check your connection and try again.")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val msg = e.localizedMessage
            onAuthError(
                if (msg != null && (msg.contains("network", ignoreCase = true) || msg.contains("offline", ignoreCase = true))) {
                    "Network error while signing in. Check your connection and try again."
                } else {
                    msg ?: "Google Sign-In failed. Please try again."
                }
            )
        }
    }
}

suspend fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager
): FirebaseUser? {
    if (FirebaseApp.getApps(context).isEmpty()) return null
    Firebase.auth.currentUser?.let { return it }
    if (!isDeviceOnline(context)) return null
    val activity = context.findActivity() ?: return null
    val clientId = resolveDefaultWebClientId(context) ?: return null
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val credential = credentialManager.getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

suspend fun performGoogleSignOut(
    credentialManager: CredentialManager,
    beforeFirebaseSignOut: suspend () -> Unit = {}
) {
    withContext(NonCancellable) {
        try {
            beforeFirebaseSignOut()
        } catch (e: Exception) {
            Log.w("Auth", "Pre-signout cleanup warning: ${e.message}")
        }
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w("Auth", "Failed to clear credential state: ${e.message}")
        } finally {
            runCatching { Firebase.auth.signOut() }
        }
    }
}
