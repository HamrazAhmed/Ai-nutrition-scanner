package com.example.data.remote

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.SecureRandom
import kotlin.coroutines.resume

data class GoogleSignInProfile(
    val email: String,
    val displayName: String,
    val photoUrl: String?
)

sealed class SignInOutcome {
    data class Success(val profile: GoogleSignInProfile) : SignInOutcome()
    object Cancelled : SignInOutcome()
    object NoGoogleAccountOnDevice : SignInOutcome()
    data class Failure(val message: String) : SignInOutcome()
}

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

object GoogleAuthHelper {

    private fun generateNonce(byteLength: Int = 24): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING
        )
    }

    suspend fun signInWithGoogle(
        activityContext: Context,
        webClientId: String
    ): SignInOutcome {
        if (webClientId.isBlank() || webClientId.startsWith("YOUR_GOOGLE_WEB_CLIENT_ID")) {
            return SignInOutcome.Failure("Google Web Client ID not configured. Set default_web_client_id in strings.xml or use Local Mode.")
        }
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .setNonce(generateNonce())
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                SignInOutcome.Success(
                    GoogleSignInProfile(
                        email = googleCred.id,
                        displayName = googleCred.displayName ?: googleCred.id.substringBefore("@"),
                        photoUrl = googleCred.profilePictureUri?.toString()
                    )
                )
            } else {
                SignInOutcome.Failure("Unexpected credential type returned")
            }
        } catch (e: GetCredentialCancellationException) {
            SignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            SignInOutcome.NoGoogleAccountOnDevice
        } catch (e: Exception) {
            SignInOutcome.Failure(e.localizedMessage ?: "Google Sign-In unavailable")
        }
    }

    suspend fun clearSignInSession(context: Context) {
        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Safe to ignore if no active provider session exists
        }
    }

    suspend fun authorizeGoogleDrive(activity: Activity): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val requestedScopes = listOf(
                Scope(GoogleDriveBackupClient.DRIVE_FILE_SCOPE),
                Scope(GoogleDriveBackupClient.USERINFO_EMAIL_SCOPE),
                Scope(GoogleDriveBackupClient.USERINFO_PROFILE_SCOPE)
            )
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(requestedScopes)
                .build()

            Identity.getAuthorizationClient(activity)
                .authorize(authRequest)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val pendingIntent = result.pendingIntent
                    val accessToken = result.accessToken
                    when {
                        result.hasResolution() && pendingIntent != null -> {
                            cont.resume(DriveAuthOutcome.NeedsResolution(pendingIntent))
                        }
                        !accessToken.isNullOrBlank() -> {
                            cont.resume(DriveAuthOutcome.Authorized(accessToken))
                        }
                        else -> {
                            cont.resume(DriveAuthOutcome.Error("No access token returned by Google Authorization"))
                        }
                    }
                }
                .addOnFailureListener { e ->
                    if (!cont.isActive) return@addOnFailureListener
                    cont.resume(DriveAuthOutcome.Error(e.localizedMessage ?: "Google Drive authorization failed"))
                }
        }

    fun extractAccessTokenFromIntent(context: Context, data: Intent?): String? {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            result.accessToken
        } catch (e: Exception) {
            null
        }
    }
}
