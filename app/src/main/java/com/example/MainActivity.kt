package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppThemeMode
import com.example.data.local.MrPreferences
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.FirestoreFieldRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.LoginPortalRole
import com.example.ui.auth.PendingMrPortalRequest
import com.example.ui.auth.signOut
import com.example.ui.components.AddManualConsumerDialog
import com.example.ui.components.ExcelImportMappingDialog
import com.example.ui.components.MasterEmailManagerDialog
import com.example.ui.components.MrSessionDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.FieldVisitQueueScreen
import com.example.ui.screens.InspectionFormScreen
import com.example.ui.screens.MasterConsoleTab
import com.example.ui.screens.MasterExcelScreen
import com.example.ui.screens.MasterReviewScreen
import com.example.ui.screens.MrDashboardScreen
import com.example.ui.screens.MrLoginScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.GridPulseTheme
import com.example.ui.viewmodel.FieldVisitViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val ROUTE_MR_DASHBOARD = "mr_dashboard"
const val ROUTE_QUEUE = "field_visit_queue"
const val ROUTE_MASTER_EXCEL = "master_excel_hub"
const val ROUTE_MASTER_REVIEW = "master_review_hub"
const val ROUTE_ANALYTICS = "analytics_summary"
const val ROUTE_SETTINGS = "settings_screen"
const val ROUTE_INSPECTION = "inspection_form/{consumerId}"

private data class TopLevelTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val mrPrefs = remember(context) { MrPreferences(context.applicationContext) }
      val appSettings by mrPrefs.appSettings.collectAsStateWithLifecycle(initialValue = com.example.data.local.AppSettings())
      val isDark = when (appSettings.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
      }

      GridPulseTheme(darkTheme = isDark) {
        AppAuthGate()
      }
    }
  }
}

@Composable
private fun AppAuthGate() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var pendingMrRequest by remember { mutableStateOf<PendingMrPortalRequest?>(null) }
  var preferredAuthRole by remember { mutableStateOf(LoginPortalRole.ADMIN) }
  var skipAutoSignInOnce by remember { mutableStateOf(false) }
  var resolvedMasterHint by remember { mutableStateOf<Boolean?>(null) }
  var authInfoNotice by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      val nextUser = auth.currentUser
      if (nextUser?.uid != currentUser?.uid) {
        resolvedMasterHint = null
      }
      currentUser = nextUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose {
      Firebase.auth.removeAuthStateListener(listener)
    }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      initialRole = preferredAuthRole,
      skipAutoSignIn = skipAutoSignInOnce,
      initialInfoMessage = authInfoNotice,
      onAuthSuccess = { role, mrRequest ->
        skipAutoSignInOnce = false
        authInfoNotice = null
        preferredAuthRole = role
        resolvedMasterHint = (role == LoginPortalRole.ADMIN)
        if (role == LoginPortalRole.MR && mrRequest != null) {
          pendingMrRequest = mrRequest
        }
        currentUser = Firebase.auth.currentUser
      }
    )
  } else {
    val uid = user.uid
    val email = user.email.orEmpty()
    val displayName = user.displayName.orEmpty()
    val emailVerified = user.isEmailVerified

    LaunchedEffect(uid, email, emailVerified) {
      if (resolvedMasterHint == null) {
        resolvedMasterHint = FirestoreFieldRepository.create(context)
          .isAuthorizedMasterEmail(email, emailVerified)
      }
    }

    val initialIsMaster = resolvedMasterHint
    if (initialIsMaster == null) {
      Box(
        contentAlignment = androidx.compose.ui.Alignment.Center,
        modifier = Modifier.fillMaxSize()
      ) {
        androidx.compose.material3.CircularProgressIndicator()
      }
    } else {
      key(uid) {
        val viewModel: FieldVisitViewModel = viewModel(
          key = uid,
          factory = FieldVisitViewModel.factory(
            context = context,
            uid = uid,
            email = email,
            displayName = displayName,
            emailVerified = emailVerified,
            initialIsMasterReviewer = initialIsMaster
          )
        )
        GridPulseApp(
          viewModel = viewModel,
          pendingMrRequest = pendingMrRequest,
          onConsumePendingMrRequest = { pendingMrRequest = null },
          onSignOutClick = { targetRole, notice ->
            preferredAuthRole = targetRole
            skipAutoSignInOnce = true
            authInfoNotice = notice
            pendingMrRequest = null
            resolvedMasterHint = null
            signOut(credentialManager = credentialManager, scope = scope)
          }
        )
      }
    }
  }
}

@Composable
fun GridPulseApp(
  viewModel: FieldVisitViewModel,
  pendingMrRequest: PendingMrPortalRequest? = null,
  onConsumePendingMrRequest: () -> Unit = {},
  onSignOutClick: (LoginPortalRole, String?) -> Unit
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  var startMrInCreateMode by remember { mutableStateOf(false) }

  LaunchedEffect(pendingMrRequest, uiState.isMasterReviewer) {
    val pending = pendingMrRequest ?: return@LaunchedEffect
    onConsumePendingMrRequest()
    if (!uiState.isMasterReviewer) {
      if (pending.openCreateModeOnly) {
        startMrInCreateMode = true
      } else if (pending.isSelfCreate) {
        startMrInCreateMode = true
        viewModel.registerOwnMrCredentials(
          rawMrLoginId = pending.mrLoginId,
          mrName = pending.mrName,
          password = pending.mrPassword,
          preferredRosterId = pending.rosterId
        )
      } else {
        startMrInCreateMode = false
        viewModel.loginWithMrCredentials(pending.mrLoginId, pending.mrPassword)
      }
    }
  }

  if (!uiState.isMasterReviewer && !uiState.mrCloudSession.isLoggedIn) {
    MrLoginScreen(
      divisionHeading = uiState.appSettings.divisionHeading,
      googleUserEmail = uiState.currentUserEmail,
      initialMrLoginId = pendingMrRequest?.mrLoginId.orEmpty(),
      initialSelfCreateMode = startMrInCreateMode,
      mrRosterList = uiState.mrRosterList,
      isBusy = uiState.isMrLoggingIn,
      errorMessage = uiState.mrLoginError,
      onLoginSubmit = viewModel::loginWithMrCredentials,
      onRegisterOwnSubmit = viewModel::registerOwnMrCredentials,
      onClearError = viewModel::clearMrLoginError,
      onSwitchGoogleAccount = {
        scope.launch {
          viewModel.prepareForGoogleSignOut()
          onSignOutClick(LoginPortalRole.MR, null)
        }
      },
      onSwitchToAdminLogin = {
        scope.launch {
          viewModel.prepareForGoogleSignOut()
          onSignOutClick(LoginPortalRole.ADMIN, null)
        }
      }
    )
  } else {
    GridPulseMainContent(
      uiState = uiState,
      viewModel = viewModel,
      onSignOutClick = {
        onSignOutClick(if (uiState.isMasterReviewer) LoginPortalRole.ADMIN else LoginPortalRole.MR, null)
      },
      onMasterSwitchSignOutClick = { newEmail ->
        scope.launch {
          viewModel.prepareForGoogleSignOut()
          onSignOutClick(
            LoginPortalRole.ADMIN,
            "Master Gmail changed to $newEmail. Sign in with $newEmail to continue."
          )
        }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GridPulseMainContent(
  uiState: com.example.ui.viewmodel.FieldVisitUiState,
  viewModel: FieldVisitViewModel,
  onSignOutClick: () -> Unit,
  onMasterSwitchSignOutClick: (newEmail: String) -> Unit
) {
  val navController = rememberNavController()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var showAddManualDialog by remember { mutableStateOf(false) }
  var showMrSessionDialog by remember { mutableStateOf(false) }
  var showMasterEmailManagerDialog by remember { mutableStateOf(false) }
  var pendingMasterExportResponses by remember { mutableStateOf<List<CloudFieldResponse>>(emptyList()) }
  var requestedMasterTab by remember { mutableStateOf<MasterConsoleTab?>(null) }

  LaunchedEffect(uiState.message) {
    val msg = uiState.message
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  val importExcelLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      viewModel.importSpreadsheetFromUri(uri, context.contentResolver)
    }
  }

  val exportXlsxLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  ) { uri ->
    if (uri != null) {
      viewModel.exportReportXlsxToUri(uri, context.contentResolver)
    }
  }

  val exportCsvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv")
  ) { uri ->
    if (uri != null) {
      viewModel.exportReportCsvToUri(uri, context.contentResolver)
    }
  }

  val exportMasterCloudXlsxLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  ) { uri ->
    if (uri != null) {
      viewModel.exportMasterCloudXlsxToUri(uri, context.contentResolver, pendingMasterExportResponses)
    }
  }

  val exportMasterCloudCsvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv")
  ) { uri ->
    if (uri != null) {
      viewModel.exportMasterCloudCsvToUri(uri, context.contentResolver, pendingMasterExportResponses)
    }
  }

  val exportTemplateLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
  ) { uri ->
    if (uri != null) {
      viewModel.exportSampleTemplateToUri(uri, context.contentResolver)
    }
  }

  fun launchImportPicker() {
    importExcelLauncher.launch(
      arrayOf(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
        "text/plain",
        "*/*"
      )
    )
  }

  fun launchXlsxExport() {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    exportXlsxLauncher.launch("FieldVisit_Report_$stamp.xlsx")
  }

  fun launchCsvExport() {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    exportCsvLauncher.launch("FieldVisit_Report_$stamp.csv")
  }

  fun launchTemplateExport() {
    exportTemplateLauncher.launch("Master_Consumer_Template.xlsx")
  }

  fun launchMasterCloudXlsxExport(responses: List<CloudFieldResponse>) {
    pendingMasterExportResponses = responses
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    exportMasterCloudXlsxLauncher.launch("Master_Cloud_Report_$stamp.xlsx")
  }

  fun launchMasterCloudCsvExport(responses: List<CloudFieldResponse>) {
    pendingMasterExportResponses = responses
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    exportMasterCloudCsvLauncher.launch("Master_Cloud_Report_$stamp.csv")
  }

  fun shareXlsxReport() {
    scope.launch {
      val uri = viewModel.createShareableXlsxUri(context)
      if (uri != null) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, "Field Visit Inspection Report")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Field Report (.xlsx)"))
      }
    }
  }

  fun shareMasterCloudXlsxReport(responses: List<CloudFieldResponse>) {
    scope.launch {
      val uri = viewModel.createShareableMasterCloudXlsxUri(context, responses)
      if (uri != null) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, "Master Central Field Visit Report")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Master Cloud Report (.xlsx)"))
      }
    }
  }

  val homeRoute = remember(uiState.isMasterReviewer) {
    if (uiState.isMasterReviewer) ROUTE_QUEUE else ROUTE_MR_DASHBOARD
  }

  val tabs = remember(uiState.isMasterReviewer) {
    buildList {
      if (!uiState.isMasterReviewer) {
        add(
          TopLevelTab(
            route = ROUTE_MR_DASHBOARD,
            label = "Dashboard",
            selectedIcon = Icons.Filled.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard,
            testTag = "nav_tab_mr_dashboard"
          )
        )
      }
      add(
        TopLevelTab(
          route = ROUTE_QUEUE,
          label = "Field Visit",
          selectedIcon = Icons.Filled.AssignmentTurnedIn,
          unselectedIcon = Icons.Outlined.AssignmentTurnedIn,
          testTag = "nav_tab_field_visit"
        )
      )
      if (uiState.isMasterReviewer) {
        add(
          TopLevelTab(
            route = ROUTE_MASTER_REVIEW,
            label = "Master",
            selectedIcon = Icons.Filled.SupervisorAccount,
            unselectedIcon = Icons.Outlined.SupervisorAccount,
            testTag = "nav_tab_master_review"
          )
        )
      }
      add(
        TopLevelTab(
          route = ROUTE_MASTER_EXCEL,
          label = "Excel",
          selectedIcon = Icons.Filled.TableChart,
          unselectedIcon = Icons.Outlined.TableChart,
          testTag = "nav_tab_master_excel"
        )
      )
      add(
        TopLevelTab(
          route = ROUTE_ANALYTICS,
          label = "Summary",
          selectedIcon = Icons.Filled.Analytics,
          unselectedIcon = Icons.Outlined.Analytics,
          testTag = "nav_tab_analytics"
        )
      )
      add(
        TopLevelTab(
          route = ROUTE_SETTINGS,
          label = "Setting",
          selectedIcon = Icons.Filled.Settings,
          unselectedIcon = Icons.Outlined.Settings,
          testTag = "nav_tab_settings"
        )
      )
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val isTopLevel = currentRoute == ROUTE_MR_DASHBOARD ||
    currentRoute == ROUTE_QUEUE ||
    currentRoute == ROUTE_MASTER_REVIEW ||
    currentRoute == ROUTE_MASTER_EXCEL ||
    currentRoute == ROUTE_ANALYTICS ||
    currentRoute == ROUTE_SETTINGS

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      contentWindowInsets = WindowInsets.statusBars,
      topBar = {
        if (isTopLevel) {
          CenterAlignedTopAppBar(
            title = {
              Text(
                text = if (currentRoute == ROUTE_MR_DASHBOARD) "MR Dashboard" else "Field Visit Workflow",
                style = MaterialTheme.typography.titleLarge
              )
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.background
            )
          )
        }
      },
      bottomBar = {
        if (isTopLevel && !useNavRail) {
          NavigationBar(windowInsets = WindowInsets.navigationBars) {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationBarItem(
                selected = selected,
                onClick = {
                  if (!selected) {
                    navController.navigate(tab.route) {
                      popUpTo(homeRoute) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label
                  )
                },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (isTopLevel && useNavRail) {
          NavigationRail {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = {
                  if (!selected) {
                    navController.navigate(tab.route) {
                      popUpTo(homeRoute) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label
                  )
                },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f)) {
          NavHost(
            navController = navController,
            startDestination = homeRoute
          ) {
            composable(ROUTE_MR_DASHBOARD) {
              MrDashboardScreen(
                uiState = uiState,
                onOpenInspectionForm = { id ->
                  navController.navigate("inspection_form/$id")
                },
                onQuickUpdateStatus = { updated ->
                  viewModel.saveInspection(updated) {}
                },
                onSyncAllCloud = viewModel::syncAllVisitedToCloud
              )
            }

            composable(ROUTE_QUEUE) {
              FieldVisitQueueScreen(
                uiState = uiState,
                onSearchChange = viewModel::onSearchQueryChange,
                onFilterChange = viewModel::onStatusFilterChange,
                onMrFilterChange = viewModel::onMrFilterChange,
                onDtrFilterChange = viewModel::onDtrFilterChange,
                onConsumerClick = { id ->
                  navController.navigate("inspection_form/$id")
                },
                onImportExcelClick = { launchImportPicker() },
                onLoadSampleClick = viewModel::loadSampleMasterList,
                onAddManualClick = { showAddManualDialog = true },
                onEditActiveMrClick = { showMrSessionDialog = true }
              )
            }

            if (uiState.isMasterReviewer) {
              composable(ROUTE_MASTER_REVIEW) {
                MasterReviewScreen(
                  uiState = uiState,
                  requestedTab = requestedMasterTab,
                  onRequestedTabConsumed = { requestedMasterTab = null },
                  onSubmitReview = viewModel::submitMasterReview,
                  onExportMasterXlsx = { responses -> launchMasterCloudXlsxExport(responses) },
                  onExportMasterCsv = { responses -> launchMasterCloudCsvExport(responses) },
                  onShareMasterXlsx = { responses -> shareMasterCloudXlsxReport(responses) },
                  onCreateOrUpdateMrAccount = viewModel::createOrUpdateMrAccount,
                  onToggleMrActive = viewModel::toggleMrAccountActive,
                  onDeleteMrAccount = viewModel::deleteMrAccount,
                  onSelectAllotmentMr = viewModel::selectMasterAllotmentMr,
                  onAutoAllotFromExcel = viewModel::autoAllotFromMasterExcel,
                  onAllotConsumersToMr = { id, name, list, replace ->
                    viewModel.allotConsumersToSelectedMr(id, name, list, replace)
                  },
                  onRemoveAllottedConsumer = viewModel::removeAllottedConsumer,
                  onManageMasterGmailsClick = { showMasterEmailManagerDialog = true },
                  onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
              }
            }

            composable(ROUTE_MASTER_EXCEL) {
              MasterExcelScreen(
                uiState = uiState,
                onImportExcelClick = { launchImportPicker() },
                onExportXlsxClick = { launchXlsxExport() },
                onExportCsvClick = { launchCsvExport() },
                onShareXlsxClick = { shareXlsxReport() },
                onDownloadTemplateClick = { launchTemplateExport() },
                onLoadSampleClick = viewModel::loadSampleMasterList,
                onAddManualClick = { showAddManualDialog = true },
                onDeleteConsumer = viewModel::deleteConsumer,
                onClearAllClick = viewModel::clearAllConsumers,
                onOpenConsumer = { id ->
                  navController.navigate("inspection_form/$id")
                },
                onCreateOrUpdateMrAccount = viewModel::createOrUpdateMrAccount,
                onAutoAllotFromExcel = viewModel::autoAllotFromMasterExcel,
                onOpenMasterMrIds = {
                  requestedMasterTab = MasterConsoleTab.MR_IDS
                  navController.navigate(ROUTE_MASTER_REVIEW) {
                    popUpTo(ROUTE_QUEUE) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
              )
            }

            composable(ROUTE_ANALYTICS) {
              AnalyticsScreen(uiState = uiState)
            }

            composable(ROUTE_SETTINGS) {
              SettingsScreen(
                uiState = uiState,
                onSaveDivisionHeading = viewModel::updateDivisionHeading,
                onEditMrClick = { showMrSessionDialog = true },
                onToggleShowMrUnderLogo = viewModel::updateShowMrUnderLogo,
                onToggleRequireLocation = viewModel::updateRequireLocationBeforeSave,
                onToggleAutoCaptureLocation = viewModel::updateAutoCaptureLocation,
                onToggleRequirePhotoForRunning = viewModel::updateRequirePhotoForRunning,
                onToggleShowGpsOnCards = viewModel::updateShowGpsOnCards,
                onThemeModeChange = viewModel::updateThemeMode,
                onDefaultExportFormatChange = viewModel::updateDefaultExportFormat,
                onResetDefaults = viewModel::resetSettingsToDefaults,
                onSyncAllCloudClick = viewModel::syncAllVisitedToCloud,
                onUpdateOwnMrCredentials = viewModel::updateOwnMrCredentials,
                onManageMasterGmailsClick = { showMasterEmailManagerDialog = true },
                onLogoutMrSessionClick = { viewModel.logoutMrSession() },
                onSignOutClick = {
                  scope.launch {
                    viewModel.prepareForGoogleSignOut()
                    onSignOutClick()
                  }
                }
              )
            }

            composable(
              route = ROUTE_INSPECTION,
              arguments = listOf(navArgument("consumerId") { type = NavType.LongType })
            ) { backStackEntry ->
              val consumerId = backStackEntry.arguments?.getLong("consumerId") ?: -1L
              val consumer by viewModel.observeConsumer(consumerId)
                .collectAsStateWithLifecycle(initialValue = uiState.allConsumers.firstOrNull { it.id == consumerId })

              InspectionFormScreen(
                consumer = consumer,
                appSettings = uiState.appSettings,
                knownVillages = uiState.villages,
                knownDtrs = uiState.dtrNumbers,
                allConsumers = uiState.allConsumers,
                onBack = { navController.popBackStack() },
                onSave = { updated, moveToNext ->
                  viewModel.saveInspection(updated) { nextId ->
                    if (moveToNext && nextId != null) {
                      navController.navigate("inspection_form/$nextId") {
                        popUpTo("inspection_form/$consumerId") { inclusive = true }
                      }
                    } else {
                      navController.popBackStack()
                    }
                  }
                }
              )
            }
          }
        }
      }
    }
  }

  val pendingSheet = uiState.pendingSpreadsheet
  if (pendingSheet != null) {
    ExcelImportMappingDialog(
      spreadsheet = pendingSheet,
      mapping = uiState.pendingMapping,
      onMappingChange = viewModel::updatePendingMapping,
      onConfirm = viewModel::confirmImport,
      onDismiss = viewModel::dismissImportPreview
    )
  }

  if (showAddManualDialog) {
    AddManualConsumerDialog(
      defaultMrName = uiState.activeMrSessionName,
      onDismiss = { showAddManualDialog = false },
      onSave = { mr, no, name, addr, vil, mob, dtr, meter, cat, load, connStatus ->
        viewModel.addManualConsumer(
          mrName = mr,
          consumerNo = no,
          consumerName = name,
          address = addr,
          village = vil,
          mobileNo = mob,
          dtrNo = dtr,
          meterNo = meter,
          category = cat,
          load = load,
          masterConnectionStatus = connStatus
        )
      }
    )
  }

  if (showMrSessionDialog) {
    MrSessionDialog(
      currentMr = uiState.activeMrSessionName.ifBlank { uiState.mrNames.firstOrNull().orEmpty() },
      onDismiss = { showMrSessionDialog = false },
      onSave = viewModel::setActiveMrSessionName
    )
  }

  if (showMasterEmailManagerDialog && uiState.isMasterReviewer) {
    MasterEmailManagerDialog(
      currentUserEmail = uiState.currentUserEmail,
      masterAdmins = uiState.masterAdmins,
      isBusy = uiState.isSyncing,
      onDismiss = { showMasterEmailManagerDialog = false },
      onAddOrChangeMasterEmail = { targetEmail, displayName, deactivateCurrent, onDone ->
        viewModel.addOrChangeMasterAdminEmail(
          targetEmail = targetEmail,
          displayName = displayName,
          deactivateCurrentEmail = deactivateCurrent
        ) { switchedSelfOut, normalizedEmail ->
          onDone(switchedSelfOut, normalizedEmail)
          if (switchedSelfOut) {
            showMasterEmailManagerDialog = false
            onMasterSwitchSignOutClick(normalizedEmail)
          }
        }
      },
      onToggleMasterActive = viewModel::toggleMasterAdminActive,
      onRemoveMasterEmail = viewModel::removeMasterAdminEmail,
      onSwitchGoogleAccount = {
        scope.launch {
          viewModel.prepareForGoogleSignOut()
          onSignOutClick()
        }
      },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
  }
}
