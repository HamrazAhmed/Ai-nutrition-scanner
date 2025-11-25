package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.remote.DriveAuthOutcome
import com.example.data.remote.GoogleAuthHelper
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.DietPlanScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManualEntryScreen
import com.example.ui.screens.OcrReviewScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.Screen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation(viewModel: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val userPreferences by viewModel.userPreferences.collectAsState()

    LaunchedEffect(currentUser?.isSignedIn, userPreferences.autoDriveBackup, userPreferences.driveAccountEmail) {
        if (currentUser?.isSignedIn == true &&
            userPreferences.autoDriveBackup &&
            !userPreferences.driveAccountEmail.isNullOrBlank() &&
            viewModel.getCachedDriveToken() == null
        ) {
            var curCtx: Context? = context
            var activity: Activity? = null
            while (curCtx != null) {
                if (curCtx is Activity) {
                    activity = curCtx
                    break
                }
                curCtx = (curCtx as? ContextWrapper)?.baseContext
            }
            if (activity != null) {
                val auth = GoogleAuthHelper.authorizeGoogleDrive(activity)
                if (auth is DriveAuthOutcome.Authorized) {
                    viewModel.onDriveAccessTokenObtained(
                        accessToken = auth.accessToken,
                        triggerPushNow = false
                    )
                }
            }
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    // Handle Android system back gesture / back button
    when (currentScreen) {
        is Screen.ProductDetail,
        is Screen.OcrReview,
        is Screen.ManualEntry,
        is Screen.Compare,
        is Screen.Settings,
        is Screen.Onboarding -> {
            BackHandler {
                viewModel.navigateBack()
            }
        }
        else -> {
            // Default handling on root screens
        }
    }

    when (val screen = currentScreen) {
        is Screen.Welcome -> WelcomeScreen(viewModel)
        is Screen.Onboarding -> OnboardingScreen(viewModel)
        is Screen.AppLock -> AppLockScreen(viewModel)
        is Screen.Home -> HomeScreen(viewModel)
        is Screen.Scan -> ScanScreen(viewModel)
        is Screen.DietPlan -> DietPlanScreen(viewModel)
        is Screen.History -> HistoryScreen(viewModel)
        is Screen.Saved -> SavedScreen(viewModel)
        is Screen.ProductDetail -> ProductDetailScreen(screen.productId, viewModel)
        is Screen.OcrReview -> OcrReviewScreen(viewModel)
        is Screen.ManualEntry -> ManualEntryScreen(viewModel)
        is Screen.Compare -> CompareScreen(viewModel)
        is Screen.Settings -> SettingsScreen(viewModel)
    }
}
