package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConsumerEntity
import com.example.data.remote.CloudAllocatedConsumer
import com.example.data.remote.CloudMrAccount
import com.example.data.remote.normalizeMrLoginId
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldVisitUiState
import java.security.SecureRandom
import java.util.Locale

private val PASSWORD_CHARSET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$"
private val secureRandom = SecureRandom()

fun generateSecureMrPassword(length: Int = 8): String {
  return buildString(length) {
    repeat(length) {
      append(PASSWORD_CHARSET[secureRandom.nextInt(PASSWORD_CHARSET.length)])
    }
  }
}

fun suggestUniqueMrLoginId(mrName: String, existingLoginIds: Set<String>): String {
  val normalizedExisting = existingLoginIds.map { normalizeMrLoginId(it) }.toSet()
  val slug = normalizeMrLoginId(mrName)
    .replace(Regex("[^a-z0-9_\\-]"), "_")
    .replace(Regex("_+"), "_")
    .trim('_')
    .take(28)
  val base = if (slug.length >= 2) "mr_$slug".take(36) else "mr_field"
  if (base !in normalizedExisting && base.length >= 3) return base
  var suffix = 2
  while (suffix < 1000) {
    val candidate = "${base.take(35)}_$suffix"
    if (candidate !in normalizedExisting && candidate.length >= 3) return candidate
    suffix++
  }
  return "${base.take(30)}_${System.currentTimeMillis() % 10000}"
}

fun formatMrCredentialsMessage(mrName: String, mrLoginId: String, password: String): String {
  return buildString {
    append("Barpeta Electrical Sub Division - MR Login Credentials\n")
    append("MR Name: ").append(mrName.trim()).append('\n')
    append("MR Login ID: ").append(normalizeMrLoginId(mrLoginId)).append('\n')
    append("Password: ").append(password)
  }
}

fun shareMrCredentials(
  context: Context,
  mrName: String,
  mrLoginId: String,
  password: String
) {
  val text = formatMrCredentialsMessage(mrName, mrLoginId, password)
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "MR Login Credentials - ${mrName.trim()}")
    putExtra(Intent.EXTRA_TEXT, text)
  }
  context.startActivity(Intent.createChooser(sendIntent, "Share MR Login Credentials"))
}

fun findMatchingMrAccount(
  mrName: String,
  accounts: List<CloudMrAccount>
): CloudMrAccount? {
  val clean = mrName.trim().lowercase(Locale.ROOT)
  if (clean.isBlank()) return null
  return accounts.firstOrNull { acc ->
    acc.mrName.trim().lowercase(Locale.ROOT) == clean ||
      acc.mrLoginId.trim().lowercase(Locale.ROOT) == clean
  }
}

@Composable
fun CreateOrResetMrCredentialDialog(
  initialMrName: String,
  existingAccount: CloudMrAccount?,
  existingLoginIds: Set<String>,
  isSyncing: Boolean,
  lockMrName: Boolean = false,
  onDismiss: () -> Unit,
  onSave: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onSavedCredentials: (mrName: String, mrLoginId: String, password: String) -> Unit
) {
  val isEdit = existingAccount != null
  var mrName by remember(initialMrName, existingAccount?.mrLoginId) {
    mutableStateOf(existingAccount?.mrName ?: initialMrName)
  }
  var mrLoginId by remember(initialMrName, existingAccount?.mrLoginId) {
    mutableStateOf(
      existingAccount?.mrLoginId ?: suggestUniqueMrLoginId(initialMrName, existingLoginIds)
    )
  }
  var password by remember(initialMrName, existingAccount?.mrLoginId) {
    mutableStateOf(if (isEdit) "" else generateSecureMrPassword(8))
  }
  var showPassword by remember { mutableStateOf(true) }
  var active by remember(existingAccount?.active) { mutableStateOf(existingAccount?.active ?: true) }

  val cleanId = normalizeMrLoginId(mrLoginId)
  val cleanPwd = password.trim()
  val isValid = mrName.trim().isNotEmpty() &&
    cleanId.length >= 3 &&
    (if (isEdit) cleanPwd.isEmpty() || cleanPwd.length >= 4 else cleanPwd.length >= 4)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (existingAccount != null) "Reset / Update ${existingAccount.mrName}" else "Create Login for $initialMrName",
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = mrName,
          onValueChange = { if (!lockMrName) mrName = it },
          readOnly = lockMrName,
          label = { Text("MR Name") },
          leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_mr_name_input")
        )

        OutlinedTextField(
          value = mrLoginId,
          onValueChange = { if (!isEdit) mrLoginId = it },
          readOnly = isEdit,
          label = { Text(if (isEdit) "MR Login ID (locked)" else "Unique MR Login ID (3–40 chars)") },
          leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_mr_id_input")
        )

        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = {
            Text(if (isEdit) "New Password (blank keeps current)" else "Password (min 4 chars)")
          },
          leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
          trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  password = generateSecureMrPassword(8)
                  showPassword = true
                },
                modifier = Modifier.testTag("dialog_mr_generate_pwd_btn")
              ) {
                Icon(Icons.Default.Casino, contentDescription = "Generate random password")
              }
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (showPassword) "Hide password" else "Show password"
                )
              }
            }
          },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_mr_password_input")
        )

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Allow MR Login (Active)",
            style = MaterialTheme.typography.bodyMedium
          )
          Switch(
            checked = active,
            onCheckedChange = { active = it },
            modifier = Modifier.testTag("dialog_mr_active_switch")
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val finalName = mrName.trim()
          onSave(cleanId, finalName, cleanPwd, active) {
            onSavedCredentials(finalName, cleanId, cleanPwd)
            onDismiss()
          }
        },
        enabled = !isSyncing && isValid,
        modifier = Modifier.testTag("dialog_mr_save_btn")
      ) {
        Text(if (isEdit) "Save Changes" else "Create ID")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun CreatedCredentialBanner(
  mrName: String,
  mrLoginId: String,
  password: String,
  onCopied: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val summaryText = remember(mrName, mrLoginId, password) {
    formatMrCredentialsMessage(mrName, mrLoginId, password)
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(12.dp)
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "Ready to Share with $mrName",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        TextButton(onClick = onDismiss) { Text("Hide") }
      }
      Text(
        text = "ID: $mrLoginId\nPassword: ${if (password.isNotBlank()) password else "(unchanged)"}",
        style = MaterialTheme.typography.bodySmall,
        fontFamily = JetBrainsMonoFamily,
        color = MaterialTheme.colorScheme.onPrimaryContainer
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = {
            clipboard.setText(AnnotatedString(summaryText))
            onCopied("Copied credentials for $mrLoginId")
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .testTag("copy_created_credentials_btn")
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Copy")
        }
        Button(
          onClick = {
            shareMrCredentials(context, mrName, mrLoginId, password)
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .testTag("share_created_credentials_btn")
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share")
        }
      }
    }
  }
}

fun LazyListScope.masterMrAccountsSection(
  uiState: FieldVisitUiState,
  onCreateOrUpdateMrAccount: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onToggleMrActive: (mrLoginId: String, active: Boolean) -> Unit,
  onDeleteMrAccount: (mrLoginId: String) -> Unit,
  onSelectForAllotment: (mrLoginId: String) -> Unit,
  onShowMessage: (String) -> Unit
) {
  val detectedMrNames = (
    uiState.mrNames +
      uiState.masterCloudResponses.map { it.mrName.ifBlank { it.submittedByName } }
    )
    .map { it.trim() }
    .filter { it.isNotBlank() && !it.equals("Unassigned MR", ignoreCase = true) }
    .distinctBy { it.lowercase(Locale.ROOT) }
    .sorted()

  val pendingMrs = detectedMrNames.filter { name ->
    findMatchingMrAccount(name, uiState.masterMrAccounts) == null
  }

  if (pendingMrs.isNotEmpty()) {
    item(key = "pending_mr_credentials_card") {
      PendingMrCredentialsCard(
        pendingMrNames = pendingMrs,
        mrConsumerCounts = uiState.mrConsumerCounts,
        existingLoginIds = uiState.masterMrAccounts.map { it.mrLoginId }.toSet(),
        isSyncing = uiState.isSyncing,
        onCreateOrUpdateMrAccount = onCreateOrUpdateMrAccount,
        onShowMessage = onShowMessage
      )
    }
  }

  item(key = "mr_accounts_creator_card") {
    MrAccountCreatorCard(
      detectedExcelMrNames = detectedMrNames,
      existingLoginIds = uiState.masterMrAccounts.map { it.mrLoginId }.toSet(),
      isSyncing = uiState.isSyncing,
      onCreateAccount = onCreateOrUpdateMrAccount,
      onCopied = onShowMessage
    )
  }

  if (uiState.masterMrAccounts.isEmpty()) {
    item(key = "mr_accounts_empty") {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(24.dp)
        ) {
          Icon(
            imageVector = Icons.Default.PersonAdd,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp)
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "No MR Login IDs Created Yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Tap 'Create ID' against any detected MR above or use the custom form to issue unique login credentials.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  } else {
    items(uiState.masterMrAccounts, key = { "mr_acc_${it.mrLoginId}" }) { account ->
      val allottedCount = uiState.masterBucketCounts[account.mrLoginId] ?: 0
      val excelCount = uiState.mrConsumerCounts.entries
        .firstOrNull { it.key.trim().equals(account.mrName.trim(), ignoreCase = true) }
        ?.value ?: 0
      MrAccountCard(
        account = account,
        allottedCount = allottedCount,
        excelCount = excelCount,
        isSyncing = uiState.isSyncing,
        onToggleActive = { active -> onToggleMrActive(account.mrLoginId, active) },
        onResetPassword = { newName, newPwd, active, onSuccess ->
          onCreateOrUpdateMrAccount(account.mrLoginId, newName, newPwd, active, onSuccess)
        },
        onDelete = { onDeleteMrAccount(account.mrLoginId) },
        onAllotClick = { onSelectForAllotment(account.mrLoginId) },
        onShowMessage = onShowMessage
      )
    }
  }
}

@Composable
private fun PendingMrCredentialsCard(
  pendingMrNames: List<String>,
  mrConsumerCounts: Map<String, Int>,
  existingLoginIds: Set<String>,
  isSyncing: Boolean,
  onCreateOrUpdateMrAccount: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onShowMessage: (String) -> Unit
) {
  var dialogTargetMr by remember { mutableStateOf<String?>(null) }
  var lastCreatedCredentials by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("pending_mr_credentials_card")
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(16.dp)
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Create Login Credentials per MR",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "${pendingMrNames.size} MR(s) from Excel/Cloud do not have a Login ID yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      lastCreatedCredentials?.let { (name, id, pwd) ->
        CreatedCredentialBanner(
          mrName = name,
          mrLoginId = id,
          password = pwd,
          onCopied = onShowMessage,
          onDismiss = { lastCreatedCredentials = null }
        )
      }

      pendingMrNames.forEach { mrName ->
        val excelCount = mrConsumerCounts[mrName] ?: 0
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = mrName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = if (excelCount > 0) "$excelCount consumers in Excel" else "Detected in Cloud responses",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Button(
              onClick = { dialogTargetMr = mrName },
              enabled = !isSyncing,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("create_id_for_mr_${normalizeMrLoginId(mrName)}")
            ) {
              Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Create ID", maxLines = 1)
            }
          }
        }
      }
    }
  }

  val targetMr = dialogTargetMr
  if (targetMr != null) {
    CreateOrResetMrCredentialDialog(
      initialMrName = targetMr,
      existingAccount = null,
      existingLoginIds = existingLoginIds,
      isSyncing = isSyncing,
      lockMrName = false,
      onDismiss = { dialogTargetMr = null },
      onSave = onCreateOrUpdateMrAccount,
      onSavedCredentials = { savedName, savedId, savedPwd ->
        lastCreatedCredentials = Triple(savedName, savedId, savedPwd)
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MrAccountCreatorCard(
  detectedExcelMrNames: List<String>,
  existingLoginIds: Set<String>,
  isSyncing: Boolean,
  onCreateAccount: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onCopied: (String) -> Unit
) {
  var mrName by remember { mutableStateOf("") }
  var mrLoginId by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var mrDropdownExpanded by remember { mutableStateOf(false) }
  var lastCreatedCredentials by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(16.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Manual MR Login ID & Password",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }

      if (detectedExcelMrNames.isNotEmpty()) {
        ExposedDropdownMenuBox(
          expanded = mrDropdownExpanded,
          onExpandedChange = { mrDropdownExpanded = !mrDropdownExpanded },
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedTextField(
            value = mrName.ifBlank { "Select MR Name from Excel" },
            onValueChange = {},
            readOnly = true,
            label = { Text("MR Name List (Excel)") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mrDropdownExpanded) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
              .testTag("master_create_mr_name_dropdown")
          )
          ExposedDropdownMenu(
            expanded = mrDropdownExpanded,
            onDismissRequest = { mrDropdownExpanded = false }
          ) {
            detectedExcelMrNames.forEach { excelMr ->
              DropdownMenuItem(
                text = { Text(excelMr) },
                onClick = {
                  mrName = excelMr
                  if (mrLoginId.isBlank()) {
                    mrLoginId = suggestUniqueMrLoginId(excelMr, existingLoginIds)
                  }
                  mrDropdownExpanded = false
                }
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = mrName,
        onValueChange = { mrName = it },
        label = { Text("MR Name") },
        placeholder = { Text("e.g. Rajesh Kumar") },
        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("master_create_mr_name_input")
      )

      OutlinedTextField(
        value = mrLoginId,
        onValueChange = { mrLoginId = it },
        label = { Text("Unique MR Login ID (3–40 chars)") },
        placeholder = { Text("e.g. mr_rajesh_01") },
        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
          capitalization = KeyboardCapitalization.None,
          autoCorrectEnabled = false,
          keyboardType = KeyboardType.Ascii
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("master_create_mr_id_input")
      )

      OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Password (min 4 chars)") },
        placeholder = { Text("Set MR login password") },
        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        trailingIcon = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                password = generateSecureMrPassword(8)
                showPassword = true
              },
              modifier = Modifier.testTag("master_generate_mr_password_btn")
            ) {
              Icon(Icons.Default.Casino, contentDescription = "Generate password")
            }
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (showPassword) "Hide password" else "Show password"
              )
            }
          }
        },
        singleLine = true,
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
          capitalization = KeyboardCapitalization.None,
          autoCorrectEnabled = false,
          keyboardType = KeyboardType.Password
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("master_create_mr_password_input")
      )

      Button(
        onClick = {
          val normalizedId = normalizeMrLoginId(mrLoginId)
          val cleanName = mrName.trim()
          val cleanPwd = password.trim()
          onCreateAccount(normalizedId, cleanName, cleanPwd, true) {
            lastCreatedCredentials = Triple(cleanName, normalizedId, cleanPwd)
            mrName = ""
            mrLoginId = ""
            password = ""
          }
        },
        enabled = !isSyncing && mrName.isNotBlank() && mrLoginId.trim().length >= 3 && password.trim().length >= 4,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("master_create_mr_submit_btn")
      ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Create MR Login ID", fontWeight = FontWeight.SemiBold)
      }

      lastCreatedCredentials?.let { (name, id, pwd) ->
        CreatedCredentialBanner(
          mrName = name,
          mrLoginId = id,
          password = pwd,
          onCopied = onCopied,
          onDismiss = { lastCreatedCredentials = null }
        )
      }
    }
  }
}

@Composable
private fun MrAccountCard(
  account: CloudMrAccount,
  allottedCount: Int,
  excelCount: Int,
  isSyncing: Boolean,
  onToggleActive: (Boolean) -> Unit,
  onResetPassword: (mrName: String, newPassword: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onDelete: () -> Unit,
  onAllotClick: () -> Unit,
  onShowMessage: (String) -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  val clipboard = LocalClipboardManager.current
  var showEditDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var resetCredentialsBanner by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      1.dp,
      if (account.active) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
      else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("master_mr_account_card_${account.mrLoginId}")
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(14.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = account.mrName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "ID: ${account.mrLoginId}",
              style = MaterialTheme.typography.labelLarge,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.primary
            )
            IconButton(
              onClick = {
                clipboard.setText(AnnotatedString(account.mrLoginId))
                onShowMessage("Copied ID '${account.mrLoginId}'")
              },
              modifier = Modifier.size(32.dp)
            ) {
              Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Copy MR Login ID",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
              )
            }
          }
        }
        Switch(
          checked = account.active,
          onCheckedChange = { if (!isSyncing) onToggleActive(it) }
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = if (account.active) statusColors.verifiedBg else MaterialTheme.colorScheme.errorContainer
        ) {
          Text(
            text = if (account.active) "Active" else "Disabled",
            style = MaterialTheme.typography.labelSmall,
            color = if (account.active) statusColors.verified else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
        if (account.credentialSource == "MR_SELF") {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.tertiaryContainer
          ) {
            Text(
              text = "MR Self-Created",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ) {
          Text(
            text = "$allottedCount allotted",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
        if (excelCount > 0) {
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant
          ) {
            Text(
              text = "$excelCount in Excel",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
          }
        }
      }

      resetCredentialsBanner?.let { (name, id, pwd) ->
        CreatedCredentialBanner(
          mrName = name,
          mrLoginId = id,
          password = pwd,
          onCopied = onShowMessage,
          onDismiss = { resetCredentialsBanner = null }
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = onAllotClick,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f).height(48.dp)
        ) {
          Text("Allot Consumers", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = { showEditDialog = true },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(48.dp)
        ) {
          Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Reset")
        }
        IconButton(
          onClick = { showDeleteConfirm = true },
          modifier = Modifier.size(48.dp)
        ) {
          Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = "Delete MR Account",
            tint = MaterialTheme.colorScheme.error
          )
        }
      }
    }
  }

  if (showEditDialog) {
    CreateOrResetMrCredentialDialog(
      initialMrName = account.mrName,
      existingAccount = account,
      existingLoginIds = emptySet(),
      isSyncing = isSyncing,
      lockMrName = false,
      onDismiss = { showEditDialog = false },
      onSave = { _, newName, newPwd, active, onSuccess ->
        onResetPassword(newName, newPwd, active, onSuccess)
      },
      onSavedCredentials = { savedName, savedId, savedPwd ->
        if (savedPwd.isNotBlank()) {
          resetCredentialsBanner = Triple(savedName, savedId, savedPwd)
        }
      }
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Delete MR ID '${account.mrLoginId}'?") },
      text = {
        Text("This removes login access for ${account.mrName} and clears their allotted consumer bucket. Submitted responses in Master Review remain intact.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDelete()
            showDeleteConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

fun LazyListScope.masterAllotmentSection(
  uiState: FieldVisitUiState,
  onSelectTargetMr: (String) -> Unit,
  onAutoAllotByExcel: () -> Unit,
  onAllotConsumers: (mrLoginId: String, mrName: String, consumers: List<ConsumerEntity>, replaceExisting: Boolean) -> Unit,
  onRemoveAllottedConsumer: (mrLoginId: String, consumerNo: String) -> Unit
) {
  val accounts = uiState.masterMrAccounts
  val selectedAccount = accounts.firstOrNull { it.mrLoginId == uiState.selectedMasterAllotmentMrId }
    ?: accounts.firstOrNull()

  item(key = "allotment_controls_card") {
    AllotmentControlsCard(
      accounts = accounts,
      selectedAccount = selectedAccount,
      bucketCounts = uiState.masterBucketCounts,
      excelConsumers = uiState.allConsumers,
      allottedCount = uiState.selectedMrAllottedConsumers.size,
      isSyncing = uiState.isSyncing,
      onSelectTargetMr = onSelectTargetMr,
      onAutoAllotByExcel = onAutoAllotByExcel,
      onAllotConsumers = onAllotConsumers
    )
  }

  if (selectedAccount != null) {
    item(key = "allotted_list_header") {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp)
      ) {
        Text(
          text = "Allotted to ${selectedAccount.mrName} (${uiState.selectedMrAllottedConsumers.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = selectedAccount.mrLoginId,
          style = MaterialTheme.typography.labelMedium,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.primary
        )
      }
    }

    if (uiState.selectedMrAllottedConsumers.isEmpty()) {
      item(key = "allotted_empty_card") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "No consumers allotted to ${selectedAccount.mrLoginId} yet. Select consumers above or use Auto-Allot from Excel.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
          )
        }
      }
    } else {
      items(
        uiState.selectedMrAllottedConsumers,
        key = { "allotted_${selectedAccount.mrLoginId}_${it.consumerNo}" }
      ) { item ->
        AllottedConsumerRow(
          consumer = item,
          isSyncing = uiState.isSyncing,
          onRemove = { onRemoveAllottedConsumer(selectedAccount.mrLoginId, item.consumerNo) }
        )
      }
    }
  }
}

@Composable
private fun AllotmentControlsCard(
  accounts: List<CloudMrAccount>,
  selectedAccount: CloudMrAccount?,
  bucketCounts: Map<String, Int>,
  excelConsumers: List<ConsumerEntity>,
  allottedCount: Int,
  isSyncing: Boolean,
  onSelectTargetMr: (String) -> Unit,
  onAutoAllotByExcel: () -> Unit,
  onAllotConsumers: (mrLoginId: String, mrName: String, consumers: List<ConsumerEntity>, replaceExisting: Boolean) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var replaceBucket by remember { mutableStateOf(false) }
  val selectedConsumerNos = remember { mutableStateListOf<String>() }

  val filteredExcel = remember(excelConsumers, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) excelConsumers
    else excelConsumers.filter { c ->
      c.consumerNo.lowercase().contains(q) ||
        c.consumerName.lowercase().contains(q) ||
        c.mrName.lowercase().contains(q) ||
        c.masterVillage.lowercase().contains(q) ||
        c.masterDtrNo.lowercase().contains(q)
    }
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(16.dp)
    ) {
      Text(
        text = "Consumer Allotment by MR ID",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )

      Button(
        onClick = onAutoAllotByExcel,
        enabled = !isSyncing && accounts.isNotEmpty() && excelConsumers.isNotEmpty(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("master_auto_allot_btn")
      ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Auto-Allot Matching Excel MR Names", fontWeight = FontWeight.SemiBold)
      }

      if (accounts.isEmpty()) {
        Text(
          text = "Create at least one MR Login ID in the 'MR IDs' tab first.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      } else {
        Text(
          text = "Select Target MR ID ($allottedCount currently allotted):",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
        ) {
          accounts.forEach { acc ->
            val count = bucketCounts[acc.mrLoginId] ?: 0
            FilterChip(
              selected = selectedAccount?.mrLoginId == acc.mrLoginId,
              onClick = { onSelectTargetMr(acc.mrLoginId) },
              label = { Text("${acc.mrName} (${acc.mrLoginId}: $count)") }
            )
          }
        }

        HorizontalDivider()

        if (excelConsumers.isEmpty()) {
          Text(
            text = "Import your Master Excel list in the Excel tab to manually select and allot consumers here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        } else if (selectedAccount != null) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter Master Excel by No, Name, MR, Village, DTR") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          )

          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            TextButton(
              onClick = {
                val visibleNos = filteredExcel.map { it.consumerNo }
                val allVisibleSelected = visibleNos.isNotEmpty() && visibleNos.all { it in selectedConsumerNos }
                if (allVisibleSelected) {
                  selectedConsumerNos.removeAll(visibleNos.toSet())
                } else {
                  visibleNos.forEach { no ->
                    if (no !in selectedConsumerNos) selectedConsumerNos.add(no)
                  }
                }
              }
            ) {
              val allSel = filteredExcel.isNotEmpty() && filteredExcel.all { it.consumerNo in selectedConsumerNos }
              Icon(
                imageVector = if (allSel) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(6.dp))
              Text(if (allSel) "Unselect Visible (${filteredExcel.size})" else "Select Visible (${filteredExcel.size})")
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = replaceBucket, onCheckedChange = { replaceBucket = it })
              Text("Replace existing", style = MaterialTheme.typography.labelSmall)
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredExcel.take(25).forEach { consumer ->
              val checked = consumer.consumerNo in selectedConsumerNos
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    if (checked) selectedConsumerNos.remove(consumer.consumerNo)
                    else selectedConsumerNos.add(consumer.consumerNo)
                  }
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                  Checkbox(
                    checked = checked,
                    onCheckedChange = { isChecked ->
                      if (isChecked) {
                        if (consumer.consumerNo !in selectedConsumerNos) selectedConsumerNos.add(consumer.consumerNo)
                      } else {
                        selectedConsumerNos.remove(consumer.consumerNo)
                      }
                    }
                  )
                  Spacer(Modifier.width(6.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${consumer.consumerNo} • ${consumer.consumerName}",
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = "${consumer.masterVillage.ifBlank { "—" }} | DTR: ${consumer.masterDtrNo.ifBlank { "—" }} | Excel MR: ${consumer.mrName}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
            if (filteredExcel.size > 25) {
              Text(
                text = "Showing first 25 of ${filteredExcel.size} matches. Narrow filter or tap 'Select Visible' to allot all ${filteredExcel.size}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          val chosenConsumers = excelConsumers.filter { it.consumerNo in selectedConsumerNos }
          Button(
            onClick = {
              onAllotConsumers(selectedAccount.mrLoginId, selectedAccount.mrName, chosenConsumers, replaceBucket)
              selectedConsumerNos.clear()
            },
            enabled = !isSyncing && chosenConsumers.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("master_allot_selected_btn")
          ) {
            Text(
              text = "Allot ${chosenConsumers.size} Selected to ${selectedAccount.mrName}",
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AllottedConsumerRow(
  consumer: CloudAllocatedConsumer,
  isSyncing: Boolean,
  onRemove: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = consumer.consumerNo,
          style = MaterialTheme.typography.labelMedium,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.primary
        )
        Text(
          text = consumer.consumerName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${consumer.masterVillage.ifBlank { "—" }} • DTR: ${consumer.masterDtrNo.ifBlank { "—" }}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(onClick = onRemove, enabled = !isSyncing) {
        Icon(
          imageVector = Icons.Default.DeleteOutline,
          contentDescription = "Remove from allotment",
          tint = MaterialTheme.colorScheme.error
        )
      }
    }
  }
}
