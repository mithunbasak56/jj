package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.remote.CloudMasterAdmin
import com.example.data.remote.MASTER_ADMIN_EMAIL
import com.example.data.remote.isValidMasterEmail
import com.example.data.remote.normalizeMasterEmail

@Composable
fun MasterEmailManagerDialog(
  currentUserEmail: String,
  masterAdmins: List<CloudMasterAdmin>,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onAddOrChangeMasterEmail: (
    targetEmail: String,
    displayName: String,
    deactivateCurrentEmail: Boolean,
    onSuccess: (switchedSelfOut: Boolean, normalizedEmail: String) -> Unit
  ) -> Unit,
  onToggleMasterActive: (email: String, active: Boolean) -> Unit,
  onRemoveMasterEmail: (email: String) -> Unit,
  onSwitchGoogleAccount: () -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val currentNormalized = remember(currentUserEmail) { normalizeMasterEmail(currentUserEmail) }

  var isChangePrimaryMode by remember { mutableStateOf(true) }
  var emailInput by remember { mutableStateOf("") }
  var displayNameInput by remember { mutableStateOf("") }
  var localHintError by remember { mutableStateOf<String?>(null) }

  val effectiveAdmins = remember(masterAdmins, currentNormalized) {
    val hasBootstrapDoc = masterAdmins.any {
      normalizeMasterEmail(it.email.ifBlank { it.id }) == MASTER_ADMIN_EMAIL
    }
    if (!hasBootstrapDoc && currentNormalized == MASTER_ADMIN_EMAIL) {
      listOf(
        CloudMasterAdmin(
          id = MASTER_ADMIN_EMAIL,
          email = MASTER_ADMIN_EMAIL,
          displayName = "Primary Master Admin",
          active = true,
          isPrimary = true,
          addedByEmail = MASTER_ADMIN_EMAIL
        )
      ) + masterAdmins
    } else {
      masterAdmins
    }
  }
  val activeCount = remember(effectiveAdmins) { effectiveAdmins.count { it.active } }

  val cleanEmail = normalizeMasterEmail(emailInput)
  val isEmailFormatValid = isValidMasterEmail(cleanEmail)
  val isSameAsCurrent = cleanEmail == currentNormalized
  val canSubmit = !isBusy && isEmailFormatValid && !(isChangePrimaryMode && isSameAsCurrent)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 3.dp,
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .heightIn(max = 680.dp)
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(18.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(
            imageVector = Icons.Default.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Master Admin Gmail IDs",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("master_email_dialog_close_btn")
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close Master Gmail manager")
          }
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = "CURRENT SIGNED-IN ADMIN",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
              fontWeight = FontWeight.SemiBold
            )
            Text(
              text = currentNormalized.ifBlank { currentUserEmail },
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }
        }

        // Mode Selector: Change Master Gmail vs Add Co-Admin Gmail
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(4.dp)
          ) {
            listOf(
              true to "Change Master",
              false to "Add Co-Admin"
            ).forEach { (changeMode, label) ->
              val selected = isChangePrimaryMode == changeMode
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = Modifier
                  .weight(1f)
                  .height(44.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    isChangePrimaryMode = changeMode
                    localHintError = null
                  }
                  .testTag(if (changeMode) "master_email_mode_change" else "master_email_mode_add")
              ) {
                Row(
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                  Icon(
                    imageVector = if (changeMode) Icons.Default.SwapHoriz else Icons.Default.PersonAdd,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }

        Text(
          text = if (isChangePrimaryMode) {
            "Authorizes the new Gmail as Primary Master Admin, disables your current Gmail ($currentNormalized), and signs out so you can log in with the new Gmail."
          } else {
            "Adds another authorized Master Admin Gmail ID without removing your current access."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
          value = emailInput,
          onValueChange = {
            emailInput = it
            localHintError = null
          },
          label = { Text(if (isChangePrimaryMode) "New Master Gmail ID" else "New Co-Admin Gmail ID") },
          placeholder = { Text("e.g. newmaster@gmail.com") },
          leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
          singleLine = true,
          isError = (emailInput.isNotBlank() && (!isEmailFormatValid || (isChangePrimaryMode && isSameAsCurrent))),
          supportingText = if (isChangePrimaryMode && isSameAsCurrent && emailInput.isNotBlank()) {
            { Text("Enter a different Gmail ID to switch from your current account.") }
          } else if (emailInput.isNotBlank() && !isEmailFormatValid) {
            { Text("Enter a valid Gmail / email address.") }
          } else {
            null
          },
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("master_email_input")
        )

        OutlinedTextField(
          value = displayNameInput,
          onValueChange = { displayNameInput = it },
          label = { Text("Admin Display Name (Optional)") },
          placeholder = { Text("e.g. Sub-Division Admin") },
          leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("master_email_name_input")
        )

        if (!localHintError.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = localHintError!!,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(10.dp)
            )
          }
        }

        Button(
          onClick = {
            onAddOrChangeMasterEmail(
              cleanEmail,
              displayNameInput.trim(),
              isChangePrimaryMode
            ) { switchedSelfOut, _ ->
              emailInput = ""
              displayNameInput = ""
              if (switchedSelfOut) {
                onDismiss()
              }
            }
          },
          enabled = canSubmit,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("master_email_submit_btn")
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Updating...")
          } else {
            Icon(
              imageVector = if (isChangePrimaryMode) Icons.Default.SwapHoriz else Icons.Default.PersonAdd,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = if (isChangePrimaryMode) "Change Master Gmail & Switch" else "Add Master Gmail",
              fontWeight = FontWeight.SemiBold
            )
          }
        }

        OutlinedButton(
          onClick = {
            val openedGoogle = runCatching {
              val intent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
              }
              context.startActivity(intent)
            }.isSuccess || runCatching {
              context.startActivity(Intent(Settings.ACTION_ADD_ACCOUNT))
            }.isSuccess
            if (!openedGoogle) {
              localHintError = "Open Android Settings > Accounts > Add account to create or add a Google account on this phone."
              onShowMessage(localHintError!!)
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("master_email_add_phone_account_btn")
        ) {
          Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Create / Add Google Account on Phone", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

        Text(
          text = "Authorized Master Gmail IDs (${effectiveAdmins.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          effectiveAdmins.forEach { admin ->
            val adminEmail = normalizeMasterEmail(admin.email.ifBlank { admin.id })
            val isSelf = adminEmail == currentNormalized
            val canDisableOrRemove = !isSelf && (!admin.active || activeCount > 1)

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                1.dp,
                if (isSelf) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
              ),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Text(
                      text = admin.displayName.ifBlank { adminEmail.substringBefore("@") },
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    if (isSelf) {
                      MasterBadgePill(
                        label = "You",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer
                      )
                    } else if (admin.isPrimary) {
                      MasterBadgePill(
                        label = "Primary",
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        content = MaterialTheme.colorScheme.onSecondaryContainer
                      )
                    }
                    MasterBadgePill(
                      label = if (admin.active) "Active" else "Disabled",
                      container = if (admin.active) {
                        MaterialTheme.colorScheme.tertiaryContainer
                      } else {
                        MaterialTheme.colorScheme.errorContainer
                      },
                      content = if (admin.active) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                      } else {
                        MaterialTheme.colorScheme.onErrorContainer
                      }
                    )
                  }
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = adminEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                if (!isSelf) {
                  Switch(
                    checked = admin.active,
                    enabled = !isBusy && (!admin.active || canDisableOrRemove),
                    onCheckedChange = { checked -> onToggleMasterActive(adminEmail, checked) },
                    modifier = Modifier.testTag("master_email_toggle_$adminEmail")
                  )
                  IconButton(
                    onClick = { onRemoveMasterEmail(adminEmail) },
                    enabled = !isBusy && canDisableOrRemove,
                    modifier = Modifier.testTag("master_email_delete_$adminEmail")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Delete,
                      contentDescription = "Remove Master Gmail $adminEmail",
                      tint = MaterialTheme.colorScheme.error
                    )
                  }
                }
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          TextButton(
            onClick = {
              onDismiss()
              onSwitchGoogleAccount()
            },
            modifier = Modifier.testTag("master_email_switch_account_btn")
          ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Switch Google Account")
          }
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("master_email_done_btn")
          ) {
            Text("Done")
          }
        }
      }
    }
  }
}

@Composable
private fun MasterBadgePill(
  label: String,
  container: Color,
  content: Color
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = container
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = content,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
      )
    }
  }
}
