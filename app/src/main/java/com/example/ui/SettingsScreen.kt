package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToDrive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.auth.AuthHelper
import com.example.auth.GoogleAccountSignInResult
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    activity: FragmentActivity,
    prefs: UserPreferences,
    isCloudSignedIn: Boolean,
    driveBusy: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeStyle) -> Unit,
    onDarkModeChange: (DarkModeOption) -> Unit,
    onFontChange: (FontChoice) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onSwipeToDeleteToggle: (Boolean) -> Unit = {},
    onAutoSyncToggle: (Boolean) -> Unit = {},
    onHideHomeAmountsToggle: (Boolean) -> Unit = {},
    onHideScreenshotAmountsToggle: (Boolean) -> Unit = {},
    onHomeBlurLevelChange: (Float) -> Unit = {},
    onOpenCategories: () -> Unit,
    onOpenSavedItems: () -> Unit = {},
    onGoogleSignedIn: (String) -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreCloud: () -> Unit,
    onLinkDriveAutoSyncFile: (Uri) -> Unit,
    onUnlinkDriveAutoSyncFile: () -> Unit,
    onRestoreLinkedDriveFile: () -> Unit,
    onBuildBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onOpenVoice: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = prefs.langEnum()
    val strings = AppStrings.get(lang)
    var signingIn by remember { mutableStateOf(false) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    // Google Sign-In via Firebase + Credential Manager (zero Drive OAuth testing-mode scopes)
    val connectGoogleAccount: () -> Unit = {
        signingIn = true
        scope.launch {
            when (val res = AuthHelper.signInWithGoogle(context)) {
                is GoogleAccountSignInResult.Success -> {
                    onGoogleSignedIn(res.email)
                    onMessage(
                        if (lang == AppLanguage.BN) "গুগল সাইন-ইন সম্পন্ন: ${res.email}"
                        else "Signed in: ${res.email}"
                    )
                }
                is GoogleAccountSignInResult.Cancelled -> Unit
                is GoogleAccountSignInResult.Error -> {
                    onMessage(res.message)
                }
            }
            signingIn = false
        }
    }

    // SAF Link Auto-Sync Google Drive File (persistable URI permission)
    val linkDriveAutoSyncCreateLauncher = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.CreateDocument("application/json") {
            override fun createIntent(ctx: android.content.Context, input: String): Intent {
                return super.createIntent(ctx, input).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        putExtra(
                            DocumentsContract.EXTRA_INITIAL_URI,
                            Uri.parse(GoogleDriveBackupManager.DRIVE_INITIAL_DOC_URI)
                        )
                    }
                }
            }
        }
    ) { uri: Uri? ->
        if (uri != null) {
            onLinkDriveAutoSyncFile(uri)
        }
    }

    val linkDriveExistingFileLauncher = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(ctx: android.content.Context, input: Array<String>): Intent {
                return super.createIntent(ctx, input).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        putExtra(
                            DocumentsContract.EXTRA_INITIAL_URI,
                            Uri.parse(GoogleDriveBackupManager.DRIVE_INITIAL_DOC_URI)
                        )
                    }
                }
            }
        }
    ) { uri: Uri? ->
        if (uri != null) {
            onLinkDriveAutoSyncFile(uri)
        }
    }

    // One-off SAF Save / Restore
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
            override fun createIntent(ctx: android.content.Context, input: String): Intent {
                return super.createIntent(ctx, input).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        putExtra(
                            DocumentsContract.EXTRA_INITIAL_URI,
                            Uri.parse(GoogleDriveBackupManager.DRIVE_INITIAL_DOC_URI)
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

    val headerSubtitle = when {
        isCloudSignedIn && prefs.driveAccountEmail.isNotBlank() ->
            if (lang == AppLanguage.BN) "ক্লাউড সিঙ্ক চালু • ${prefs.driveAccountEmail}"
            else "Cloud Sync Active • ${prefs.driveAccountEmail}"
        prefs.driveAutoSyncUri.isNotBlank() ->
            if (lang == AppLanguage.BN) "ড্রাইভ অটো-ব্যাকআপ যুক্ত • ${prefs.driveAutoSyncLabel}"
            else "Drive Auto-Backup Linked • ${prefs.driveAutoSyncLabel}"
        else ->
            if (lang == AppLanguage.BN) "গুগল সাইন-ইন বা ড্রাইভ ফাইল লিংক করে অটো সিঙ্ক চালু করুন"
            else "Offline-first Room DB • Sign in with Google or link Drive for Auto Sync"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = strings.settingsTitle,
                        style = if (darkSurface) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineMedium.copy(brush = titleBrush),
                        color = if (darkSurface) Color.White else Color.Unspecified,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenCalculator,
                        modifier = Modifier.size(48.dp).testTag("open_calculator_button")
                    ) {
                        Icon(
                            Icons.Default.Calculate,
                            contentDescription = strings.calculatorTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenVoice,
                        modifier = Modifier.size(48.dp).testTag("tab_voice_button_5")
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = strings.voiceCommand,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Cloud & Google Drive Auto Sync Card
        item {
            SettingsCard(title = strings.googleDriveSection, icon = Icons.Default.CloudSync) {
                // Auto-Sync Master Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = strings.autoSyncLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.autoSyncDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.autoSyncEnabled,
                        onCheckedChange = onAutoSyncToggle,
                        modifier = Modifier.testTag("auto_sync_toggle")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Cloud Account Status
                if (isCloudSignedIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = prefs.driveAccountEmail.ifBlank { "Google Cloud Connected" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (prefs.lastCloudSyncAt > 0L) {
                    Text(
                        text = if (lang == AppLanguage.BN) {
                            "সর্বশেষ ক্লাউড সিঙ্ক: ${CurrencyFormatter.formatDateTime(prefs.lastCloudSyncAt, lang)}"
                        } else {
                            "Last Cloud sync: ${CurrencyFormatter.formatDateTime(prefs.lastCloudSyncAt, lang)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (prefs.lastDriveBackupAt > 0L) {
                    Text(
                        text = if (lang == AppLanguage.BN) {
                            "সর্বশেষ ড্রাইভ ব্যাকআপ: ${CurrencyFormatter.formatDateTime(prefs.lastDriveBackupAt, lang)}"
                        } else {
                            "Last Drive backup: ${CurrencyFormatter.formatDateTime(prefs.lastDriveBackupAt, lang)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (driveBusy || signingIn) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }

                // Sign in with Google (Firebase Auth + Firestore Real-Time Auto Sync)
                if (!isCloudSignedIn) {
                    Button(
                        onClick = connectGoogleAccount,
                        enabled = !signingIn && !driveBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("connect_google_drive_button")
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.connectGoogleDrive, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("sync_now_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.syncNow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onRestoreCloud,
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("cloud_restore_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.restoreCloud, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = connectGoogleAccount,
                            enabled = !signingIn,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (lang == AppLanguage.BN) "অ্যাকাউন্ট বদলান" else "Switch Account",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOutGoogle,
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

                // Google Drive Auto-Sync File Link (Persistable SAF URI — No OAuth testing limits!)
                Text(
                    text = if (lang == AppLanguage.BN) {
                        "গুগল ড্রাইভ ফাইল অটো-ব্যাকআপ (যেকোনো অ্যাকাউন্টে কাজ করে):"
                    } else {
                        "Google Drive File Auto-Backup (works on every account):"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (prefs.driveAutoSyncUri.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = prefs.driveAutoSyncLabel.ifBlank { "AmarHishab_AutoSync.json" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onUnlinkDriveAutoSyncFile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (lang == AppLanguage.BN) "আনলিংক" else "Unlink", maxLines = 1)
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onSyncNow,
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("drive_backup_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.backupToDrive, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onRestoreLinkedDriveFile,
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
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { linkDriveAutoSyncCreateLauncher.launch("AmarHishab_AutoSync.json") },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("link_drive_create_button")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (lang == AppLanguage.BN) "নতুন ড্রাইভ ফাইল লিংক" else "Link New Drive File",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { linkDriveExistingFileLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("link_drive_existing_button")
                        ) {
                            Icon(Icons.Default.AddToDrive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (lang == AppLanguage.BN) "আগের ফাইল লিংক" else "Link Existing File",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Direct Drive App Share & One-Tap SAF Save / Restore
                OutlinedButton(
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
                        if (lang == AppLanguage.BN) "গুগল ড্রাইভ অ্যাপে সরাসরি পাঠান" else "Upload Copy to Google Drive App",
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

        // Privacy & Amount Visibility Toggles (Home & Screenshots)
        item {
            SettingsCard(title = strings.privacySection, icon = Icons.Default.VisibilityOff) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = strings.hideHomeAmountsLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.hideHomeAmountsDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.hideHomeAmounts,
                        onCheckedChange = onHideHomeAmountsToggle,
                        modifier = Modifier.testTag("hide_home_amounts_toggle")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = strings.hideScreenshotAmountsLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.hideScreenshotAmountsDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.hideScreenshotAmounts,
                        onCheckedChange = onHideScreenshotAmountsToggle,
                        modifier = Modifier.testTag("hide_screenshot_amounts_toggle")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BlurOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = strings.blurLevelLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.blurLevelDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = if (prefs.homeBlurLevelDp <= 0.5f) strings.blurOffLabel else "${prefs.homeBlurLevelDp.roundToInt()} dp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { onHomeBlurLevelChange((prefs.homeBlurLevelDp - 3f).coerceAtLeast(0f)) },
                        enabled = prefs.homeBlurLevelDp > 0.5f,
                        modifier = Modifier.size(48.dp).testTag("blur_decrease_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = if (lang == AppLanguage.BN) "ব্লার কমান" else "Decrease blur"
                        )
                    }
                    Slider(
                        value = prefs.homeBlurLevelDp.coerceIn(0f, 30f),
                        onValueChange = onHomeBlurLevelChange,
                        valueRange = 0f..30f,
                        steps = 9,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .testTag("home_blur_slider")
                    )
                    FilledTonalIconButton(
                        onClick = { onHomeBlurLevelChange((prefs.homeBlurLevelDp + 3f).coerceAtMost(30f)) },
                        enabled = prefs.homeBlurLevelDp < 29.5f,
                        modifier = Modifier.size(48.dp).testTag("blur_increase_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = if (lang == AppLanguage.BN) "ব্লার বাড়ান" else "Increase blur"
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val blurPresets = if (lang == AppLanguage.BN) {
                        listOf(0f to "বন্ধ", 6f to "হালকা", 12f to "মাঝারি", 21f to "বেশি", 30f to "সর্বোচ্চ")
                    } else {
                        listOf(0f to "Off", 6f to "Light", 12f to "Medium", 21f to "High", 30f to "Max")
                    }
                    blurPresets.forEach { (level, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(prefs.homeBlurLevelDp - level) < 1.6f,
                            onClick = { onHomeBlurLevelChange(level) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("blur_chip_${level.roundToInt()}")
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

        // App Version Card
        item {
            SettingsCard(title = if (lang == AppLanguage.BN) "অ্যাপ সংস্করণ" else "App Version") {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("settings_app_version"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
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
