package com.example.ui

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddToDrive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import com.example.auth.AuthHelper
import com.example.auth.GoogleAccountSignInResult
import com.example.backup.DriveAuthOutcome
import com.example.backup.GoogleDriveBackupManager
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.DarkModeOption
import com.example.model.FontChoice
import com.example.model.ThemeStyle
import com.example.model.UserPreferences
import com.example.ui.theme.isDarkSurface
import com.example.ui.theme.themeSwatchColors
import com.example.ui.theme.toFontFamily
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class DrivePendingOp {
    BACKUP,
    RESTORE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    activity: FragmentActivity,
    prefs: UserPreferences,
    driveBusy: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeStyle) -> Unit,
    onDarkModeChange: (DarkModeOption) -> Unit,
    onFontChange: (FontChoice) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onSwipeToDeleteToggle: (Boolean) -> Unit = {},
    onOpenCategories: () -> Unit,
    onOpenSavedItems: () -> Unit = {},
    onDriveBackupWithToken: (String, String?) -> Unit,
    onDriveRestoreWithToken: (String, String?) -> Unit,
    onDriveConnected: (String) -> Unit,
    onDisconnectDrive: () -> Unit,
    onBuildBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lang = prefs.langEnum()
    val strings = AppStrings.get(lang)
    var pendingDriveOp by remember { mutableStateOf(DrivePendingOp.BACKUP) }
    var signingIn by remember { mutableStateOf(false) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    // 1. Native Android Google Account Picker fallback (never blocked by GCP OAuth testing mode!)
    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME).orEmpty()
            if (pickedEmail.isNotBlank()) {
                onDriveConnected(pickedEmail)
                onMessage(
                    if (lang == AppLanguage.BN) "গুগল অ্যাকাউন্ট যুক্ত হয়েছে: $pickedEmail"
                    else "Google account connected: $pickedEmail"
                )
            }
        }
    }

    val connectGoogleAccount: () -> Unit = {
        signingIn = true
        scope.launch {
            when (val res = AuthHelper.signInWithGoogle(context)) {
                is GoogleAccountSignInResult.Success -> {
                    onDriveConnected(res.email)
                    onMessage(
                        if (lang == AppLanguage.BN) "গুগল অ্যাকাউন্ট যুক্ত হয়েছে: ${res.email}"
                        else "Google account connected: ${res.email}"
                    )
                }
                is GoogleAccountSignInResult.FallbackToAccountPicker -> {
                    try {
                        accountPickerLauncher.launch(AuthHelper.createGoogleAccountPickerIntent())
                    } catch (e: Exception) {
                        onMessage(e.localizedMessage ?: "No Google account found on device.")
                    }
                }
            }
            signingIn = false
        }
    }

    // 2. Direct Drive API OAuth consent resolution
    val handleDriveApiSuccess: (String, String?) -> Unit = { token, email ->
        when (pendingDriveOp) {
            DrivePendingOp.BACKUP -> onDriveBackupWithToken(token, email)
            DrivePendingOp.RESTORE -> onDriveRestoreWithToken(token, email)
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                when (val parsed = GoogleDriveBackupManager.parseConsentResult(context, result.data)) {
                    is DriveAuthOutcome.Authorized -> handleDriveApiSuccess(parsed.accessToken, parsed.email)
                    is DriveAuthOutcome.Error -> onMessage(
                        if (lang == AppLanguage.BN) {
                            "অটো সিঙ্ক ব্লক হয়েছে — উপরের 'ড্রাইভ অ্যাপে সেভ' বা 'ফাইল সেভ / রিস্টোর' ব্যবহার করুন।"
                        } else {
                            "Direct Drive API blocked for testing — use 'Save to Drive App' or 'Save to Drive / File' above."
                        }
                    )
                    is DriveAuthOutcome.NeedsConsent -> onMessage("Additional Google Drive approval needed.")
                }
            }
        } else {
            onMessage(
                if (lang == AppLanguage.BN) {
                    "গুগল টেস্ট মোডের কারণে সরাসরি সিঙ্ক বাতিল হয়েছে — উপরের 'ড্রাইভ অ্যাপে সেভ' ব্যবহার করুন।"
                } else {
                    "Google Drive OAuth is in testing mode — use 'Save to Drive App' or 'Save / Pick via Drive' above (works on all accounts)."
                }
            )
        }
    }

    val runDriveApiAction: (DrivePendingOp) -> Unit = { op ->
        pendingDriveOp = op
        scope.launch {
            val emailHint = prefs.driveAccountEmail.takeIf { it.contains("@") }
            when (val outcome = GoogleDriveBackupManager.authorizeDrive(activity, emailHint)) {
                is DriveAuthOutcome.Authorized -> handleDriveApiSuccess(outcome.accessToken, outcome.email)
                is DriveAuthOutcome.NeedsConsent -> {
                    val req = IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    driveConsentLauncher.launch(req)
                }
                is DriveAuthOutcome.Error -> onMessage(outcome.message)
            }
        }
    }

    // 3. SAF Save / Restore (Google Drive DocumentsProvider & Device Storage — zero OAuth testing limits!)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onMessage(if (lang == AppLanguage.BN) "ব্যাকআপ সফলভাবে সেভ হয়েছে!" else "Backup saved successfully!")
            } catch (e: Exception) {
                onMessage(e.localizedMessage ?: "Backup failed")
            }
        }
    }

    val saveToDrivePickerLauncher = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.CreateDocument("application/json") {
            override fun createIntent(context: android.content.Context, input: String): Intent {
                return super.createIntent(context, input).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        putExtra(
                            DocumentsContract.EXTRA_INITIAL_URI,
                            Uri.parse("content://com.google.android.apps.docs.storage/document/acc%3D1")
                        )
                    }
                }
            }
        }
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onMessage(if (lang == AppLanguage.BN) "ব্যাকআপ ড্রাইভে/ডিভাইসে সেভ হয়েছে!" else "Backup saved to selected Drive / storage!")
            } catch (e: Exception) {
                onMessage(e.localizedMessage ?: "Backup failed")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    onRestoreBackupJson(content)
                }
            } catch (e: Exception) {
                onMessage(e.localizedMessage ?: "Restore failed")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .hideKeyboardOnScroll(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.settingsTitle,
                style = if (darkSurface) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineMedium.copy(brush = titleBrush),
                color = if (darkSurface) Color.White else Color.Unspecified,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (prefs.driveAccountEmail.isNotBlank()) {
                    "Google: ${prefs.driveAccountEmail}"
                } else {
                    if (lang == AppLanguage.BN) "অফলাইন মোড • গুগল ড্রাইভ বা ফাইলে ব্যাকআপ নিন" else "Offline-First Room Database • Backup to Google Drive or Device"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Google Account & Google Drive Backup System (Zero "Being Tested" Block)
        item {
            SettingsCard(title = strings.googleDriveSection, icon = Icons.Default.AddToDrive) {
                if (prefs.driveAccountEmail.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            prefs.driveAccountEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (prefs.lastDriveBackupAt > 0L) {
                    Text(
                        "Last Drive sync: ${CurrencyFormatter.formatDateTime(prefs.lastDriveBackupAt, lang)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Google Account Connect / Switch / Disconnect
                if (prefs.driveAccountEmail.isBlank()) {
                    OutlinedButton(
                        onClick = connectGoogleAccount,
                        enabled = !signingIn,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("connect_google_drive_button")
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (lang == AppLanguage.BN) "গুগল অ্যাকাউন্ট যুক্ত করুন" else "Sign in / Link Google Account",
                            maxLines = 1
                        )
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = connectGoogleAccount,
                            enabled = !signingIn,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (lang == AppLanguage.BN) "অ্যাকাউন্ট বদলান" else "Switch Account", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                AuthHelper.clearCredentialState(credentialManager, scope)
                                onDisconnectDrive()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("disconnect_drive_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.disconnectDrive, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Instant Google Drive Upload & Restore (Works on every Google account without OAuth testing restrictions)
                Text(
                    text = if (lang == AppLanguage.BN) {
                        "সব গুগল অ্যাকাউন্টে সরাসরি ড্রাইভ ব্যাকআপ ও রিস্টোর:"
                    } else {
                        "Instant Google Drive Backup & Restore (all Google accounts):"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        val json = onBuildBackupJson()
                        val fileName = "AmarHishab_Backup_${System.currentTimeMillis()}.json"
                        ExportManager.shareToGoogleDriveApp(context, fileName, json)
                            .onFailure { onMessage(it.localizedMessage ?: "Could not open Google Drive") }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("drive_app_upload_button")
                ) {
                    Icon(Icons.Default.AddToDrive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (lang == AppLanguage.BN) "গুগল ড্রাইভ অ্যাপে সরাসরি সেভ করুন" else "Upload to Google Drive App",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { saveToDrivePickerLauncher.launch("AmarHishab_Backup_${System.currentTimeMillis()}.json") },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("drive_picker_save_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (lang == AppLanguage.BN) "ড্রাইভ পিকার সেভ" else "Save via Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("drive_picker_restore_button")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (lang == AppLanguage.BN) "ড্রাইভ থেকে রিস্টোর" else "Pick from Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = if (lang == AppLanguage.BN) "অটো ড্রাইভ সিঙ্ক (অনুমোদিত টেস্টার অ্যাকাউন্ট):" else "Direct Drive API Sync (approved tester accounts):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (driveBusy || signingIn) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { runDriveApiAction(DrivePendingOp.BACKUP) },
                        enabled = !driveBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("drive_backup_button")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.backupToDrive, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { runDriveApiAction(DrivePendingOp.RESTORE) },
                        enabled = !driveBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("drive_restore_button")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.restoreFromDrive, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Device / Offline File Backup
        item {
            SettingsCard(title = strings.backupSection, icon = Icons.Default.Backup) {
                if (prefs.lastBackupAt > 0L) {
                    Text(
                        "Last export: ${CurrencyFormatter.formatDateTime(prefs.lastBackupAt, lang)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBackupLauncher.launch("AmarHishab_Backup_${System.currentTimeMillis()}.json") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.offlineBackupExport, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.offlineBackupRestore, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Category & Saved Items Management
        item {
            SettingsCard(title = strings.categoriesSection, icon = Icons.Default.Category) {
                OutlinedButton(
                    onClick = onOpenCategories,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_manage_categories_button")
                ) {
                    Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.manageCategories)
                }
            }
        }

        item {
            SettingsCard(title = strings.savedItemsSection, icon = Icons.Default.BookmarkAdd) {
                OutlinedButton(
                    onClick = onOpenSavedItems,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_manage_items_button")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.manageSavedItems)
                }
            }
        }

        // Language
        item {
            SettingsCard(title = strings.languageLabel) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { option ->
                        FilterChip(
                            selected = lang == option,
                            onClick = { onLanguageChange(option) },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("settings_lang_${option.code}")
                        )
                    }
                }
            }
        }

        // Font Family & Font Size Control
        item {
            SettingsCard(title = strings.fontLabel, icon = Icons.Default.FontDownload) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontChoice.entries.forEach { font ->
                        FilterChip(
                            selected = prefs.fontEnum() == font,
                            onClick = { onFontChange(font) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.BN) font.labelBn else font.labelEn,
                                    fontFamily = font.toFontFamily(),
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FormatSize, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.fontSizeLabel, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        text = "${(prefs.fontScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = prefs.fontScale.coerceIn(0.85f, 1.35f),
                    onValueChange = onFontScaleChange,
                    valueRange = 0.85f..1.35f,
                    steps = 9,
                    modifier = Modifier.testTag("font_scale_slider")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.88f to "S", 1.0f to "M", 1.15f to "L", 1.30f to "XL").forEach { (scale, tag) ->
                        FilterChip(
                            selected = kotlin.math.abs(prefs.fontScale - scale) < 0.04f,
                            onClick = { onFontScaleChange(scale) },
                            label = { Text(tag) },
                            modifier = Modifier.testTag("font_size_chip_$tag")
                        )
                    }
                }
            }
        }

        // Scenic & Colorful Matte Themes + Dark Mode
        item {
            SettingsCard(title = strings.themeLabel, icon = Icons.Default.Palette) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeStyle.entries.forEach { style ->
                        val swatches = themeSwatchColors(style)
                        FilterChip(
                            selected = prefs.themeEnum() == style,
                            onClick = { onThemeChange(style) },
                            leadingIcon = {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    swatches.forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                        )
                                    }
                                }
                            },
                            label = { Text(if (lang == AppLanguage.BN) style.labelBn else style.labelEn, maxLines = 1) },
                            modifier = Modifier.testTag("theme_chip_${style.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(strings.darkModeLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DarkModeOption.entries.forEach { dm ->
                        FilterChip(
                            selected = prefs.darkModeEnum() == dm,
                            onClick = { onDarkModeChange(dm) },
                            label = { Text(if (lang == AppLanguage.BN) dm.labelBn else dm.labelEn, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // Multi-Currency Auto-Convert
        item {
            SettingsCard(title = strings.currencyLabel) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyCode.entries.forEach { curr ->
                        FilterChip(
                            selected = prefs.currencyEnum() == curr,
                            onClick = { onCurrencyChange(curr) },
                            label = { Text("${curr.symbol} ${curr.code}", maxLines = 1) }
                        )
                    }
                }
            }
        }

        // Swipe-to-Delete Gesture Toggle
        item {
            SettingsCard(title = strings.swipeToDeleteLabel, icon = Icons.Default.SwipeLeft) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.swipeToDeleteDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = prefs.swipeToDeleteEnabled,
                        onCheckedChange = onSwipeToDeleteToggle,
                        modifier = Modifier.testTag("swipe_to_delete_toggle")
                    )
                }
            }
        }

        // Biometric Lock
        item {
            SettingsCard(title = strings.biometricLock, icon = Icons.Default.Fingerprint) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (lang == AppLanguage.BN) "অ্যাপ খোলার সময় বায়োমেট্রিক লক" else "Require Fingerprint / Face to open app",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = prefs.biometricEnabled,
                        onCheckedChange = onBiometricToggle,
                        modifier = Modifier.testTag("biometric_toggle")
                    )
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
