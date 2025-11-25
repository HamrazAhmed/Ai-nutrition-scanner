package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.DriveAuthOutcome
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.SignInOutcome
import com.example.ui.components.AppHeader
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Context.findActivityForSettings(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForSettings()
    else -> null
}

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val user by viewModel.currentUser.collectAsState()
    val prefs by viewModel.userPreferences.collectAsState()
    val isDriveSyncing by viewModel.isDriveSyncing.collectAsState()
    val hasDriveSessionToken by viewModel.hasDriveSessionToken.collectAsState()

    var showPinDialog by remember { mutableStateOf(false) }
    var newPinText by remember { mutableStateOf("") }

    var showBackupDialog by remember { mutableStateOf(false) }
    var generatedBackupString by remember { mutableStateOf<String?>(null) }

    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreInputText by remember { mutableStateOf("") }

    var pendingDriveRestore by remember { mutableStateOf(false) }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val token = GoogleAuthHelper.extractAccessTokenFromIntent(context, result.data)
        if (!token.isNullOrBlank()) {
            viewModel.onDriveAccessTokenObtained(
                accessToken = token,
                triggerPushNow = !pendingDriveRestore,
                isRestore = pendingDriveRestore
            )
        } else {
            viewModel.showMessage("Google Drive authorization was not completed")
        }
        pendingDriveRestore = false
    }

    fun startDriveAction(isRestore: Boolean) {
        val activity = context.findActivityForSettings()
        if (activity == null) {
            viewModel.showMessage("Unable to open Google Drive authorization")
            return
        }
        val cached = viewModel.getCachedDriveToken()
        if (!cached.isNullOrBlank()) {
            if (isRestore) viewModel.restoreFromGoogleDrive(cached)
            else viewModel.pushToGoogleDrive(cached)
            return
        }

        pendingDriveRestore = isRestore
        scope.launch {
            // If user entered via Local Mode, sign in via Credential Manager first if possible
            if (user?.email == "Local Device Only" || prefs.driveAccountEmail.isNullOrBlank()) {
                val webClientId = context.getString(R.string.default_web_client_id)
                when (val signIn = GoogleAuthHelper.signInWithGoogle(activity, webClientId)) {
                    is SignInOutcome.Success -> {
                        viewModel.completeGoogleSignIn(
                            email = signIn.profile.email,
                            displayName = signIn.profile.displayName,
                            photoUrl = signIn.profile.photoUrl,
                            navigateAfterSignIn = false
                        )
                    }
                    is SignInOutcome.Cancelled -> {
                        pendingDriveRestore = false
                        viewModel.showMessage("Google Sign-In cancelled")
                        return@launch
                    }
                    else -> {
                        // Proceed to AuthorizationClient which can still prompt account/scope selection
                    }
                }
            }

            when (val outcome = GoogleAuthHelper.authorizeGoogleDrive(activity)) {
                is DriveAuthOutcome.Authorized -> {
                    pendingDriveRestore = false
                    viewModel.onDriveAccessTokenObtained(
                        accessToken = outcome.accessToken,
                        triggerPushNow = !isRestore,
                        isRestore = isRestore
                    )
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    driveAuthLauncher.launch(
                        IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    )
                }
                is DriveAuthOutcome.Error -> {
                    pendingDriveRestore = false
                    viewModel.showMessage(outcome.message)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            AppHeader(
                title = "Settings",
                canNavigateBack = true,
                onBackClick = { viewModel.navigateBack() }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Account Section
            item {
                Text(
                    text = "Account & Google Drive",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user?.displayName ?: "Guest User",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = prefs.driveAccountEmail ?: user?.email ?: "Local Device Only",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (hasDriveSessionToken || !prefs.driveAccountEmail.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CloudDone,
                                            contentDescription = "Drive Connected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Drive",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (prefs.driveAccountEmail.isNullOrBlank() || user?.email == "Local Device Only") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { startDriveAction(isRestore = false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("connect_google_drive_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connect Google Account & Drive")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.signOut() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // Nutrition Preferences Section
            item {
                Text(
                    text = "Nutrition Preferences",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Primary Goal",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val goals = listOf("Higher Protein", "Lower Sugar", "Lower Sodium", "Weight Management", "General Awareness")
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            goals.forEach { g ->
                                FilterChip(
                                    selected = prefs.goal == g,
                                    onClick = { viewModel.updateGoal(g) },
                                    label = { Text(g) }
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        Text(
                            text = "Dietary Preferences",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val diets = listOf("Vegetarian", "Vegan", "Halal", "Gluten-Free", "Dairy-Free")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            diets.take(3).forEach { d ->
                                val isChecked = prefs.dietaryPreferences.contains(d)
                                FilterChip(
                                    selected = isChecked,
                                    onClick = {
                                        val updated = if (isChecked) prefs.dietaryPreferences - d else prefs.dietaryPreferences + d
                                        viewModel.updateDietaryPreferences(updated)
                                    },
                                    label = { Text(d) }
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        Text(
                            text = "Allergies to Highlight",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "We will highlight potential allergens detected in ingredients.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val commonAllergies = listOf("Milk", "Eggs", "Peanuts", "Tree Nuts", "Wheat", "Soy", "Fish", "Shellfish", "Sesame")
                        Column {
                            commonAllergies.chunked(3).forEach { rowList ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowList.forEach { allergy ->
                                        val hasAllergy = prefs.allergies.contains(allergy)
                                        FilterChip(
                                            selected = hasAllergy,
                                            onClick = {
                                                val updated = if (hasAllergy) prefs.allergies - allergy else prefs.allergies + allergy
                                                viewModel.updateAllergies(updated)
                                            },
                                            label = { Text(allergy) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Privacy & App Lock Section
            item {
                Text(
                    text = "Privacy & App Lock",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PIN App Lock",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Require 4-digit PIN when opening app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.isAppLockEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        showPinDialog = true
                                    } else {
                                        viewModel.setAppLock(false)
                                    }
                                },
                                modifier = Modifier.testTag("app_lock_switch")
                            )
                        }
                    }
                }
            }

            // Encrypted Backup & Google Drive Sync Section
            item {
                Text(
                    text = "Backup & Google Drive Sync",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Dual Storage: Local Room + Google Drive",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val fmt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
                        Text(
                            text = if (prefs.lastDriveBackupTime > 0) {
                                "Google Drive Sync: ${fmt.format(Date(prefs.lastDriveBackupTime))}"
                            } else {
                                "Google Drive Sync: Not synced yet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (prefs.lastBackupTime > 0) {
                                "Local Snapshot: ${fmt.format(Date(prefs.lastBackupTime))}"
                            } else {
                                "Local Snapshot: Active in Room DB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Push to Google Drive",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                                Text(
                                    text = "Automatically sync scans & diet plans after saving locally",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.autoDriveBackup,
                                onCheckedChange = { viewModel.setAutoDriveBackup(it) },
                                modifier = Modifier.testTag("auto_drive_backup_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { startDriveAction(isRestore = false) },
                                enabled = !isDriveSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_drive_now_button")
                            ) {
                                if (isDriveSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Push to Drive")
                            }

                            OutlinedButton(
                                onClick = { startDriveAction(isRestore = true) },
                                enabled = !isDriveSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("restore_drive_button")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Drive Restore")
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.exportBackup { enc ->
                                        generatedBackupString = enc
                                        showBackupDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("backup_now_button")
                            ) {
                                Text("Local Encrypted Copy")
                            }
                            TextButton(
                                onClick = { showRestoreDialog = true },
                                modifier = Modifier.testTag("restore_backup_button")
                            ) {
                                Text("Paste Local Backup")
                            }
                        }
                    }
                }
            }

            // About & Non-Medical Disclaimer
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "About & Disclaimer",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "AI Nutrition Scanner is an educational wellness and nutrition information tool. Data is saved locally on your device and optionally synced as an encrypted JSON backup (ai_nutrition_scanner_backup.json) to your signed-in Google Drive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Version 1.0 • Android MVP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit PIN") },
            text = {
                Column {
                    Text("Enter a 4-digit PIN to lock the app upon launch.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPinText,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPinText = it },
                        label = { Text("4-digit PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPinText.length == 4) {
                            viewModel.setAppLock(true, newPinText)
                            showPinDialog = false
                            newPinText = ""
                        }
                    },
                    enabled = newPinText.length == 4
                ) {
                    Text("Enable Lock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBackupDialog && generatedBackupString != null) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Local Encrypted Backup Ready") },
            text = {
                Column {
                    Text("Your products, scan history, diet plans, and preferences have been encrypted with AES-256 GCM:")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = generatedBackupString!!.take(80) + "... [Encrypted Payload]",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showBackupDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore From Local Backup") },
            text = {
                Column {
                    Text("Paste your encrypted backup package below to restore products, scan history & diet plans:")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = restoreInputText,
                        onValueChange = { restoreInputText = it },
                        placeholder = { Text("Encrypted backup payload...") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreBackup(restoreInputText) { success ->
                            if (success) showRestoreDialog = false
                        }
                    },
                    enabled = restoreInputText.isNotBlank()
                ) {
                    Text("Validate & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
