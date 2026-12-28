package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.AppThemeMode
import com.example.data.local.ExportFormat
import com.example.ui.viewmodel.FieldVisitUiState

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.data.remote.isValidMrLoginId
import com.example.data.remote.normalizeMrLoginId

@Composable
fun SettingsScreen(
  uiState: FieldVisitUiState,
  onSaveDivisionHeading: (String) -> Unit,
  onEditMrClick: () -> Unit,
  onToggleShowMrUnderLogo: (Boolean) -> Unit,
  onToggleRequireLocation: (Boolean) -> Unit,
  onToggleAutoCaptureLocation: (Boolean) -> Unit,
  onToggleRequirePhotoForRunning: (Boolean) -> Unit,
  onToggleShowGpsOnCards: (Boolean) -> Unit,
  onThemeModeChange: (AppThemeMode) -> Unit,
  onDefaultExportFormatChange: (ExportFormat) -> Unit,
  onResetDefaults: () -> Unit,
  onSyncAllCloudClick: () -> Unit,
  onUpdateOwnMrCredentials: (targetLoginId: String, mrName: String, newPassword: String, onDone: () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
  onManageMasterGmailsClick: () -> Unit = {},
  onLogoutMrSessionClick: () -> Unit,
  onSignOutClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val settings = uiState.appSettings
  var headingInput by remember(settings.divisionHeading) { mutableStateOf(settings.divisionHeading) }
  var showChangeMrCredentialsDialog by remember { mutableStateOf(false) }
  val activeMr = uiState.activeMrSessionName.ifBlank { uiState.mrNames.firstOrNull().orEmpty() }

  LaunchedEffect(settings.divisionHeading) {
    headingInput = settings.divisionHeading
  }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxSize()
  ) {
    // 0. Online Cloud Account & Sync
    item {
      SettingsGroupCard(
        title = "Cloud Account & Multi-MR Sync",
        icon = Icons.Default.CloudSync
      ) {
        Text(
          text = uiState.currentUserDisplayName.ifBlank { "Google Account" },
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = uiState.currentUserEmail.ifBlank { "Signed in" },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = if (uiState.isMasterReviewer) {
            "Role: Master Reviewer • ${uiState.masterCloudResponses.size} total MR responses in Cloud"
          } else {
            val idSuffix = uiState.mrCloudSession.loginId.takeIf { it.isNotBlank() }?.let { " (ID: $it)" }.orEmpty()
            "Role: Field MR$idSuffix • ${uiState.myCloudResponses.size} of ${uiState.stats.visited} completed synced"
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Button(
            onClick = onSyncAllCloudClick,
            enabled = !uiState.isSyncing && uiState.stats.visited > 0,
            modifier = Modifier
              .weight(1f)
              .height(46.dp)
              .testTag("settings_sync_cloud_btn")
          ) {
            if (uiState.isSyncing) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text("Syncing...")
            } else {
              Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Sync Pending")
            }
          }
          OutlinedButton(
            onClick = onSignOutClick,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
              .height(46.dp)
              .testTag("settings_sign_out_btn")
          ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sign Out")
          }
        }
        if (uiState.isMasterReviewer) {
          Spacer(Modifier.height(8.dp))
          OutlinedButton(
            onClick = onManageMasterGmailsClick,
            enabled = !uiState.isSyncing,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("settings_manage_master_gmail_btn")
          ) {
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Change / Add Master Gmail ID")
          }
        }
        if (!uiState.isMasterReviewer && uiState.mrCloudSession.isLoggedIn) {
          Spacer(Modifier.height(8.dp))
          OutlinedButton(
            onClick = { showChangeMrCredentialsDialog = true },
            enabled = !uiState.isSyncing,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("settings_change_mr_credentials_btn")
          ) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Set / Change My MR ID & Password")
          }
          Spacer(Modifier.height(8.dp))
          OutlinedButton(
            onClick = onLogoutMrSessionClick,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("settings_logout_mr_btn")
          ) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Switch / Logout MR ID (${uiState.mrCloudSession.loginId})")
          }
        }
      }
    }

    // 1. Sub Division & MR Header Customization
    item {
      SettingsGroupCard(
        title = "Sub Division & MR Profile",
        icon = Icons.Default.Business
      ) {
        OutlinedTextField(
          value = headingInput,
          onValueChange = { headingInput = it },
          label = { Text("Home Screen Heading") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_heading_input")
        )
        Spacer(Modifier.height(8.dp))
        Button(
          onClick = { onSaveDivisionHeading(headingInput) },
          enabled = headingInput.isNotBlank() && headingInput.trim() != settings.divisionHeading,
          modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag("settings_save_heading_btn")
        ) {
          Text("Update Home Heading")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (uiState.isMasterReviewer) Modifier.clickable { onEditMrClick() }
              else Modifier
            )
            .padding(vertical = 4.dp)
            .testTag("settings_edit_mr_row")
        ) {
          Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (uiState.isMasterReviewer) "Active MR Name" else "Logged-in MR Profile",
              style = MaterialTheme.typography.titleSmall
            )
            Text(
              text = activeMr.ifBlank { "Not set" },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          if (uiState.isMasterReviewer) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit MR Name",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        SettingsSwitchRow(
          title = "Show MR Name under logo",
          subtitle = "Displays active MR badge below the Sub Division logo on home",
          checked = settings.showMrUnderLogo,
          onCheckedChange = onToggleShowMrUnderLogo,
          testTag = "settings_switch_mr_logo"
        )
      }
    }

    // 2. Field Inspection & GPS Rules
    item {
      SettingsGroupCard(
        title = "Field Inspection Rules",
        icon = Icons.Default.GpsFixed
      ) {
        SettingsSwitchRow(
          title = "Mandatory GPS coordinates",
          subtitle = "Require latitude & longitude before saving any inspection record",
          checked = settings.requireLocationBeforeSave,
          onCheckedChange = onToggleRequireLocation,
          testTag = "settings_switch_mandatory_gps"
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SettingsSwitchRow(
          title = "Auto-capture GPS on form open",
          subtitle = "Automatically fetch site coordinates when opening a consumer",
          checked = settings.autoCaptureLocation,
          onCheckedChange = onToggleAutoCaptureLocation,
          testTag = "settings_switch_auto_gps"
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SettingsSwitchRow(
          title = "Show GPS on consumer cards",
          subtitle = "Display captured latitude & longitude on the home visit queue",
          checked = settings.showGpsOnCards,
          onCheckedChange = onToggleShowGpsOnCards,
          testTag = "settings_switch_gps_cards"
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SettingsSwitchRow(
          title = "Require meter photo for Running",
          subtitle = "Enforce photo attachment whenever connection status is Running",
          checked = settings.requirePhotoForRunning,
          onCheckedChange = onToggleRequirePhotoForRunning,
          leadingIcon = Icons.Default.PhotoCamera,
          testTag = "settings_switch_photo_running"
        )
      }
    }

    // 3. Appearance & Export Defaults
    item {
      SettingsGroupCard(
        title = "Appearance & Excel Defaults",
        icon = Icons.Default.Palette
      ) {
        Text("App Theme", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          AppThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.themeMode == mode,
              onClick = { onThemeModeChange(mode) },
              label = { Text(mode.label) },
              modifier = Modifier
                .weight(1f)
                .testTag("settings_theme_${mode.name.lowercase()}")
            )
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.TableChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(8.dp))
          Text("Preferred Export Format", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          ExportFormat.entries.forEach { fmt ->
            FilterChip(
              selected = settings.defaultExportFormat == fmt,
              onClick = { onDefaultExportFormatChange(fmt) },
              label = { Text(fmt.label) },
              modifier = Modifier
                .weight(1f)
                .testTag("settings_export_${fmt.name.lowercase()}")
            )
          }
        }
      }
    }

    // 4. Reset & Info
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(16.dp)
        ) {
          OutlinedButton(
            onClick = onResetDefaults,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("settings_reset_btn")
          ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reset Settings to Default")
          }
          Text(
            text = "Field Visit Workflow • Version 1.0 • ${AppSettings.DEFAULT_DIVISION_HEADING}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }

  if (showChangeMrCredentialsDialog && !uiState.isMasterReviewer && uiState.mrCloudSession.isLoggedIn) {
    ChangeMrCredentialsDialog(
      currentLoginId = uiState.mrCloudSession.loginId,
      currentMrName = uiState.mrCloudSession.mrName.ifBlank { activeMr },
      isBusy = uiState.isSyncing,
      onDismiss = { showChangeMrCredentialsDialog = false },
      onSave = { targetId, newName, newPwd ->
        onUpdateOwnMrCredentials(targetId, newName, newPwd) {
          showChangeMrCredentialsDialog = false
        }
      }
    )
  }
}

@Composable
private fun ChangeMrCredentialsDialog(
  currentLoginId: String,
  currentMrName: String,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSave: (targetId: String, mrName: String, newPassword: String) -> Unit
) {
  var mrName by remember(currentMrName) { mutableStateOf(currentMrName) }
  var mrLoginId by remember(currentLoginId) { mutableStateOf(currentLoginId) }
  var newPassword by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  val cleanId = normalizeMrLoginId(mrLoginId)
  val isValid = mrName.trim().isNotBlank() && isValidMrLoginId(cleanId) && newPassword.trim().length >= 4

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("My MR Login Credentials", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Update your password or choose a custom MR Login ID. Changes sync to Master Admin and keep all your allotted consumers intact.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = mrName,
          onValueChange = { mrName = it },
          label = { Text("MR Name") },
          leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_mr_name_input")
        )
        OutlinedTextField(
          value = mrLoginId,
          onValueChange = { mrLoginId = it },
          label = { Text("MR Login ID (3–40 chars)") },
          leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii
          ),
          modifier = Modifier.fillMaxWidth().testTag("settings_mr_id_input")
        )
        OutlinedTextField(
          value = newPassword,
          onValueChange = { newPassword = it },
          label = { Text("New Password (min 4 chars)") },
          leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (showPassword) "Hide password" else "Show password"
              )
            }
          },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password
          ),
          modifier = Modifier.fillMaxWidth().testTag("settings_mr_password_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(cleanId, mrName.trim(), newPassword.trim()) },
        enabled = !isBusy && isValid,
        modifier = Modifier.testTag("settings_mr_credentials_save_btn")
      ) {
        Text("Save & Sync")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
private fun SettingsGroupCard(
  title: String,
  icon: ImageVector,
  content: @Composable ColumnScope.() -> Unit
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier
      .widthIn(max = 760.dp)
      .fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary
        )
      }
      Spacer(Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  leadingIcon: ImageVector? = null,
  testTag: String = ""
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 2.dp)
  ) {
    if (leadingIcon != null) {
      Icon(
        imageVector = leadingIcon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
      )
      Spacer(Modifier.width(10.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(Modifier.width(10.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
    )
  }
}
