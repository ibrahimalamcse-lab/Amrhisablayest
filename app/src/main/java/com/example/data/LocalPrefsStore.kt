package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.DarkModeOption
import com.example.model.FontChoice
import com.example.model.ThemeStyle
import com.example.model.UserPreferences
import com.example.model.enumSafe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "amar_hishab_prefs")

class LocalPrefsStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val CURRENCY = stringPreferencesKey("currency")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val SWIPE_TO_DELETE = booleanPreferencesKey("swipe_to_delete_enabled")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync_enabled")
        val HIDE_HOME_AMOUNTS = booleanPreferencesKey("hide_home_amounts")
        val HIDE_SCREENSHOT_AMOUNTS = booleanPreferencesKey("hide_screenshot_amounts")
        val HOME_BLUR_LEVEL = floatPreferencesKey("home_blur_level_dp")
        val DRIVE_EMAIL = stringPreferencesKey("drive_account_email")
        val DRIVE_AUTO_SYNC_URI = stringPreferencesKey("drive_auto_sync_uri")
        val DRIVE_AUTO_SYNC_LABEL = stringPreferencesKey("drive_auto_sync_label")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_DRIVE_BACKUP_AT = longPreferencesKey("last_drive_backup_at")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
    }

    val localPrefsFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            language = enumSafe(prefs[Keys.LANGUAGE], AppLanguage.EN).name,
            themeStyle = enumSafe(prefs[Keys.THEME_STYLE], ThemeStyle.EMERALD).name,
            darkMode = enumSafe(prefs[Keys.DARK_MODE], DarkModeOption.SYSTEM).name,
            fontChoice = enumSafe(prefs[Keys.FONT_CHOICE], FontChoice.PLUS_JAKARTA).name,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f),
            currency = enumSafe(prefs[Keys.CURRENCY], CurrencyCode.BDT).name,
            biometricEnabled = prefs[Keys.BIOMETRIC] ?: false,
            swipeToDeleteEnabled = prefs[Keys.SWIPE_TO_DELETE] ?: true,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true,
            hideHomeAmounts = prefs[Keys.HIDE_HOME_AMOUNTS] ?: false,
            hideScreenshotAmounts = prefs[Keys.HIDE_SCREENSHOT_AMOUNTS] ?: false,
            homeBlurLevelDp = (prefs[Keys.HOME_BLUR_LEVEL] ?: 12f).coerceIn(0f, 30f),
            driveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
            driveAutoSyncUri = prefs[Keys.DRIVE_AUTO_SYNC_URI] ?: "",
            driveAutoSyncLabel = prefs[Keys.DRIVE_AUTO_SYNC_LABEL] ?: "",
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            lastDriveBackupAt = prefs[Keys.LAST_DRIVE_BACKUP_AT] ?: 0L,
            lastCloudSyncAt = prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L
        )
    }

    suspend fun save(prefs: UserPreferences) {
        context.dataStore.edit { store ->
            store[Keys.LANGUAGE] = prefs.language
            store[Keys.THEME_STYLE] = prefs.themeStyle
            store[Keys.DARK_MODE] = prefs.darkMode
            store[Keys.FONT_CHOICE] = prefs.fontChoice
            store[Keys.FONT_SCALE] = prefs.fontScale.coerceIn(0.85f, 1.35f)
            store[Keys.CURRENCY] = prefs.currency
            store[Keys.BIOMETRIC] = prefs.biometricEnabled
            store[Keys.SWIPE_TO_DELETE] = prefs.swipeToDeleteEnabled
            store[Keys.AUTO_SYNC] = prefs.autoSyncEnabled
            store[Keys.HIDE_HOME_AMOUNTS] = prefs.hideHomeAmounts
            store[Keys.HIDE_SCREENSHOT_AMOUNTS] = prefs.hideScreenshotAmounts
            store[Keys.HOME_BLUR_LEVEL] = prefs.homeBlurLevelDp.coerceIn(0f, 30f)
            store[Keys.DRIVE_EMAIL] = prefs.driveAccountEmail.trim()
            store[Keys.DRIVE_AUTO_SYNC_URI] = prefs.driveAutoSyncUri
            store[Keys.DRIVE_AUTO_SYNC_LABEL] = prefs.driveAutoSyncLabel
            store[Keys.LAST_BACKUP_AT] = prefs.lastBackupAt
            store[Keys.LAST_DRIVE_BACKUP_AT] = prefs.lastDriveBackupAt
            store[Keys.LAST_CLOUD_SYNC_AT] = prefs.lastCloudSyncAt
        }
    }

    fun updateWidgetCache(
        incomeFormatted: String,
        expenseFormatted: String,
        savingsFormatted: String,
        lang: AppLanguage
    ) {
        val sp = context.getSharedPreferences("amar_hishab_widget", Context.MODE_PRIVATE)
        sp.edit()
            .putString("income", incomeFormatted)
            .putString("expense", expenseFormatted)
            .putString("savings", savingsFormatted)
            .putString("lang", lang.name)
            .apply()
    }
}
