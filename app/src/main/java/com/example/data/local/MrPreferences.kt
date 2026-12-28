package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "gridpulse_prefs")

enum class AppThemeMode(val code: String, val label: String) {
  SYSTEM("SYSTEM", "System"),
  LIGHT("LIGHT", "Light"),
  DARK("DARK", "Dark");

  companion object {
    fun fromCode(code: String?): AppThemeMode =
      entries.firstOrNull { it.code == code } ?: SYSTEM
  }
}

enum class ExportFormat(val code: String, val label: String) {
  XLSX("XLSX", "Excel (.xlsx)"),
  CSV("CSV", "CSV (.csv)");

  companion object {
    fun fromCode(code: String?): ExportFormat =
      entries.firstOrNull { it.code == code } ?: XLSX
  }
}

data class AppSettings(
  val divisionHeading: String = DEFAULT_DIVISION_HEADING,
  val showMrUnderLogo: Boolean = true,
  val requireLocationBeforeSave: Boolean = true,
  val autoCaptureLocation: Boolean = true,
  val requirePhotoForRunning: Boolean = false,
  val showGpsOnCards: Boolean = true,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val defaultExportFormat: ExportFormat = ExportFormat.XLSX
) {
  companion object {
    const val DEFAULT_DIVISION_HEADING = "Barpeta Electrical Sub Division"
  }
}

data class MrCloudSession(
  val loginId: String = "",
  val mrName: String = "",
  val bucketKey: String = "",
  val passwordVerifier: String = ""
) {
  val isLoggedIn: Boolean
    get() = loginId.isNotBlank() && bucketKey.isNotBlank()
}

class MrPreferences(private val context: Context) {
  private val activeMrKey = stringPreferencesKey("active_mr_name")
  private val mrSessionLoginIdKey = stringPreferencesKey("mr_session_login_id")
  private val mrSessionMrNameKey = stringPreferencesKey("mr_session_mr_name")
  private val mrSessionBucketKey = stringPreferencesKey("mr_session_bucket_key")
  private val mrSessionVerifierKey = stringPreferencesKey("mr_session_verifier")
  private val divisionHeadingKey = stringPreferencesKey("division_heading")
  private val showMrUnderLogoKey = booleanPreferencesKey("show_mr_under_logo")
  private val requireLocationKey = booleanPreferencesKey("require_location_before_save")
  private val autoCaptureLocationKey = booleanPreferencesKey("auto_capture_location")
  private val requirePhotoRunningKey = booleanPreferencesKey("require_photo_for_running")
  private val showGpsOnCardsKey = booleanPreferencesKey("show_gps_on_cards")
  private val themeModeKey = stringPreferencesKey("theme_mode")
  private val defaultExportFormatKey = stringPreferencesKey("default_export_format")

  val activeMrName: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[activeMrKey] ?: ""
  }

  val mrCloudSession: Flow<MrCloudSession> = context.dataStore.data.map { prefs ->
    MrCloudSession(
      loginId = prefs[mrSessionLoginIdKey] ?: "",
      mrName = prefs[mrSessionMrNameKey] ?: "",
      bucketKey = prefs[mrSessionBucketKey] ?: "",
      passwordVerifier = prefs[mrSessionVerifierKey] ?: ""
    )
  }

  val appSettings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
    AppSettings(
      divisionHeading = prefs[divisionHeadingKey]?.ifBlank { AppSettings.DEFAULT_DIVISION_HEADING }
        ?: AppSettings.DEFAULT_DIVISION_HEADING,
      showMrUnderLogo = prefs[showMrUnderLogoKey] ?: true,
      requireLocationBeforeSave = prefs[requireLocationKey] ?: true,
      autoCaptureLocation = prefs[autoCaptureLocationKey] ?: true,
      requirePhotoForRunning = prefs[requirePhotoRunningKey] ?: false,
      showGpsOnCards = prefs[showGpsOnCardsKey] ?: true,
      themeMode = AppThemeMode.fromCode(prefs[themeModeKey]),
      defaultExportFormat = ExportFormat.fromCode(prefs[defaultExportFormatKey])
    )
  }

  suspend fun setActiveMrName(name: String) {
    context.dataStore.edit { prefs ->
      prefs[activeMrKey] = name.trim()
    }
  }

  suspend fun saveMrCloudSession(
    loginId: String,
    mrName: String,
    bucketKey: String,
    passwordVerifier: String = ""
  ) {
    context.dataStore.edit { prefs ->
      prefs[mrSessionLoginIdKey] = loginId.trim()
      prefs[mrSessionMrNameKey] = mrName.trim()
      prefs[mrSessionBucketKey] = bucketKey.trim()
      prefs[mrSessionVerifierKey] = passwordVerifier.trim()
      prefs[activeMrKey] = mrName.trim()
    }
  }

  suspend fun clearMrCloudSession() {
    context.dataStore.edit { prefs ->
      prefs.remove(mrSessionLoginIdKey)
      prefs.remove(mrSessionMrNameKey)
      prefs.remove(mrSessionBucketKey)
      prefs.remove(mrSessionVerifierKey)
      prefs.remove(activeMrKey)
    }
  }

  suspend fun setDivisionHeading(heading: String) {
    context.dataStore.edit { prefs ->
      prefs[divisionHeadingKey] = heading.trim()
    }
  }

  suspend fun setShowMrUnderLogo(show: Boolean) {
    context.dataStore.edit { prefs -> prefs[showMrUnderLogoKey] = show }
  }

  suspend fun setRequireLocationBeforeSave(required: Boolean) {
    context.dataStore.edit { prefs -> prefs[requireLocationKey] = required }
  }

  suspend fun setAutoCaptureLocation(auto: Boolean) {
    context.dataStore.edit { prefs -> prefs[autoCaptureLocationKey] = auto }
  }

  suspend fun setRequirePhotoForRunning(required: Boolean) {
    context.dataStore.edit { prefs -> prefs[requirePhotoRunningKey] = required }
  }

  suspend fun setShowGpsOnCards(show: Boolean) {
    context.dataStore.edit { prefs -> prefs[showGpsOnCardsKey] = show }
  }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.dataStore.edit { prefs -> prefs[themeModeKey] = mode.code }
  }

  suspend fun setDefaultExportFormat(format: ExportFormat) {
    context.dataStore.edit { prefs -> prefs[defaultExportFormatKey] = format.code }
  }

  suspend fun resetSettings() {
    context.dataStore.edit { prefs ->
      prefs.remove(divisionHeadingKey)
      prefs.remove(showMrUnderLogoKey)
      prefs.remove(requireLocationKey)
      prefs.remove(autoCaptureLocationKey)
      prefs.remove(requirePhotoRunningKey)
      prefs.remove(showGpsOnCardsKey)
      prefs.remove(themeModeKey)
      prefs.remove(defaultExportFormatKey)
    }
  }
}
