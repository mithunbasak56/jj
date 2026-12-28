package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import com.example.data.remote.CloudMrRosterEntry
import com.example.data.remote.normalizeMrLoginId
import com.example.ui.auth.LoginPortalRole
import com.example.ui.auth.PortalRoleSelector
import com.example.ui.components.MrRosterNameDropdown

@Composable
fun MrLoginScreen(
  divisionHeading: String,
  googleUserEmail: String,
  initialMrLoginId: String = "",
  initialSelfCreateMode: Boolean = false,
  mrRosterList: List<CloudMrRosterEntry> = emptyList(),
  isBusy: Boolean,
  errorMessage: String?,
  onLoginSubmit: (mrLoginId: String, password: String) -> Unit,
  onRegisterOwnSubmit: (mrLoginId: String, mrName: String, password: String, rosterId: String) -> Unit = { _, _, _, _ -> },
  onClearError: () -> Unit,
  onSwitchGoogleAccount: () -> Unit,
  onSwitchToAdminLogin: () -> Unit = onSwitchGoogleAccount,
  modifier: Modifier = Modifier
) {
  var selectedRole by remember { mutableStateOf(LoginPortalRole.MR) }
  var isSelfCreateMode by rememberSaveable(initialSelfCreateMode) { mutableStateOf(initialSelfCreateMode) }
  var selectedRosterId by remember { mutableStateOf("") }
  var useManualNameEntry by remember { mutableStateOf(false) }
  var mrNameInput by remember { mutableStateOf("") }
  var mrLoginId by remember(initialMrLoginId) { mutableStateOf(initialMrLoginId) }
  var lastAutoSuggestedId by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .imePadding()
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
      ) {
        Column(
          modifier = Modifier
            .background(
              Brush.linearGradient(
                colors = listOf(
                  Color(0xFF0A4D68),
                  Color(0xFF073A50),
                  Color(0xFF042636)
                )
              )
            )
            .padding(20.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = Color.White,
              shadowElevation = 4.dp,
              border = BorderStroke(2.dp, Color(0xFFFBBF24).copy(alpha = 0.8f)),
              modifier = Modifier.size(56.dp)
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_subdivision_logo),
                contentDescription = "$divisionHeading Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .padding(5.dp)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "FIELD VERIFICATION PORTAL",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = Color(0xFFFCD34D),
                fontWeight = FontWeight.SemiBold
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = divisionHeading.ifBlank { "Barpeta Electrical Sub Division" },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
            }
          }

          Spacer(Modifier.height(10.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Lightbulb,
              contentDescription = null,
              tint = Color(0xFFFDE68A),
              modifier = Modifier.size(13.dp)
            )
            Text(
              text = "Idea -By Mithun Basak",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 11.sp,
              color = Color.White.copy(alpha = 0.88f)
            )
          }

          Spacer(Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
              Text(
                text = "Google: ${googleUserEmail.ifBlank { "Signed in" }}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              TextButton(
                onClick = onSwitchGoogleAccount,
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFCD34D)),
                modifier = Modifier.testTag("mr_login_switch_google_btn")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Switch", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier.padding(20.dp)
        ) {
          Text(
            text = "Choose Login Type",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )

          PortalRoleSelector(
            selectedRole = selectedRole,
            onSelectRole = { selectedRole = it }
          )

          if (selectedRole == LoginPortalRole.ADMIN) {
            Text(
              text = "You are currently signed in with '$googleUserEmail'. Sign in with an authorized Master Admin Google account to open the Admin Console.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
              onClick = onSwitchToAdminLogin,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("mr_screen_admin_login_btn")
            ) {
              Icon(Icons.Default.SupervisorAccount, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Switch to Admin Google Login", fontWeight = FontWeight.SemiBold)
            }
          } else {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(4.dp)
              ) {
                listOf(false to "Sign In", true to "Create My MR ID").forEach { (createMode, label) ->
                  val selected = isSelfCreateMode == createMode
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                      .weight(1f)
                      .height(44.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .clickable {
                        isSelfCreateMode = createMode
                        onClearError()
                      }
                      .testTag(if (createMode) "mr_screen_create_mode_tab" else "mr_screen_signin_mode_tab")
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.Center,
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                      Icon(
                        imageVector = if (createMode) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login,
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
              text = if (isSelfCreateMode) {
                "Pick your MR Name from Master's list (or enter it), then choose your own MR Login ID and password. Your credentials update in Master Admin automatically."
              } else {
                "Enter your Unique MR Login ID and password. Only consumers allotted to your ID will load on this device."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isSelfCreateMode) {
              if (mrRosterList.isNotEmpty()) {
                MrRosterNameDropdown(
                  rosterList = mrRosterList,
                  selectedRosterId = selectedRosterId,
                  selectedMrName = mrNameInput,
                  isManualEntry = useManualNameEntry,
                  onSelectRoster = { entry ->
                    useManualNameEntry = false
                    selectedRosterId = entry.rosterId
                    mrNameInput = entry.mrName
                    val slug = normalizeMrLoginId(entry.mrName)
                      .replace(Regex("[^a-z0-9_\\-]"), "_")
                      .replace(Regex("_+"), "_")
                      .trim('_')
                      .take(22)
                    val suggested = if (slug.length >= 2) "mr_$slug" else ""
                    if (mrLoginId.isBlank() || mrLoginId == lastAutoSuggestedId) {
                      mrLoginId = suggested
                      lastAutoSuggestedId = suggested
                    }
                    onClearError()
                  },
                  onSelectManual = {
                    useManualNameEntry = true
                    selectedRosterId = ""
                    if (mrRosterList.any { it.mrName.equals(mrNameInput.trim(), ignoreCase = true) }) {
                      mrNameInput = ""
                    }
                    onClearError()
                  }
                )
              } else {
                Text(
                  text = "Master MR list is not synced yet — enter your exact MR Name as in Excel.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }

              if (mrRosterList.isEmpty() || useManualNameEntry) {
                OutlinedTextField(
                  value = mrNameInput,
                  onValueChange = {
                    mrNameInput = it
                    selectedRosterId = ""
                    if (errorMessage != null) onClearError()
                  },
                  label = { Text("MR Name") },
                  placeholder = { Text("e.g. Rajesh Kumar") },
                  leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                  ),
                  keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                  ),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mr_self_name_input")
                )
              }
            }

            OutlinedTextField(
              value = mrLoginId,
              onValueChange = {
                mrLoginId = it
                if (errorMessage != null) onClearError()
              },
              label = { Text(if (isSelfCreateMode) "Choose MR Login ID (3–40 chars)" else "Unique MR Login ID") },
              placeholder = { Text("e.g. mr_rajesh_01") },
              leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Next
              ),
              keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("mr_login_id_input")
            )

            OutlinedTextField(
              value = password,
              onValueChange = {
                password = it
                if (errorMessage != null) onClearError()
              },
              label = { Text(if (isSelfCreateMode) "Create Password (min 4 chars)" else "Password") },
              placeholder = {
                Text(if (isSelfCreateMode) "Choose your own password" else "Enter your MR password")
              },
              leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
              trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                  Icon(
                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                  )
                }
              },
              singleLine = true,
              visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
              ),
              keyboardActions = KeyboardActions(
                onDone = {
                  focusManager.clearFocus()
                  if (!isBusy && mrLoginId.isNotBlank() && password.isNotBlank()) {
                    if (isSelfCreateMode) {
                      if (mrNameInput.isNotBlank()) {
                        onRegisterOwnSubmit(mrLoginId, mrNameInput, password, selectedRosterId)
                      }
                    } else {
                      onLoginSubmit(mrLoginId, password)
                    }
                  }
                }
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("mr_login_password_input")
            )

            if (!errorMessage.isNullOrBlank()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp)
                )
              }
            }

            val canSubmit = !isBusy && mrLoginId.isNotBlank() && password.isNotBlank() &&
              (!isSelfCreateMode || mrNameInput.isNotBlank())
            Button(
              onClick = {
                focusManager.clearFocus()
                if (isSelfCreateMode) {
                  onRegisterOwnSubmit(mrLoginId, mrNameInput, password, selectedRosterId)
                } else {
                  onLoginSubmit(mrLoginId, password)
                }
              },
              enabled = canSubmit,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("mr_login_submit_btn")
            ) {
              if (isBusy) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  text = if (isSelfCreateMode) "Creating MR ID..." else "Verifying MR ID...",
                  fontWeight = FontWeight.SemiBold
                )
              } else {
                Icon(
                  imageVector = if (isSelfCreateMode) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login,
                  contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = if (isSelfCreateMode) "Create MR ID & Load Allotments" else "Sign In & Load Allotted Consumers",
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        }
      }
    }
  }
}
