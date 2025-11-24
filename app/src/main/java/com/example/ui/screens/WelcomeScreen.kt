package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.DriveAuthOutcome
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.SignInOutcome
import com.example.ui.theme.Emerald30
import com.example.ui.theme.Emerald40
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun WelcomeScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        isSigningIn = false
        val token = GoogleAuthHelper.extractAccessTokenFromIntent(context, activityResult.data)
        if (!token.isNullOrBlank()) {
            viewModel.onDriveAccessTokenObtained(
                accessToken = token,
                triggerPushNow = true,
                navigateToOnboardingIfWelcome = true
            )
        } else {
            viewModel.showMessage("Signed in locally. You can grant Google Drive backup access in Settings anytime.")
            viewModel.navigateTo(com.example.ui.viewmodel.Screen.Onboarding)
        }
    }

    fun launchDriveAuthorization(activity: Activity) {
        scope.launch {
            when (val authOutcome = GoogleAuthHelper.authorizeGoogleDrive(activity)) {
                is DriveAuthOutcome.Authorized -> {
                    isSigningIn = false
                    viewModel.onDriveAccessTokenObtained(
                        accessToken = authOutcome.accessToken,
                        triggerPushNow = true,
                        navigateToOnboardingIfWelcome = true
                    )
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(authOutcome.pendingIntent.intentSender).build()
                    )
                }
                is DriveAuthOutcome.Error -> {
                    isSigningIn = false
                    viewModel.showMessage("Signed in. Drive sync can be enabled in Settings: ${authOutcome.message}")
                    viewModel.navigateTo(com.example.ui.viewmodel.Screen.Onboarding)
                }
            }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Emerald40, Emerald30)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = "App Logo",
                        tint = Color.White,
                        modifier = Modifier.size(50.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "AI Nutrition Scanner",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Scan foods, plan meals, and back up locally + to your Google Drive.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        FeatureRow("Instant Barcode & Label Scanning", "Read Nutrition Facts, macro pie charts, and ingredients.")
                        FeatureRow("AI Diet Planner & Schedule", "Create meal sequences manually or by AI with times & quantities.")
                        FeatureRow("Local + Google Drive Backup", "Fast offline Room storage with AES-256 encrypted Drive sync.")
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity == null) {
                            viewModel.showMessage("Activity unavailable for Google Sign-In")
                            return@Button
                        }
                        isSigningIn = true
                        scope.launch {
                            val webClientId = context.getString(R.string.default_web_client_id)
                            when (val outcome = GoogleAuthHelper.signInWithGoogle(activity, webClientId)) {
                                is SignInOutcome.Success -> {
                                    viewModel.completeGoogleSignIn(
                                        email = outcome.profile.email,
                                        displayName = outcome.profile.displayName,
                                        photoUrl = outcome.profile.photoUrl,
                                        navigateAfterSignIn = false
                                    )
                                    launchDriveAuthorization(activity)
                                }
                                is SignInOutcome.NoGoogleAccountOnDevice -> {
                                    // Try AuthorizationClient directly in case Play Services prompts account/consent
                                    launchDriveAuthorization(activity)
                                }
                                is SignInOutcome.Cancelled -> {
                                    isSigningIn = false
                                    viewModel.showMessage("Google Sign-In cancelled")
                                }
                                is SignInOutcome.Failure -> {
                                    isSigningIn = false
                                    viewModel.showMessage(outcome.message)
                                }
                            }
                        }
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald40)
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = if (isSigningIn) "Connecting Google & Drive..." else "Continue with Google & Drive",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { viewModel.continueOfflineLocalMode() },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("continue_local_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Continue Locally (No Cloud Sync)")
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Non-medical wellness tool. Local Room DB + optional Google Drive backup.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FeatureRow(title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = Emerald40,
            modifier = Modifier
                .size(20.dp)
                .padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
