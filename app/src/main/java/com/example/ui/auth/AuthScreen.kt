package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.remote.FirestoreFieldRepository
import com.example.data.remote.isValidMrLoginId
import com.example.data.remote.normalizeMrLoginId
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd

enum class LoginPortalRole {
  ADMIN,
  MR
}

data class PendingMrPortalRequest(
  val mrLoginId: String,
  val mrPassword: String,
  val isSelfCreate: Boolean = false,
  val mrName: String = "",
  val rosterId: String = "",
  val openCreateModeOnly: Boolean = false
)

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope
) {
  if (Firebase.auth.currentUser != null) {
    onAuthSuccess()
    return
  }
  val clientId = try {
    context.getString(R.string.default_web_client_id)
  } catch (_: Exception) {
    onUnauthenticated()
    return
  }
  val googleIdOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(true)
    .setServerClientId(clientId)
    .setAutoSelectEnabled(true)
    .build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleIdOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(context, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onUnauthenticated()
      }
    } catch (_: NoCredentialException) {
      onUnauthenticated()
    } catch (_: Exception) {
      onUnauthenticated()
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {}
) {
  val clientId = try {
    context.getString(R.string.default_web_client_id)
  } catch (_: Exception) {
    onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()

  scope.launch {
    try {
      val activity = context as? Activity
      val cred = if (activity != null) {
        credentialManager.getCredential(activity, request).credential
      } else {
        credentialManager.getCredential(context, request).credential
      }
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("Unexpected credential type received.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: NoCredentialException) {
      Log.w("Auth", "No Google credentials available on device: ${e.message}", e)
      onAuthError("No Google account found on this device. Add a Google account in device Settings and try again.")
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
    }
  }
}

fun signOut(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {}
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}

@Composable
fun PortalRoleSelector(
  selectedRole: LoginPortalRole,
  onSelectRole: (LoginPortalRole) -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(4.dp)
    ) {
      LoginRoleOptionPill(
        label = "Admin Login",
        icon = Icons.Default.SupervisorAccount,
        selected = selectedRole == LoginPortalRole.ADMIN,
        onClick = { onSelectRole(LoginPortalRole.ADMIN) },
        modifier = Modifier
          .weight(1f)
          .testTag("auth_mode_admin_tab")
      )
      LoginRoleOptionPill(
        label = "MR Login",
        icon = Icons.Default.Badge,
        selected = selectedRole == LoginPortalRole.MR,
        onClick = { onSelectRole(LoginPortalRole.MR) },
        modifier = Modifier
          .weight(1f)
          .testTag("auth_mode_mr_tab")
      )
    }
  }
}

@Composable
private fun LoginRoleOptionPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
      )
      Spacer(Modifier.width(6.dp))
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

@Composable
fun AuthScreen(
  initialRole: LoginPortalRole = LoginPortalRole.ADMIN,
  skipAutoSignIn: Boolean = false,
  initialInfoMessage: String? = null,
  onAuthSuccess: (role: LoginPortalRole, pendingMrRequest: PendingMrPortalRequest?) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val focusManager = LocalFocusManager.current

  var selectedRole by rememberSaveable(initialRole) { mutableStateOf(initialRole) }
  var isMrSelfCreateMode by rememberSaveable { mutableStateOf(false) }
  var mrFullName by remember { mutableStateOf("") }
  var mrLoginId by remember { mutableStateOf("") }
  var mrPassword by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }

  var isCheckingAutoSignIn by remember { mutableStateOf(!skipAutoSignIn) }
  var isSigningIn by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var infoMessage by remember(initialInfoMessage) { mutableStateOf(initialInfoMessage) }

  LaunchedEffect(skipAutoSignIn) {
    if (skipAutoSignIn) {
      isCheckingAutoSignIn = false
    } else {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          scope.launch {
            val user = Firebase.auth.currentUser
            val isMaster = FirestoreFieldRepository.create(context)
              .isAuthorizedMasterEmail(user?.email, user?.isEmailVerified == true)
            isCheckingAutoSignIn = false
            val detectedRole = if (isMaster) LoginPortalRole.ADMIN else LoginPortalRole.MR
            onAuthSuccess(detectedRole, null)
          }
        },
        onUnauthenticated = {
          isCheckingAutoSignIn = false
        },
        scope = scope
      )
    }
  }

  fun launchAdminGoogleSignIn() {
    errorMessage = null
    infoMessage = null
    isSigningIn = true
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        scope.launch {
          val user = Firebase.auth.currentUser
          val isMaster = FirestoreFieldRepository.create(context)
            .isAuthorizedMasterEmail(user?.email, user?.isEmailVerified == true)
          if (isMaster) {
            isSigningIn = false
            onAuthSuccess(LoginPortalRole.ADMIN, null)
          } else {
            val signedEmail = user?.email.orEmpty()
            signOut(credentialManager = credentialManager, scope = scope) {
              isSigningIn = false
              errorMessage = if (signedEmail.isNotBlank()) {
                "'$signedEmail' is not an authorized Master Admin Google account. Ask an active Master Admin to authorize it, or use MR Login."
              } else {
                "An authorized Master Admin Google account is required for Admin Login."
              }
            }
          }
        }
      },
      onAuthError = { msg ->
        isSigningIn = false
        errorMessage = msg
      },
      scope = scope,
      onAuthCancelled = {
        isSigningIn = false
      }
    )
  }

  fun launchMrPortalSignIn() {
    focusManager.clearFocus()
    val cleanId = normalizeMrLoginId(mrLoginId)
    val cleanName = mrFullName.trim()
    if (isMrSelfCreateMode && cleanName.isBlank()) {
      errorMessage = "Please enter your MR Name to link your credentials with Master Admin."
      return
    }
    if (!isValidMrLoginId(cleanId)) {
      errorMessage = "Enter a valid MR Login ID (3–40 characters: lowercase letters, numbers, _ or -)."
      return
    }
    if (mrPassword.trim().length < 4 && isMrSelfCreateMode) {
      errorMessage = "Create a password of at least 4 characters."
      return
    } else if (mrPassword.isBlank()) {
      errorMessage = "Please enter your MR password."
      return
    }
    errorMessage = null
    isSigningIn = true
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isSigningIn = false
        onAuthSuccess(
          LoginPortalRole.MR,
          PendingMrPortalRequest(
            mrLoginId = cleanId,
            mrPassword = mrPassword,
            isSelfCreate = isMrSelfCreateMode,
            mrName = cleanName
          )
        )
      },
      onAuthError = { msg ->
        isSigningIn = false
        errorMessage = msg
      },
      scope = scope,
      onAuthCancelled = {
        isSigningIn = false
      }
    )
  }

  fun launchMrCreateWithDropdownSignIn() {
    focusManager.clearFocus()
    errorMessage = null
    isSigningIn = true
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isSigningIn = false
        onAuthSuccess(
          LoginPortalRole.MR,
          PendingMrPortalRequest(
            mrLoginId = "",
            mrPassword = "",
            isSelfCreate = true,
            openCreateModeOnly = true
          )
        )
      },
      onAuthError = { msg ->
        isSigningIn = false
        errorMessage = msg
      },
      scope = scope,
      onAuthCancelled = {
        isSigningIn = false
      }
    )
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color(0xFF0A4D68),
            Color(0xFF073A50),
            Color(0xFF042636)
          )
        )
      )
      .statusBarsPadding()
      .imePadding()
      .padding(20.dp)
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
    ) {
      Surface(
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 8.dp,
        border = BorderStroke(3.dp, Color(0xFFFBBF24)),
        modifier = Modifier.size(84.dp)
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_subdivision_logo),
          contentDescription = "Barpeta Electrical Sub Division Logo",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
        )
      }

      Spacer(Modifier.height(14.dp))

      Text(
        text = "FIELD VERIFICATION PORTAL",
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.4.sp,
        color = Color(0xFFFCD34D),
        fontWeight = FontWeight.SemiBold
      )

      Spacer(Modifier.height(4.dp))

      Text(
        text = "Barpeta Electrical Sub Division",
        style = MaterialTheme.typography.headlineSmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )

      Spacer(Modifier.height(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Lightbulb,
          contentDescription = null,
          tint = Color(0xFFFDE68A),
          modifier = Modifier.size(14.dp)
        )
        Text(
          text = "Idea -By Mithun Basak",
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.88f)
        )
      }

      Spacer(Modifier.height(20.dp))

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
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
            onSelectRole = { role ->
              selectedRole = role
              errorMessage = null
            }
          )

          if (selectedRole == LoginPortalRole.ADMIN) {
            Text(
              text = "Sign in with an authorized Master Admin Google account to create MR Login IDs, allot consumers, manage Master Gmail IDs, and review all field submissions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AuthFeatureItem(
              icon = Icons.Default.SupervisorAccount,
              title = "Master Reviewer Hub",
              subtitle = "Verify MR responses & export combined Master Excel"
            )
            AuthFeatureItem(
              icon = Icons.Default.CloudDone,
              title = "MR Credential & Bucket Control",
              subtitle = "Create per-MR login IDs and allot exact consumer lists"
            )
            AuthFeatureItem(
              icon = Icons.Default.Security,
              title = "Verified Admin Access",
              subtitle = "Supports primary and co-admin Master Gmail IDs"
            )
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
                LoginRoleOptionPill(
                  label = "Sign In",
                  icon = Icons.AutoMirrored.Filled.Login,
                  selected = !isMrSelfCreateMode,
                  onClick = {
                    isMrSelfCreateMode = false
                    errorMessage = null
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("auth_mr_existing_tab")
                )
                LoginRoleOptionPill(
                  label = "Create My ID",
                  icon = Icons.Default.PersonAdd,
                  selected = isMrSelfCreateMode,
                  onClick = {
                    isMrSelfCreateMode = true
                    errorMessage = null
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("auth_mr_create_tab")
                )
              }
            }

            Text(
              text = if (isMrSelfCreateMode) {
                "Choose your own MR Login ID and password. Your new credentials will sync to Master Admin automatically."
              } else {
                "Enter your MR Login ID and password (created by Admin or self-created) to load your allotted consumers."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isMrSelfCreateMode) {
              OutlinedButton(
                onClick = { launchMrCreateWithDropdownSignIn() },
                enabled = !isCheckingAutoSignIn && !isSigningIn,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("auth_load_mr_dropdown_btn")
              ) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Select MR Name from Master List (Google)",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  fontWeight = FontWeight.Medium
                )
              }

              OutlinedTextField(
                value = mrFullName,
                onValueChange = {
                  mrFullName = it
                  if (errorMessage != null) errorMessage = null
                },
                label = { Text("Or Type Your MR Name") },
                placeholder = { Text("Exact name from Excel, e.g. Rajesh Kumar") },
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
                  .testTag("auth_mr_name_input")
              )
            }

            OutlinedTextField(
              value = mrLoginId,
              onValueChange = {
                mrLoginId = it
                if (errorMessage != null) errorMessage = null
              },
              label = { Text(if (isMrSelfCreateMode) "Choose MR Login ID (3–40 chars)" else "Unique MR Login ID") },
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
              value = mrPassword,
              onValueChange = {
                mrPassword = it
                if (errorMessage != null) errorMessage = null
              },
              label = { Text(if (isMrSelfCreateMode) "Create Password (min 4 chars)" else "Password") },
              placeholder = {
                Text(if (isMrSelfCreateMode) "Choose your own password" else "Enter your MR password")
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
                  if (!isCheckingAutoSignIn && !isSigningIn && mrLoginId.isNotBlank() && mrPassword.isNotBlank()) {
                    launchMrPortalSignIn()
                  }
                }
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("mr_login_password_input")
            )
          }

          if (!infoMessage.isNullOrBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = infoMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp)
              )
            }
          }

          if (!errorMessage.isNullOrBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
              )
            }
          }

          if (selectedRole == LoginPortalRole.ADMIN) {
            Button(
              onClick = { launchAdminGoogleSignIn() },
              enabled = !isCheckingAutoSignIn && !isSigningIn,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("google_sign_in_button")
            ) {
              if (isCheckingAutoSignIn || isSigningIn) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(if (isCheckingAutoSignIn) "Checking session..." else "Signing in as Admin...")
              } else {
                Icon(Icons.Default.SupervisorAccount, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Admin Sign In with Google",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
            androidx.compose.material3.TextButton(
              onClick = {
                val opened = runCatching {
                  val intent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                    putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
                  }
                  context.startActivity(intent)
                }.isSuccess
                if (!opened) {
                  errorMessage = "Open Android Settings > Accounts to add or create a Google account."
                }
              },
              modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .testTag("auth_add_google_account_btn")
            ) {
              Text(
                text = "Add / Create Google Account on Phone",
                style = MaterialTheme.typography.labelMedium
              )
            }
          } else {
            val canSubmitMr = !isCheckingAutoSignIn && !isSigningIn &&
              mrLoginId.isNotBlank() && mrPassword.isNotBlank() &&
              (!isMrSelfCreateMode || mrFullName.isNotBlank())
            Button(
              onClick = { launchMrPortalSignIn() },
              enabled = canSubmitMr,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("mr_login_submit_btn")
            ) {
              if (isCheckingAutoSignIn || isSigningIn) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(if (isCheckingAutoSignIn) "Checking session..." else "Connecting MR Portal...")
              } else {
                Icon(
                  imageVector = if (isMrSelfCreateMode) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login,
                  contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = if (isMrSelfCreateMode) "Create My MR ID & Sign In" else "MR Sign In",
                  style = MaterialTheme.typography.titleSmall,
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

@Composable
private fun AuthFeatureItem(
  icon: ImageVector,
  title: String,
  subtitle: String
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth()
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      modifier = Modifier.size(34.dp)
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp)
        )
      }
    }
    Spacer(Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
