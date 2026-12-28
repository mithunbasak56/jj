package com.example.ui.viewmodel

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.excel.ColumnMapping
import com.example.data.excel.ExcelWorkbookManager
import com.example.data.excel.ParsedSpreadsheet
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.AppThemeMode
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.DtrStatus
import com.example.data.local.ExportFormat
import com.example.data.local.MobileStatus
import com.example.data.local.MrCloudSession
import com.example.data.local.MrPreferences
import com.example.data.local.TdcReason
import com.example.data.remote.CloudAllocatedConsumer
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.CloudMasterAdmin
import com.example.data.remote.CloudMrAccount
import com.example.data.remote.CloudMrRosterEntry
import com.example.data.remote.FirestoreFieldRepository
import com.example.data.remote.ReviewStatus
import com.example.data.remote.compressMeterPhotoToBase64
import com.example.data.remote.isMasterAdminAccount
import com.example.data.remote.isValidMrLoginId
import com.example.data.remote.normalizeMasterEmail
import com.example.data.remote.normalizeMrLoginId
import com.example.data.repository.ConsumerRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VisitFilter(val label: String) {
  ALL("All"),
  PENDING("Pending"),
  RUNNING("Running"),
  TDC("TDC")
}

data class FieldStats(
  val total: Int = 0,
  val visited: Int = 0,
  val pending: Int = 0,
  val runningCount: Int = 0,
  val tdcCount: Int = 0,
  val tdcNotUse: Int = 0,
  val tdcNotFound: Int = 0,
  val tdcSmartMeterMissing: Int = 0,
  val tdcRunningOther: Int = 0,
  val mobileCorrect: Int = 0,
  val mobileWrong: Int = 0,
  val dtrOk: Int = 0,
  val dtrNotOk: Int = 0,
  val photoCount: Int = 0
)

data class CloudStreamState(
  val responses: List<CloudFieldResponse> = emptyList(),
  val error: String? = null
)

data class FieldVisitUiState(
  val allConsumers: List<ConsumerEntity> = emptyList(),
  val filteredConsumers: List<ConsumerEntity> = emptyList(),
  val mrNames: List<String> = emptyList(),
  val mrConsumerCounts: Map<String, Int> = emptyMap(),
  val dtrNumbers: List<String> = emptyList(),
  val villages: List<String> = emptyList(),
  val searchQuery: String = "",
  val selectedMr: String = "All MRs",
  val selectedDtr: String = "All DTRs",
  val selectedFilter: VisitFilter = VisitFilter.ALL,
  val activeMrSessionName: String = "",
  val mrCloudSession: MrCloudSession = MrCloudSession(),
  val isMrLoggingIn: Boolean = false,
  val mrLoginError: String? = null,
  val appSettings: AppSettings = AppSettings(),
  val stats: FieldStats = FieldStats(),
  val queueStats: FieldStats = FieldStats(),
  val pendingSpreadsheet: ParsedSpreadsheet? = null,
  val pendingMapping: ColumnMapping = ColumnMapping(),
  val isBusy: Boolean = false,
  val message: String? = null,
  // Online Multi-MR Sync & Master App Review + Allotment State
  val currentUserId: String = "",
  val currentUserEmail: String = "",
  val currentUserDisplayName: String = "",
  val isMasterReviewer: Boolean = false,
  val masterAdmins: List<CloudMasterAdmin> = emptyList(),
  val myCloudResponses: List<CloudFieldResponse> = emptyList(),
  val myCloudByConsumerNo: Map<String, CloudFieldResponse> = emptyMap(),
  val masterCloudResponses: List<CloudFieldResponse> = emptyList(),
  val masterMrAccounts: List<CloudMrAccount> = emptyList(),
  val mrRosterList: List<CloudMrRosterEntry> = emptyList(),
  val masterBucketCounts: Map<String, Int> = emptyMap(),
  val selectedMasterAllotmentMrId: String = "",
  val selectedMrAllottedConsumers: List<CloudAllocatedConsumer> = emptyList(),
  val isSyncing: Boolean = false,
  val hasLiveMasterSync: Boolean = false,
  val cloudErrorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FieldVisitViewModel(
  private val appContext: Context,
  private val repository: ConsumerRepository,
  private val mrPrefs: MrPreferences,
  private val firestoreRepo: FirestoreFieldRepository,
  val currentUserId: String,
  val currentUserEmail: String,
  val currentUserDisplayName: String,
  val isEmailVerified: Boolean,
  val initialIsMasterReviewer: Boolean = isMasterAdminAccount(currentUserEmail, isEmailVerified)
) : ViewModel() {

  companion object {
    fun factory(
      context: Context,
      uid: String,
      email: String,
      displayName: String,
      emailVerified: Boolean,
      initialIsMasterReviewer: Boolean = isMasterAdminAccount(email, emailVerified)
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val appCtx = context.applicationContext
        val db = AppDatabase.getInstance(appCtx)
        FieldVisitViewModel(
          appContext = appCtx,
          repository = ConsumerRepository(db.consumerDao()),
          mrPrefs = MrPreferences(appCtx),
          firestoreRepo = FirestoreFieldRepository.create(appCtx),
          currentUserId = uid,
          currentUserEmail = email,
          currentUserDisplayName = displayName,
          isEmailVerified = emailVerified,
          initialIsMasterReviewer = initialIsMasterReviewer
        )
      }
    }
  }

  private val searchQuery = MutableStateFlow("")
  private val selectedMr = MutableStateFlow("All MRs")
  private val selectedDtr = MutableStateFlow("All DTRs")
  private val selectedFilter = MutableStateFlow(VisitFilter.ALL)
  private val pendingSpreadsheet = MutableStateFlow<ParsedSpreadsheet?>(null)
  private val pendingMapping = MutableStateFlow(ColumnMapping())
  private val isBusy = MutableStateFlow(false)
  private val isSyncing = MutableStateFlow(false)
  private val isMrLoggingIn = MutableStateFlow(false)
  private val mrLoginError = MutableStateFlow<String?>(null)
  private val message = MutableStateFlow<String?>(null)
  private val cloudBucketError = MutableStateFlow<String?>(null)
  private val masterBucketCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
  private val selectedMasterAllotmentMrId = MutableStateFlow("")
  private val isSelfUpdatingCredentials = MutableStateFlow(false)
  private val isSelfSwitchingMasterEmail = MutableStateFlow(false)
  private val autoSyncMutex = Mutex()
  private val lastSyncAttemptByConsumer = mutableMapOf<String, Pair<Long, Long>>()
  private val syncedInspectedAtByConsumer = mutableMapOf<String, Long>()
  private val inFlightSaveKeys = mutableSetOf<String>()
  private val autoAllottedSelfMrIds = mutableSetOf<String>()

  private val isMasterReviewerFlow: StateFlow<Boolean> =
    if (currentUserId.isBlank()) {
      MutableStateFlow(false)
    } else {
      firestoreRepo.observeIsAuthorizedMasterEmail(currentUserEmail, isEmailVerified)
        .catch { emit(initialIsMasterReviewer) }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.Eagerly,
          initialValue = initialIsMasterReviewer
        )
    }

  private val myCloudStateFlow: StateFlow<CloudStreamState> =
    if (currentUserId.isBlank()) {
      MutableStateFlow(CloudStreamState())
    } else {
      firestoreRepo.observeMyResponses(currentUserId)
        .map { CloudStreamState(responses = it) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          emit(CloudStreamState(error = rootError.message ?: "Unable to sync your cloud responses"))
        }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(5000L),
          initialValue = CloudStreamState()
        )
    }

  private val masterCloudStateFlow: StateFlow<CloudStreamState> =
    isMasterReviewerFlow
      .flatMapLatest { isMaster ->
        if (!isMaster) {
          flowOf(CloudStreamState())
        } else {
          firestoreRepo.observeAllResponsesForMaster()
            .map { CloudStreamState(responses = it) }
            .catch { error ->
              if (isSelfSwitchingMasterEmail.value) {
                emit(CloudStreamState())
                return@catch
              }
              val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              val rootError = firestoreError ?: error
              emit(CloudStreamState(error = rootError.message ?: "Unable to load Master cloud feed"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudStreamState()
      )

  private val masterMrAccountsFlow: StateFlow<List<CloudMrAccount>> =
    isMasterReviewerFlow
      .flatMapLatest { isMaster ->
        if (!isMaster) flowOf(emptyList())
        else firestoreRepo.observeAllMrAccountsForMaster().catch { emit(emptyList()) }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
      )

  private val masterAdminsFlow: StateFlow<List<CloudMasterAdmin>> =
    isMasterReviewerFlow
      .flatMapLatest { isMaster ->
        if (!isMaster) flowOf(emptyList())
        else firestoreRepo.observeMasterAdmins().catch { emit(emptyList()) }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
      )

  private val selectedMrAllottedConsumersFlow: StateFlow<List<CloudAllocatedConsumer>> =
    combine(isMasterReviewerFlow, selectedMasterAllotmentMrId) { isMaster, mrId -> isMaster to mrId }
      .flatMapLatest { (isMaster, mrId) ->
        if (!isMaster || mrId.isBlank()) flowOf(emptyList())
        else firestoreRepo.observeAllottedConsumersForMrByMaster(mrId).catch { emit(emptyList()) }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
      )

  private val mrRosterFlow: StateFlow<List<CloudMrRosterEntry>> =
    if (currentUserId.isBlank()) {
      MutableStateFlow(emptyList())
    } else {
      firestoreRepo.observeMrRoster()
        .catch { emit(emptyList()) }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(5000L),
          initialValue = emptyList()
        )
    }

  init {
    if (currentUserId.isNotBlank()) {
      viewModelScope.launch {
        firestoreRepo.upsertUserProfile(currentUserDisplayName.ifBlank { "Field MR" })
      }
    }

    // Master Admin: manage MR accounts, bucket counts, and auto-allot self-registered MRs
    viewModelScope.launch {
      isMasterReviewerFlow
        .flatMapLatest { isMaster ->
          if (!isMaster) flowOf(emptyList()) else masterMrAccountsFlow
        }
        .collect { accounts ->
          if (!isMasterReviewerFlow.value) return@collect
          if (accounts.isNotEmpty() &&
            (selectedMasterAllotmentMrId.value.isBlank() ||
              accounts.none { it.mrLoginId == selectedMasterAllotmentMrId.value })
          ) {
            selectedMasterAllotmentMrId.value = accounts.first().mrLoginId
          } else if (accounts.isEmpty()) {
            selectedMasterAllotmentMrId.value = ""
          }
          val counts = firestoreRepo.fetchMasterBucketCounts(accounts.map { it.mrLoginId })
          masterBucketCounts.value = counts

          // Automatically allot matching Excel consumers when a newly self-registered MR ID appears
          val excelConsumers = repository.getAllOnce()
          if (excelConsumers.isNotEmpty()) {
            for (acc in accounts) {
              if (acc.active &&
                acc.credentialSource == "MR_SELF" &&
                (counts[acc.mrLoginId] ?: 0) == 0 &&
                acc.mrLoginId !in autoAllottedSelfMrIds
              ) {
                val matching = excelConsumers.filter {
                  it.mrName.trim().equals(acc.mrName.trim(), ignoreCase = true) ||
                    it.assignedMrLoginId.trim().equals(acc.mrLoginId.trim(), ignoreCase = true)
                }
                if (matching.isNotEmpty()) {
                  autoAllottedSelfMrIds.add(acc.mrLoginId)
                  firestoreRepo.allotConsumersToMr(
                    mrLoginId = acc.mrLoginId,
                    mrName = acc.mrName,
                    consumers = matching,
                    replaceBucket = false
                  )
                  masterBucketCounts.value = firestoreRepo.fetchMasterBucketCounts(accounts.map { it.mrLoginId })
                }
              }
            }
          }
        }
    }

    // Master Admin: automatically merge incoming real-time MR cloud responses into local Room DB
    viewModelScope.launch {
      masterCloudStateFlow.collect { stream ->
        if (isMasterReviewerFlow.value && stream.responses.isNotEmpty()) {
          repository.mergeCloudResponsesForMaster(stream.responses)
        }
      }
    }

    // Master Admin: publish non-sensitive division MR directory so MRs can self-create credentials
    viewModelScope.launch {
      combine(
        isMasterReviewerFlow,
        repository.allConsumers.map { list ->
          list.map { it.mrName.trim() }
            .filter { it.isNotBlank() && !it.equals("Unassigned MR", ignoreCase = true) }
            .groupingBy { it }
            .eachCount()
        },
        masterMrAccountsFlow
      ) { isMaster, counts, accounts -> Triple(isMaster, counts, accounts) }
        .collect { (isMaster, counts, accounts) ->
          if (isMaster) {
            firestoreRepo.syncMasterRoster(counts, accounts)
          }
        }
    }

    // Field MR: sync ONLY consumers allotted to the active MR Login ID
    viewModelScope.launch {
      combine(isMasterReviewerFlow, mrPrefs.mrCloudSession) { isMaster, session -> isMaster to session }
        .flatMapLatest { (isMaster, session) ->
          if (isMaster || !session.isLoggedIn) {
            flowOf<Pair<List<CloudAllocatedConsumer>?, MrCloudSession>>(null to session)
          } else {
            firestoreRepo.observeConsumersInMrBucket(session.bucketKey)
              .map<List<CloudAllocatedConsumer>, Pair<List<CloudAllocatedConsumer>?, MrCloudSession>> { list ->
                list to session
              }
              .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                cloudBucketError.value =
                  (firestoreError ?: error).localizedMessage ?: "Unable to sync allotted consumers"
                emit(null to session)
              }
          }
        }
        .collect { (allocated, session) ->
          if (!isMasterReviewerFlow.value && session.isLoggedIn && allocated != null) {
            cloudBucketError.value = null
            val entities = allocated.map { it.toConsumerEntity(session.loginId) }
            repository.syncAllottedConsumersForMr(session.loginId, entities)
            selectedMr.value = "All MRs"
          }
        }
    }

    // Field MR: immediately revoke session if Master disables, deletes, or resets password for this MR ID
    viewModelScope.launch {
      combine(isMasterReviewerFlow, mrPrefs.mrCloudSession) { isMaster, session -> isMaster to session }
        .flatMapLatest { (isMaster, session) ->
          if (isMaster || !session.isLoggedIn) {
            flowOf(Triple<CloudMrAccount?, Boolean, MrCloudSession>(null, false, session))
          } else {
            var sawAccountOnce = false
            firestoreRepo.observeMrAccount(session.loginId)
              .map { account ->
                if (account != null) sawAccountOnce = true
                Triple(account, sawAccountOnce, session)
              }
              .catch {
                emit(Triple(null, false, session))
              }
          }
        }
        .collect { (account, sawOnce, session) ->
          if (isMasterReviewerFlow.value || !session.isLoggedIn || isSelfUpdatingCredentials.value) return@collect
          val deleted = sawOnce && account == null
          val disabled = account != null && !account.active
          val passwordChanged = account != null &&
            session.passwordVerifier.isNotBlank() &&
            account.passwordVerifier != session.passwordVerifier
          if (deleted || disabled || passwordChanged) {
            logoutMrSession(
              reason = if (deleted) {
                "Your MR Login ID was removed by Master Admin."
              } else {
                "Your MR session expired because Master updated or disabled your ID."
              }
            )
          }
        }
    }

    // Field MR: automatically sync any pending/updated visited inspections to Master Cloud in real time
    val retryPulse = flow {
      while (true) {
        emit(Unit)
        delay(12_000L)
      }
    }
    viewModelScope.launch {
      combine(
        isMasterReviewerFlow,
        repository.allConsumers,
        myCloudStateFlow,
        mrPrefs.mrCloudSession,
        retryPulse
      ) { isMaster, localList, cloudState, session, _ ->
        Quad(isMaster, localList, cloudState.responses, session)
      }.collect { (isMaster, localList, cloudList, session) ->
        if (!isMaster && currentUserId.isNotBlank() && session.isLoggedIn) {
          autoSyncPendingResponses(localList, cloudList, session)
        }
      }
    }
  }

  private suspend fun autoSyncPendingResponses(
    localList: List<ConsumerEntity>,
    cloudList: List<CloudFieldResponse>,
    session: MrCloudSession
  ) {
    val cloudByNo = cloudList.associateBy { it.consumerNo.trim() }
    val now = System.currentTimeMillis()
    val pending = localList.filter { c ->
      val key = c.consumerNo.trim()
      if (!c.isVisited || key.isBlank() || key in inFlightSaveKeys) return@filter false
      val cloud = cloudByNo[key]
      if (cloud != null && cloud.reviewStatus == ReviewStatus.VERIFIED.code) return@filter false
      if (cloud != null && syncedInspectedAtByConsumer[key] == c.inspectedAt) return@filter false
      val cloudUpdatedMs = cloud?.updatedAt?.toDate()?.time ?: cloud?.createdAt?.toDate()?.time ?: 0L
      val needsUpload = cloud == null || c.inspectedAt > cloudUpdatedMs + 2500L
      if (!needsUpload) return@filter false
      val prevAttempt = lastSyncAttemptByConsumer[key]
      prevAttempt == null || prevAttempt.first != c.inspectedAt || (now - prevAttempt.second) >= 12_000L
    }
    if (pending.isEmpty()) return

    autoSyncMutex.withLock {
      for (item in pending) {
        val key = item.consumerNo.trim()
        if (key in inFlightSaveKeys) continue
        lastSyncAttemptByConsumer[key] = item.inspectedAt to System.currentTimeMillis()
        val thumbBase64 = compressMeterPhotoToBase64(appContext, item.meterPhotoUri)
        val res = firestoreRepo.syncConsumerInspection(
          consumer = item,
          photoThumbnailBase64 = thumbBase64,
          mrLoginId = session.loginId.ifBlank { item.assignedMrLoginId },
          knownCloudResponse = cloudByNo[key]
        )
        if (res.isSuccess) {
          syncedInspectedAtByConsumer[key] = item.inspectedAt
          lastSyncAttemptByConsumer.remove(key)
        }
      }
    }
  }

  private fun refreshMasterBucketCounts(accounts: List<CloudMrAccount> = masterMrAccountsFlow.value) {
    if (!isMasterReviewerFlow.value) return
    viewModelScope.launch {
      masterBucketCounts.value = firestoreRepo.fetchMasterBucketCounts(accounts.map { it.mrLoginId })
    }
  }

  private data class FilterTuple(
    val query: String,
    val mr: String,
    val dtr: String,
    val filter: VisitFilter
  )

  private val filterFlow = combine(
    searchQuery,
    selectedMr,
    selectedDtr,
    selectedFilter
  ) { q, mr, dtr, f -> FilterTuple(q, mr, dtr, f) }

  private data class ModalTuple(
    val sheet: ParsedSpreadsheet?,
    val mapping: ColumnMapping,
    val busy: Boolean,
    val msg: String?,
    val activeMr: String,
    val settings: AppSettings,
    val mrSession: MrCloudSession,
    val mrLoggingIn: Boolean,
    val mrError: String?
  )

  private val modalFlow = combine(
    combine(pendingSpreadsheet, pendingMapping, isBusy, message) { sheet, mapping, busy, msg ->
      Quad(sheet, mapping, busy, msg)
    },
    combine(mrPrefs.activeMrName, mrPrefs.appSettings, mrPrefs.mrCloudSession) { activeMr, settings, mrSession ->
      Triple(activeMr, settings, mrSession)
    },
    combine(isMrLoggingIn, mrLoginError) { loggingIn, err -> loggingIn to err }
  ) { q, prefsTuple, authTuple ->
    ModalTuple(
      sheet = q.first,
      mapping = q.second,
      busy = q.third,
      msg = q.fourth,
      activeMr = prefsTuple.first,
      settings = prefsTuple.second,
      mrSession = prefsTuple.third,
      mrLoggingIn = authTuple.first,
      mrError = authTuple.second
    )
  }

  private data class CloudTuple(
    val isMaster: Boolean,
    val masterAdmins: List<CloudMasterAdmin>,
    val myState: CloudStreamState,
    val masterState: CloudStreamState,
    val syncing: Boolean,
    val mrAccounts: List<CloudMrAccount>,
    val bucketCounts: Map<String, Int>,
    val selectedAllotmentMrId: String,
    val selectedMrAllotted: List<CloudAllocatedConsumer>,
    val bucketErr: String?
  )

  private val cloudFlow = combine(
    combine(myCloudStateFlow, masterCloudStateFlow, isSyncing, cloudBucketError) { myState, masterState, syncing, bucketErr ->
      Quad(myState, masterState, syncing, bucketErr)
    },
    combine(masterMrAccountsFlow, masterBucketCounts, selectedMasterAllotmentMrId, selectedMrAllottedConsumersFlow) { accounts, counts, selId, allotted ->
      Quad(accounts, counts, selId, allotted)
    },
    combine(isMasterReviewerFlow, masterAdminsFlow) { isMaster, admins -> isMaster to admins }
  ) { base, master, adminPair ->
    CloudTuple(
      isMaster = adminPair.first,
      masterAdmins = adminPair.second,
      myState = base.first,
      masterState = base.second,
      syncing = base.third,
      bucketErr = base.fourth,
      mrAccounts = master.first,
      bucketCounts = master.second,
      selectedAllotmentMrId = master.third,
      selectedMrAllotted = master.fourth
    )
  }

  private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  val uiState: StateFlow<FieldVisitUiState> = combine(
    repository.allConsumers,
    filterFlow,
    modalFlow,
    cloudFlow,
    mrRosterFlow
  ) { consumers, filters, modals, cloud, roster ->
    val mrList = consumers.map { it.mrName }.filter { it.isNotBlank() }.distinct().sorted()
    val mrCounts = consumers
      .map { it.mrName }
      .filter { it.isNotBlank() }
      .groupingBy { it }
      .eachCount()

    val effectiveSelectedMr = if (filters.mr != "All MRs" && filters.mr !in mrList) {
      "All MRs"
    } else {
      filters.mr
    }
    val mrScopedConsumers = if (effectiveSelectedMr == "All MRs") {
      consumers
    } else {
      consumers.filter { it.mrName == effectiveSelectedMr }
    }

    val dtrList = mrScopedConsumers.map {
      it.correctedDtrNo.ifBlank { it.masterDtrNo }
    }.filter { it.isNotBlank() }.distinct().sorted()
    val effectiveSelectedDtr = if (filters.dtr != "All DTRs" && filters.dtr !in dtrList) {
      "All DTRs"
    } else {
      filters.dtr
    }

    val villageList = consumers.map {
      it.visitedVillage.ifBlank { it.masterVillage }
    }.filter { it.isNotBlank() }.distinct().sorted()

    val q = filters.query.trim().lowercase(Locale.ROOT)
    val filtered = mrScopedConsumers.filter { c ->
      val effectiveDtr = c.correctedDtrNo.ifBlank { c.masterDtrNo }
      val matchesDtr = effectiveSelectedDtr == "All DTRs" || effectiveDtr == effectiveSelectedDtr
      val matchesStatus = when (filters.filter) {
        VisitFilter.ALL -> true
        VisitFilter.PENDING -> !c.isVisited
        VisitFilter.RUNNING -> c.connectionStatus == ConnectionStatus.RUNNING.code
        VisitFilter.TDC -> c.connectionStatus == ConnectionStatus.TDC.code
      }
      val matchesQuery = if (q.isEmpty()) true else {
        c.consumerNo.lowercase(Locale.ROOT).contains(q) ||
          c.consumerName.lowercase(Locale.ROOT).contains(q) ||
          c.mrName.lowercase(Locale.ROOT).contains(q) ||
          c.masterMobileNo.lowercase(Locale.ROOT).contains(q) ||
          c.correctedMobileNo.lowercase(Locale.ROOT).contains(q) ||
          c.masterDtrNo.lowercase(Locale.ROOT).contains(q) ||
          c.correctedDtrNo.lowercase(Locale.ROOT).contains(q) ||
          c.visitedVillage.lowercase(Locale.ROOT).contains(q) ||
          c.masterAddress.lowercase(Locale.ROOT).contains(q) ||
          c.masterCategory.lowercase(Locale.ROOT).contains(q) ||
          c.masterLoad.lowercase(Locale.ROOT).contains(q) ||
          c.masterConnectionStatus.lowercase(Locale.ROOT).contains(q)
      }
      matchesDtr && matchesStatus && matchesQuery
    }

    val stats = computeStats(consumers)
    val queueStats = computeStats(mrScopedConsumers)
    val myCloudByConsumer = cloud.myState.responses.associateBy { it.consumerNo.trim() }
    val cloudError = cloud.masterState.error ?: cloud.myState.error ?: cloud.bucketErr

    FieldVisitUiState(
      allConsumers = consumers,
      filteredConsumers = filtered,
      mrNames = mrList,
      mrConsumerCounts = mrCounts,
      dtrNumbers = dtrList,
      villages = villageList,
      searchQuery = filters.query,
      selectedMr = effectiveSelectedMr,
      selectedDtr = effectiveSelectedDtr,
      selectedFilter = filters.filter,
      activeMrSessionName = modals.mrSession.mrName.ifBlank { modals.activeMr },
      mrCloudSession = modals.mrSession,
      isMrLoggingIn = modals.mrLoggingIn,
      mrLoginError = modals.mrError,
      appSettings = modals.settings,
      stats = stats,
      queueStats = queueStats,
      pendingSpreadsheet = modals.sheet,
      pendingMapping = modals.mapping,
      isBusy = modals.busy,
      message = modals.msg,
      currentUserId = currentUserId,
      currentUserEmail = currentUserEmail,
      currentUserDisplayName = currentUserDisplayName,
      isMasterReviewer = cloud.isMaster,
      masterAdmins = cloud.masterAdmins,
      myCloudResponses = cloud.myState.responses,
      myCloudByConsumerNo = myCloudByConsumer,
      masterCloudResponses = cloud.masterState.responses,
      masterMrAccounts = cloud.mrAccounts,
      mrRosterList = roster,
      masterBucketCounts = cloud.bucketCounts,
      selectedMasterAllotmentMrId = cloud.selectedAllotmentMrId,
      selectedMrAllottedConsumers = cloud.selectedMrAllotted,
      isSyncing = cloud.syncing,
      hasLiveMasterSync = cloud.isMaster && cloud.masterState.error == null,
      cloudErrorMessage = cloudError
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = FieldVisitUiState(
      currentUserId = currentUserId,
      currentUserEmail = currentUserEmail,
      currentUserDisplayName = currentUserDisplayName,
      isMasterReviewer = initialIsMasterReviewer
    )
  )

  private fun computeStats(list: List<ConsumerEntity>): FieldStats {
    val visited = list.count { it.isVisited }
    val running = list.count { it.connectionStatus == ConnectionStatus.RUNNING.code }
    val tdcList = list.filter { it.connectionStatus == ConnectionStatus.TDC.code }
    return FieldStats(
      total = list.size,
      visited = visited,
      pending = (list.size - visited).coerceAtLeast(0),
      runningCount = running,
      tdcCount = tdcList.size,
      tdcNotUse = tdcList.count { it.tdcReason == TdcReason.NOT_USE.code },
      tdcNotFound = tdcList.count { it.tdcReason == TdcReason.NOT_FOUND_OR_DUPLICATE.code },
      tdcSmartMeterMissing = tdcList.count { it.tdcReason == TdcReason.SMART_METER_NOT_ENTRY.code },
      tdcRunningOther = tdcList.count { it.tdcReason == TdcReason.RUNNING_FROM_ANOTHER.code },
      mobileCorrect = list.count { it.mobileStatus == MobileStatus.CORRECT.code },
      mobileWrong = list.count { it.mobileStatus == MobileStatus.WRONG.code },
      dtrOk = list.count { it.dtrStatus == DtrStatus.OK.code },
      dtrNotOk = list.count { it.dtrStatus == DtrStatus.NOT_OK.code },
      photoCount = list.count { it.meterPhotoUri.isNotBlank() }
    )
  }

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onMrFilterChange(mr: String) {
    selectedMr.value = mr
  }

  fun onDtrFilterChange(dtr: String) {
    selectedDtr.value = dtr
  }

  fun onStatusFilterChange(filter: VisitFilter) {
    selectedFilter.value = filter
  }

  fun clearMessage() {
    message.value = null
  }

  fun clearMrLoginError() {
    mrLoginError.value = null
  }

  fun loginWithMrCredentials(mrLoginId: String, password: String) {
    viewModelScope.launch {
      isMrLoggingIn.value = true
      mrLoginError.value = null
      try {
        val result = firestoreRepo.authenticateMrLogin(mrLoginId, password)
        result.fold(
          onSuccess = { verified ->
            val currentSession = uiState.value.mrCloudSession
            if (currentSession.loginId != verified.mrLoginId) {
              repository.clearAll()
            }
            mrPrefs.saveMrCloudSession(
              loginId = verified.mrLoginId,
              mrName = verified.mrName,
              bucketKey = verified.bucketKey,
              passwordVerifier = verified.passwordVerifier
            )
            firestoreRepo.upsertUserProfile(verified.mrName)
            selectedMr.value = "All MRs"
            selectedDtr.value = "All DTRs"
            message.value = "Logged in as ${verified.mrName} (${verified.mrLoginId})"
          },
          onFailure = { err ->
            mrLoginError.value = err.localizedMessage ?: "Login failed. Verify your MR ID and password."
          }
        )
      } finally {
        isMrLoggingIn.value = false
      }
    }
  }

  fun registerOwnMrCredentials(
    rawMrLoginId: String,
    mrName: String,
    password: String,
    preferredRosterId: String = ""
  ) {
    viewModelScope.launch {
      isMrLoggingIn.value = true
      mrLoginError.value = null
      try {
        val result = firestoreRepo.registerOwnMrCredentials(
          rawMrLoginId = rawMrLoginId,
          mrName = mrName,
          rawPassword = password,
          preferredRosterId = preferredRosterId
        )
        result.fold(
          onSuccess = { verified ->
            val currentSession = uiState.value.mrCloudSession
            if (currentSession.loginId != verified.mrLoginId) {
              repository.clearAll()
            }
            mrPrefs.saveMrCloudSession(
              loginId = verified.mrLoginId,
              mrName = verified.mrName,
              bucketKey = verified.bucketKey,
              passwordVerifier = verified.passwordVerifier
            )
            firestoreRepo.upsertUserProfile(verified.mrName)
            selectedMr.value = "All MRs"
            selectedDtr.value = "All DTRs"
            message.value = "Created MR ID '${verified.mrLoginId}' & synced to Master Admin"
          },
          onFailure = { err ->
            mrLoginError.value = err.localizedMessage ?: "Unable to create MR ID. Try another ID."
          }
        )
      } finally {
        isMrLoggingIn.value = false
      }
    }
  }

  fun updateOwnMrCredentials(
    targetRawLoginId: String,
    mrName: String,
    newPassword: String,
    onDone: () -> Unit = {}
  ) {
    viewModelScope.launch {
      val currentSession = uiState.value.mrCloudSession
      if (!currentSession.isLoggedIn) return@launch
      isSyncing.value = true
      isSelfUpdatingCredentials.value = true
      try {
        val result = firestoreRepo.updateOwnMrCredentials(
          currentLoginId = currentSession.loginId,
          currentBucketKey = currentSession.bucketKey,
          targetRawLoginId = targetRawLoginId,
          mrName = mrName,
          newRawPassword = newPassword
        )
        result.fold(
          onSuccess = { updatedSession ->
            mrPrefs.saveMrCloudSession(
              loginId = updatedSession.mrLoginId,
              mrName = updatedSession.mrName,
              bucketKey = updatedSession.bucketKey,
              passwordVerifier = updatedSession.passwordVerifier
            )
            firestoreRepo.upsertUserProfile(updatedSession.mrName)
            message.value = "Updated MR ID '${updatedSession.mrLoginId}' & synced to Master Admin"
            onDone()
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to update MR credentials."
          }
        )
      } finally {
        isSelfUpdatingCredentials.value = false
        isSyncing.value = false
      }
    }
  }

  fun logoutMrSession(reason: String? = null) {
    viewModelScope.launch {
      syncedInspectedAtByConsumer.clear()
      lastSyncAttemptByConsumer.clear()
      inFlightSaveKeys.clear()
      mrPrefs.clearMrCloudSession()
      repository.clearAll()
      selectedMr.value = "All MRs"
      selectedDtr.value = "All DTRs"
      searchQuery.value = ""
      if (!reason.isNullOrBlank()) {
        mrLoginError.value = reason
      } else {
        message.value = "Logged out from MR session."
      }
    }
  }

  suspend fun prepareForGoogleSignOut() {
    syncedInspectedAtByConsumer.clear()
    lastSyncAttemptByConsumer.clear()
    inFlightSaveKeys.clear()
    mrPrefs.clearMrCloudSession()
    repository.clearAll()
  }

  fun addOrChangeMasterAdminEmail(
    targetEmail: String,
    displayName: String,
    deactivateCurrentEmail: Boolean,
    onSuccess: (switchedSelfOut: Boolean, normalizedEmail: String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      isSyncing.value = true
      if (deactivateCurrentEmail) {
        isSelfSwitchingMasterEmail.value = true
      }
      try {
        val result = firestoreRepo.addOrSwitchMasterAdmin(
          targetRawEmail = targetEmail,
          displayName = displayName,
          deactivateCurrentEmail = deactivateCurrentEmail
        )
        result.fold(
          onSuccess = { savedEmail ->
            if (deactivateCurrentEmail) {
              message.value = "Master Gmail changed to $savedEmail. Sign in with $savedEmail to continue."
              onSuccess(true, savedEmail)
            } else {
              isSelfSwitchingMasterEmail.value = false
              message.value = "Authorized $savedEmail as Master Admin."
              onSuccess(false, savedEmail)
            }
          },
          onFailure = { err ->
            isSelfSwitchingMasterEmail.value = false
            message.value = err.localizedMessage ?: "Failed to update Master Gmail ID."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun toggleMasterAdminActive(email: String, active: Boolean) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val clean = normalizeMasterEmail(email)
        val result = firestoreRepo.setMasterAdminActive(clean, active)
        result.fold(
          onSuccess = {
            message.value = if (active) "Enabled Master Gmail $clean" else "Disabled Master Gmail $clean"
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to update Master Gmail status."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun removeMasterAdminEmail(email: String) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val clean = normalizeMasterEmail(email)
        val result = firestoreRepo.removeMasterAdmin(clean)
        result.fold(
          onSuccess = {
            message.value = "Removed Master Gmail $clean"
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to remove Master Gmail."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun createOrUpdateMrAccount(
    rawMrLoginId: String,
    mrName: String,
    rawPassword: String,
    active: Boolean = true,
    onSuccess: () -> Unit = {}
  ) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.createOrUpdateMrAccount(
          rawMrLoginId = rawMrLoginId,
          mrName = mrName,
          rawPassword = rawPassword,
          active = active
        )
        result.fold(
          onSuccess = {
            val cleanId = normalizeMrLoginId(rawMrLoginId)
            selectedMasterAllotmentMrId.value = cleanId
            refreshMasterBucketCounts()
            message.value = "Saved MR Login ID '$cleanId' for $mrName"
            onSuccess()
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Unable to save MR account."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun toggleMrAccountActive(mrLoginId: String, active: Boolean) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.setMrAccountActive(mrLoginId, active)
        result.fold(
          onSuccess = {
            message.value = if (active) "Enabled MR ID $mrLoginId" else "Disabled MR ID $mrLoginId"
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to update MR status."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun deleteMrAccount(mrLoginId: String) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.deleteMrAccount(mrLoginId)
        result.fold(
          onSuccess = {
            refreshMasterBucketCounts()
            message.value = "Deleted MR ID $mrLoginId and its allotments."
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to delete MR ID."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun selectMasterAllotmentMr(mrLoginId: String) {
    selectedMasterAllotmentMrId.value = normalizeMrLoginId(mrLoginId)
  }

  fun allotConsumersToSelectedMr(
    mrLoginId: String,
    mrName: String,
    consumers: List<ConsumerEntity>,
    replaceExistingAllotments: Boolean = false,
    onDone: () -> Unit = {}
  ) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.allotConsumersToMr(
          mrLoginId = mrLoginId,
          mrName = mrName,
          consumers = consumers,
          replaceBucket = replaceExistingAllotments
        )
        result.fold(
          onSuccess = { count ->
            refreshMasterBucketCounts()
            message.value = "Allotted $count consumers to $mrName ($mrLoginId)"
            onDone()
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to allot consumers."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun autoAllotFromMasterExcel() {
    viewModelScope.launch {
      val accounts = masterMrAccountsFlow.value
      val excelConsumers = repository.getAllOnce()
      if (accounts.isEmpty()) {
        message.value = "Create at least one MR Login ID first."
        return@launch
      }
      if (excelConsumers.isEmpty()) {
        message.value = "Import your Master Excel list first so consumers can be matched by MR Name."
        return@launch
      }
      isSyncing.value = true
      try {
        val accountsByName = accounts.associateBy { it.mrName.trim().lowercase(Locale.ROOT) }
        val accountsById = accounts.associateBy { it.mrLoginId.trim().lowercase(Locale.ROOT) }
        val grouped = mutableMapOf<CloudMrAccount, MutableList<ConsumerEntity>>()
        var unmatchedCount = 0

        for (consumer in excelConsumers) {
          val idMatch = consumer.assignedMrLoginId.trim().lowercase(Locale.ROOT).let { accountsById[it] }
          val nameMatch = consumer.mrName.trim().lowercase(Locale.ROOT).let { accountsByName[it] }
          val targetAccount = idMatch ?: nameMatch
          if (targetAccount != null) {
            grouped.getOrPut(targetAccount) { mutableListOf() }.add(consumer)
          } else {
            unmatchedCount++
          }
        }

        if (grouped.isEmpty()) {
          message.value = "No Excel rows matched existing MR Names or MR IDs. Check MR Name spelling or allot manually."
          return@launch
        }

        var totalAllotted = 0
        var lastErr: String? = null
        for ((account, list) in grouped) {
          val res = firestoreRepo.allotConsumersToMr(
            mrLoginId = account.mrLoginId,
            mrName = account.mrName,
            consumers = list,
            replaceBucket = false
          )
          res.fold(
            onSuccess = { totalAllotted += it },
            onFailure = { lastErr = it.localizedMessage }
          )
        }
        refreshMasterBucketCounts()
        message.value = buildString {
          append("Allotted $totalAllotted consumers across ${grouped.size} MRs.")
          if (unmatchedCount > 0) append(" ($unmatchedCount unmatched rows)")
          if (!lastErr.isNullOrBlank()) append(" Error: $lastErr")
        }
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun removeAllottedConsumer(mrLoginId: String, consumerNo: String) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.removeConsumerFromMrBucket(mrLoginId, consumerNo)
        result.fold(
          onSuccess = {
            refreshMasterBucketCounts()
            message.value = "Removed $consumerNo from $mrLoginId"
          },
          onFailure = { err ->
            message.value = err.localizedMessage ?: "Failed to remove consumer allotment."
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun setActiveMrSessionName(name: String, applyToLoadedConsumers: Boolean = true) {
    val clean = name.trim()
    viewModelScope.launch {
      mrPrefs.setActiveMrName(clean)
      if (applyToLoadedConsumers && clean.isNotBlank()) {
        repository.updateAllMrName(clean)
      }
      if (clean.isNotBlank()) {
        firestoreRepo.upsertUserProfile(clean)
        message.value = "MR Name updated to $clean"
      }
    }
  }

  fun updateDivisionHeading(heading: String) {
    viewModelScope.launch {
      mrPrefs.setDivisionHeading(heading.ifBlank { AppSettings.DEFAULT_DIVISION_HEADING })
      message.value = "Sub Division heading updated"
    }
  }

  fun updateShowMrUnderLogo(show: Boolean) {
    viewModelScope.launch { mrPrefs.setShowMrUnderLogo(show) }
  }

  fun updateRequireLocationBeforeSave(required: Boolean) {
    viewModelScope.launch { mrPrefs.setRequireLocationBeforeSave(required) }
  }

  fun updateAutoCaptureLocation(auto: Boolean) {
    viewModelScope.launch { mrPrefs.setAutoCaptureLocation(auto) }
  }

  fun updateRequirePhotoForRunning(required: Boolean) {
    viewModelScope.launch { mrPrefs.setRequirePhotoForRunning(required) }
  }

  fun updateShowGpsOnCards(show: Boolean) {
    viewModelScope.launch { mrPrefs.setShowGpsOnCards(show) }
  }

  fun updateThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { mrPrefs.setThemeMode(mode) }
  }

  fun updateDefaultExportFormat(format: ExportFormat) {
    viewModelScope.launch { mrPrefs.setDefaultExportFormat(format) }
  }

  fun resetSettingsToDefaults() {
    viewModelScope.launch {
      mrPrefs.resetSettings()
      message.value = "Settings reset to defaults"
    }
  }

  fun observeConsumer(id: Long) = repository.observeConsumer(id)

  fun importSpreadsheetFromUri(uri: Uri, contentResolver: ContentResolver) {
    viewModelScope.launch {
      isBusy.value = true
      try {
        val fileName = resolveFileName(uri, contentResolver) ?: "master_list.xlsx"
        val parsed = withContext(Dispatchers.IO) {
          contentResolver.openInputStream(uri)?.use { stream ->
            ExcelWorkbookManager.parseSpreadsheet(stream, fileName)
          } ?: throw IllegalStateException("Unable to open selected file.")
        }
        if (parsed.headers.isEmpty() || parsed.rows.isEmpty()) {
          message.value = "The selected spreadsheet has no data rows."
        } else {
          pendingMapping.value = ExcelWorkbookManager.autoDetectMapping(parsed.headers)
          pendingSpreadsheet.value = parsed
        }
      } catch (e: Exception) {
        message.value = e.message ?: "Failed to read Excel file."
      } finally {
        isBusy.value = false
      }
    }
  }

  fun updatePendingMapping(mapping: ColumnMapping) {
    pendingMapping.value = mapping
  }

  fun dismissImportPreview() {
    pendingSpreadsheet.value = null
  }

  fun confirmImport(replaceExisting: Boolean) {
    val sheet = pendingSpreadsheet.value ?: return
    val mapping = pendingMapping.value
    viewModelScope.launch {
      isBusy.value = true
      try {
        val entities = withContext(Dispatchers.IO) {
          ExcelWorkbookManager.mapRowsToConsumers(sheet.rows, mapping)
        }
        if (entities.isEmpty()) {
          message.value = "No valid consumer rows found with current mapping."
        } else {
          repository.upsertMasterConsumers(entities, replaceExisting)
          val detectedMr = entities
            .map { it.mrName.trim() }
            .filter { it.isNotBlank() && !it.equals("Unassigned MR", ignoreCase = true) }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
          if (!detectedMr.isNullOrBlank()) {
            mrPrefs.setActiveMrName(detectedMr)
            firestoreRepo.upsertUserProfile(detectedMr)
          }
          selectedMr.value = "All MRs"
          selectedDtr.value = "All DTRs"
          pendingSpreadsheet.value = null
          message.value = "Imported ${entities.size} consumers from ${sheet.fileName}"
        }
      } catch (e: Exception) {
        message.value = "Import failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  fun loadSampleMasterList() {
    viewModelScope.launch {
      isBusy.value = true
      try {
        val samples = ConsumerRepository.buildSampleMasterConsumers()
        repository.upsertMasterConsumers(samples, replaceExisting = false)
        selectedMr.value = "All MRs"
        selectedDtr.value = "All DTRs"
        samples.firstOrNull()?.mrName?.takeIf { it.isNotBlank() }?.let {
          mrPrefs.setActiveMrName(it)
          firestoreRepo.upsertUserProfile(it)
        }
        message.value = "Loaded ${samples.size} sample master records."
      } finally {
        isBusy.value = false
      }
    }
  }

  fun addManualConsumer(
    mrName: String,
    consumerNo: String,
    consumerName: String,
    address: String,
    village: String,
    mobileNo: String,
    dtrNo: String,
    meterNo: String,
    category: String = "",
    load: String = "",
    masterConnectionStatus: String = ""
  ) {
    viewModelScope.launch {
      val cleanNo = consumerNo.trim()
      if (cleanNo.isBlank() || consumerName.isBlank()) {
        message.value = "Consumer No and Consumer Name are required."
        return@launch
      }
      val entity = ConsumerEntity(
        mrName = mrName.trim().ifBlank { uiState.value.activeMrSessionName.ifBlank { "Field MR" } },
        consumerNo = cleanNo,
        consumerName = consumerName.trim(),
        masterAddress = address.trim(),
        masterVillage = village.trim(),
        masterMobileNo = mobileNo.trim(),
        masterDtrNo = dtrNo.trim(),
        masterMeterNo = meterNo.trim(),
        masterCategory = category.trim(),
        masterLoad = load.trim(),
        masterConnectionStatus = masterConnectionStatus.trim(),
        visitedVillage = village.trim()
      )
      repository.insertConsumer(entity)
      message.value = "Added consumer $cleanNo to master list."
    }
  }

  fun saveInspection(
    updated: ConsumerEntity,
    onSaved: (nextConsumerId: Long?) -> Unit
  ) {
    viewModelScope.launch {
      val session = uiState.value.mrCloudSession
      val effectiveLoginId = session.loginId.ifBlank { updated.assignedMrLoginId }
      val finalRecord = updated.copy(
        assignedMrLoginId = effectiveLoginId,
        mrName = if (!isMasterReviewerFlow.value && session.mrName.isNotBlank()) session.mrName else updated.mrName,
        isVisited = true,
        inspectedAt = System.currentTimeMillis()
      )
      val key = finalRecord.consumerNo.trim()
      inFlightSaveKeys.add(key)
      lastSyncAttemptByConsumer[key] = finalRecord.inspectedAt to System.currentTimeMillis()

      repository.updateInspection(finalRecord)
      val nextId = uiState.value.filteredConsumers
        .firstOrNull { !it.isVisited && it.id != finalRecord.id }?.id
        ?: uiState.value.allConsumers.firstOrNull { !it.isVisited && it.id != finalRecord.id }?.id
      onSaved(nextId)

      isSyncing.value = true
      try {
        autoSyncMutex.withLock {
          val thumbBase64 = compressMeterPhotoToBase64(appContext, finalRecord.meterPhotoUri)
          val syncResult = firestoreRepo.syncConsumerInspection(
            consumer = finalRecord,
            photoThumbnailBase64 = thumbBase64,
            mrLoginId = effectiveLoginId,
            knownCloudResponse = uiState.value.myCloudByConsumerNo[key]
          )
          syncResult.fold(
            onSuccess = {
              syncedInspectedAtByConsumer[key] = finalRecord.inspectedAt
              lastSyncAttemptByConsumer.remove(key)
              message.value = "Saved & synced ${finalRecord.consumerNo} to Master"
            },
            onFailure = { err ->
              message.value = "Saved locally — auto-sync pending (${err.localizedMessage ?: "will retry automatically"})"
            }
          )
        }
      } finally {
        inFlightSaveKeys.remove(key)
        isSyncing.value = false
      }
    }
  }

  fun syncAllVisitedToCloud() {
    viewModelScope.launch {
      val visitedList = repository.getAllOnce().filter { it.isVisited }
      if (visitedList.isEmpty()) {
        message.value = "No completed field inspections to sync."
        return@launch
      }
      isSyncing.value = true
      try {
        autoSyncMutex.withLock {
          val sessionLoginId = uiState.value.mrCloudSession.loginId
          val knownByConsumer = uiState.value.myCloudByConsumerNo
          var successCount = 0
          var lastError: String? = null
          for (item in visitedList) {
            val key = item.consumerNo.trim()
            val thumbBase64 = compressMeterPhotoToBase64(appContext, item.meterPhotoUri)
            val res = firestoreRepo.syncConsumerInspection(
              consumer = item,
              photoThumbnailBase64 = thumbBase64,
              mrLoginId = sessionLoginId.ifBlank { item.assignedMrLoginId },
              knownCloudResponse = knownByConsumer[key]
            )
            res.fold(
              onSuccess = {
                syncedInspectedAtByConsumer[key] = item.inspectedAt
                lastSyncAttemptByConsumer.remove(key)
                successCount++
              },
              onFailure = { err -> lastError = err.localizedMessage }
            )
          }
          message.value = if (successCount == visitedList.size) {
            "Synced all $successCount completed responses to Cloud."
          } else {
            "Synced $successCount/${visitedList.size} responses. ${lastError ?: ""}".trim()
          }
        }
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun submitMasterReview(
    responseId: String,
    status: ReviewStatus,
    reviewNote: String,
    onDone: () -> Unit = {}
  ) {
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val result = firestoreRepo.submitMasterReview(responseId, status, reviewNote)
        result.fold(
          onSuccess = {
            message.value = "Marked response as ${status.label}"
            onDone()
          },
          onFailure = { err ->
            message.value = "Review update failed: ${err.localizedMessage ?: "Permission denied"}"
          }
        )
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun deleteConsumer(id: Long) {
    viewModelScope.launch {
      repository.deleteConsumer(id)
      message.value = "Removed consumer record."
    }
  }

  fun clearAllConsumers() {
    viewModelScope.launch {
      repository.clearAll()
      message.value = "Cleared master data list."
    }
  }

  fun exportReportXlsxToUri(uri: Uri, contentResolver: ContentResolver) {
    viewModelScope.launch {
      isBusy.value = true
      try {
        val list = repository.getAllOnce()
        if (list.isEmpty()) {
          message.value = "No consumer records to export."
          return@launch
        }
        withContext(Dispatchers.IO) {
          contentResolver.openOutputStream(uri)?.use { out ->
            ExcelWorkbookManager.writeFieldReportXlsx(out, list)
          } ?: throw IllegalStateException("Cannot write to target file.")
        }
        message.value = "Exported ${list.size} records to Excel (.xlsx)."
      } catch (e: Exception) {
        message.value = "Export failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  fun exportReportCsvToUri(uri: Uri, contentResolver: ContentResolver) {
    viewModelScope.launch {
      isBusy.value = true
      try {
        val list = repository.getAllOnce()
        if (list.isEmpty()) {
          message.value = "No consumer records to export."
          return@launch
        }
        withContext(Dispatchers.IO) {
          contentResolver.openOutputStream(uri)?.use { out ->
            ExcelWorkbookManager.writeFieldReportCsv(out, list)
          } ?: throw IllegalStateException("Cannot write to target file.")
        }
        message.value = "Exported ${list.size} records to CSV."
      } catch (e: Exception) {
        message.value = "Export failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  fun exportMasterCloudXlsxToUri(
    uri: Uri,
    contentResolver: ContentResolver,
    responses: List<CloudFieldResponse>
  ) {
    viewModelScope.launch {
      if (responses.isEmpty()) {
        message.value = "No cloud responses to export."
        return@launch
      }
      isBusy.value = true
      try {
        withContext(Dispatchers.IO) {
          contentResolver.openOutputStream(uri)?.use { out ->
            ExcelWorkbookManager.writeCloudResponsesXlsx(out, responses)
          } ?: throw IllegalStateException("Cannot write to target file.")
        }
        message.value = "Exported ${responses.size} cloud responses to Master Excel (.xlsx)."
      } catch (e: Exception) {
        message.value = "Master export failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  fun exportMasterCloudCsvToUri(
    uri: Uri,
    contentResolver: ContentResolver,
    responses: List<CloudFieldResponse>
  ) {
    viewModelScope.launch {
      if (responses.isEmpty()) {
        message.value = "No cloud responses to export."
        return@launch
      }
      isBusy.value = true
      try {
        withContext(Dispatchers.IO) {
          contentResolver.openOutputStream(uri)?.use { out ->
            ExcelWorkbookManager.writeCloudResponsesCsv(out, responses)
          } ?: throw IllegalStateException("Cannot write to target file.")
        }
        message.value = "Exported ${responses.size} cloud responses to Master CSV."
      } catch (e: Exception) {
        message.value = "Master CSV export failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  fun exportSampleTemplateToUri(uri: Uri, contentResolver: ContentResolver) {
    viewModelScope.launch {
      isBusy.value = true
      try {
        withContext(Dispatchers.IO) {
          contentResolver.openOutputStream(uri)?.use { out ->
            ExcelWorkbookManager.writeMasterTemplateXlsx(out)
          } ?: throw IllegalStateException("Cannot write template file.")
        }
        message.value = "Saved sample master template (.xlsx)."
      } catch (e: Exception) {
        message.value = "Template export failed: ${e.message}"
      } finally {
        isBusy.value = false
      }
    }
  }

  suspend fun createShareableXlsxUri(context: Context): Uri? {
    val list = repository.getAllOnce()
    if (list.isEmpty()) {
      message.value = "No records available to share."
      return null
    }
    return withContext(Dispatchers.IO) {
      val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      val file = File(exportDir, "FieldVisit_Report_$stamp.xlsx")
      FileOutputStream(file).use { out ->
        ExcelWorkbookManager.writeFieldReportXlsx(out, list)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
  }

  suspend fun createShareableMasterCloudXlsxUri(
    context: Context,
    responses: List<CloudFieldResponse>
  ): Uri? {
    if (responses.isEmpty()) {
      message.value = "No cloud responses available to share."
      return null
    }
    return withContext(Dispatchers.IO) {
      val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
      val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
      val file = File(exportDir, "Master_Cloud_Report_$stamp.xlsx")
      FileOutputStream(file).use { out ->
        ExcelWorkbookManager.writeCloudResponsesXlsx(out, responses)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
  }

  private fun resolveFileName(uri: Uri, contentResolver: ContentResolver): String? {
    return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    } ?: uri.lastPathSegment
  }
}
