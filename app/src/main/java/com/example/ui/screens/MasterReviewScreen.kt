package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ConnectionStatus
import com.example.data.local.DtrStatus
import com.example.data.local.MobileStatus
import com.example.data.local.TdcReason
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.ReviewStatus
import com.example.data.remote.decodeBase64Thumbnail
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldVisitUiState
import java.text.SimpleDateFormat
import java.util.Locale

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import com.example.data.local.ConsumerEntity

private enum class MasterReviewFilter(val label: String, val statusCode: String?) {
  ALL("All", null),
  PENDING("Pending", ReviewStatus.PENDING_REVIEW.code),
  VERIFIED("Verified", ReviewStatus.VERIFIED.code),
  RECHECK("Recheck", ReviewStatus.RECHECK.code)
}

enum class MasterConsoleTab(val label: String, val shortLabel: String) {
  RESPONSES("Responses", "Responses"),
  MR_IDS("MR IDs", "MR IDs"),
  ALLOTMENTS("Allotments", "Allot")
}

@Composable
fun MasterReviewScreen(
  uiState: FieldVisitUiState,
  requestedTab: MasterConsoleTab? = null,
  onRequestedTabConsumed: () -> Unit = {},
  onSubmitReview: (responseId: String, status: ReviewStatus, note: String, onDone: () -> Unit) -> Unit,
  onExportMasterXlsx: (List<CloudFieldResponse>) -> Unit,
  onExportMasterCsv: (List<CloudFieldResponse>) -> Unit,
  onShareMasterXlsx: (List<CloudFieldResponse>) -> Unit,
  onCreateOrUpdateMrAccount: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit,
  onToggleMrActive: (mrLoginId: String, active: Boolean) -> Unit,
  onDeleteMrAccount: (mrLoginId: String) -> Unit,
  onSelectAllotmentMr: (String) -> Unit,
  onAutoAllotFromExcel: () -> Unit,
  onAllotConsumersToMr: (mrLoginId: String, mrName: String, consumers: List<ConsumerEntity>, replaceExisting: Boolean) -> Unit,
  onRemoveAllottedConsumer: (mrLoginId: String, consumerNo: String) -> Unit,
  onManageMasterGmailsClick: () -> Unit = {},
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val allResponses = uiState.masterCloudResponses
  var activeTab by remember { mutableStateOf(MasterConsoleTab.RESPONSES) }
  var searchQuery by remember { mutableStateOf("") }
  var selectedMr by remember { mutableStateOf("All MRs") }
  var selectedReviewFilter by remember { mutableStateOf(MasterReviewFilter.ALL) }
  var mrDropdownExpanded by remember { mutableStateOf(false) }
  var activeDetail by remember { mutableStateOf<CloudFieldResponse?>(null) }

  LaunchedEffect(requestedTab) {
    if (requestedTab != null) {
      activeTab = requestedTab
      onRequestedTabConsumed()
    }
  }

  BackHandler(enabled = activeTab != MasterConsoleTab.RESPONSES) {
    activeTab = MasterConsoleTab.RESPONSES
  }

  val mrNames = remember(allResponses) {
    allResponses.map { it.mrName.ifBlank { it.submittedByName } }
      .filter { it.isNotBlank() }
      .distinct()
      .sorted()
  }

  val filteredResponses = remember(allResponses, searchQuery, selectedMr, selectedReviewFilter) {
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    allResponses.filter { r ->
      val matchesMr = selectedMr == "All MRs" ||
        r.mrName.equals(selectedMr, ignoreCase = true) ||
        r.submittedByName.equals(selectedMr, ignoreCase = true)
      val matchesReview = selectedReviewFilter.statusCode == null ||
        r.reviewStatus == selectedReviewFilter.statusCode
      val matchesQuery = q.isEmpty() ||
        r.consumerNo.lowercase(Locale.ROOT).contains(q) ||
        r.consumerName.lowercase(Locale.ROOT).contains(q) ||
        r.mrName.lowercase(Locale.ROOT).contains(q) ||
        r.submittedByEmail.lowercase(Locale.ROOT).contains(q) ||
        r.visitedVillage.lowercase(Locale.ROOT).contains(q) ||
        r.masterDtrNo.lowercase(Locale.ROOT).contains(q) ||
        r.correctedDtrNo.lowercase(Locale.ROOT).contains(q)
      matchesMr && matchesReview && matchesQuery
    }
  }

  val pendingCount = remember(allResponses) {
    allResponses.count { it.reviewStatus == ReviewStatus.PENDING_REVIEW.code }
  }
  val verifiedCount = remember(allResponses) {
    allResponses.count { it.reviewStatus == ReviewStatus.VERIFIED.code }
  }
  val recheckCount = remember(allResponses) {
    allResponses.count { it.reviewStatus == ReviewStatus.RECHECK.code }
  }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxSize()
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
        modifier = Modifier
          .widthIn(max = 760.dp)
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
            .padding(18.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = CircleShape,
              color = Color(0xFFFBBF24).copy(alpha = 0.22f),
              modifier = Modifier.size(40.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.SupervisorAccount,
                  contentDescription = null,
                  tint = Color(0xFFFBBF24)
                )
              }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "MASTER REVIEW HUB",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = Color(0xFFFCD34D),
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = "Central MR Response Console",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
            }
            if (uiState.hasLiveMasterSync) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF10B981).copy(alpha = 0.22f),
                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.55f)),
                modifier = Modifier.testTag("master_live_sync_badge")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(7.dp)
                      .clip(CircleShape)
                      .background(Color(0xFF34D399))
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA7F3D0),
                    fontWeight = FontWeight.Bold
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(14.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            MasterStatPill("Total", allResponses.size.toString(), Color(0xFF7DD3FC), Modifier.weight(1f))
            MasterStatPill("MR IDs", uiState.masterMrAccounts.size.toString(), Color.White, Modifier.weight(1f))
            MasterStatPill("Pending", pendingCount.toString(), Color(0xFFFBBF24), Modifier.weight(1f))
            MasterStatPill("Verified", verifiedCount.toString(), Color(0xFF34D399), Modifier.weight(1f))
          }

          Spacer(Modifier.height(14.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Button(
              onClick = { onExportMasterXlsx(filteredResponses) },
              enabled = filteredResponses.isNotEmpty(),
              colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFBBF24),
                contentColor = Color(0xFF042636)
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("master_export_xlsx_btn")
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(6.dp))
              Text("Master Excel", fontWeight = FontWeight.Bold, maxLines = 1)
            }
            FilledTonalButton(
              onClick = { onShareMasterXlsx(filteredResponses) },
              enabled = filteredResponses.isNotEmpty(),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .height(44.dp)
                .testTag("master_share_xlsx_btn")
            ) {
              Icon(Icons.Default.Share, contentDescription = "Share Master Excel", modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(5.dp))
              Text("Share")
            }
            OutlinedButton(
              onClick = { onExportMasterCsv(filteredResponses) },
              enabled = filteredResponses.isNotEmpty(),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(44.dp)
            ) {
              Text("CSV")
            }
          }

          Spacer(Modifier.height(10.dp))

          OutlinedButton(
            onClick = onManageMasterGmailsClick,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDE68A)),
            border = BorderStroke(1.dp, Color(0xFFFCD34D).copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(44.dp)
              .testTag("master_manage_gmail_btn")
          ) {
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Change / Add Master Gmail ID",
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }

    if (!uiState.cloudErrorMessage.isNullOrBlank()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
        ) {
          Text(
            text = uiState.cloudErrorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
          )
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.padding(4.dp)
        ) {
          MasterConsoleTab.entries.forEach { tab ->
            val selected = activeTab == tab
            val badgeCount = when (tab) {
              MasterConsoleTab.RESPONSES -> allResponses.size
              MasterConsoleTab.MR_IDS -> uiState.masterMrAccounts.size
              MasterConsoleTab.ALLOTMENTS -> uiState.selectedMrAllottedConsumers.size
            }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { activeTab = tab }
                .testTag("master_console_tab_${tab.name.lowercase()}")
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                  text = "${tab.shortLabel} ($badgeCount)",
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
    }

    if (activeTab == MasterConsoleTab.MR_IDS) {
      masterMrAccountsSection(
        uiState = uiState,
        onCreateOrUpdateMrAccount = onCreateOrUpdateMrAccount,
        onToggleMrActive = onToggleMrActive,
        onDeleteMrAccount = onDeleteMrAccount,
        onSelectForAllotment = { mrId ->
          onSelectAllotmentMr(mrId)
          activeTab = MasterConsoleTab.ALLOTMENTS
        },
        onShowMessage = onShowMessage
      )
    } else if (activeTab == MasterConsoleTab.ALLOTMENTS) {
      masterAllotmentSection(
        uiState = uiState,
        onSelectTargetMr = onSelectAllotmentMr,
        onAutoAllotByExcel = onAutoAllotFromExcel,
        onAllotConsumers = onAllotConsumersToMr,
        onRemoveAllottedConsumer = onRemoveAllottedConsumer
      )
    } else {
      item {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
          placeholder = { Text("Search MR Name, Consumer No, Name, Village, DTR") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("master_search_input")
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
        ) {
          Box {
            FilterChip(
              selected = selectedMr != "All MRs",
              onClick = { mrDropdownExpanded = true },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
              trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(selectedMr) },
              modifier = Modifier.testTag("master_mr_filter_chip")
            )
            DropdownMenu(
              expanded = mrDropdownExpanded,
              onDismissRequest = { mrDropdownExpanded = false }
            ) {
              DropdownMenuItem(
                text = { Text("All MRs (${allResponses.size})") },
                onClick = {
                  selectedMr = "All MRs"
                  mrDropdownExpanded = false
                }
              )
              mrNames.forEach { mr ->
                val count = allResponses.count {
                  it.mrName.equals(mr, ignoreCase = true) || it.submittedByName.equals(mr, ignoreCase = true)
                }
                DropdownMenuItem(
                  text = { Text("$mr ($count)") },
                  onClick = {
                    selectedMr = mr
                    mrDropdownExpanded = false
                  }
                )
              }
            }
          }

          MasterReviewFilter.entries.forEach { filter ->
            val count = when (filter) {
              MasterReviewFilter.ALL -> allResponses.size
              MasterReviewFilter.PENDING -> pendingCount
              MasterReviewFilter.VERIFIED -> verifiedCount
              MasterReviewFilter.RECHECK -> recheckCount
            }
            FilterChip(
              selected = selectedReviewFilter == filter,
              onClick = { selectedReviewFilter = filter },
              label = { Text("${filter.label} ($count)") }
            )
          }
        }
      }
    }

    if (filteredResponses.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp)
          ) {
            Icon(
              imageVector = Icons.Default.SupervisorAccount,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
              text = if (allResponses.isEmpty()) "No MR responses in Cloud yet" else "No responses match active filters",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = if (allResponses.isEmpty()) {
                "Field inspection submissions from all MR devices will appear here automatically in real time."
              } else {
                "Try clearing the MR filter or search query."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
      } else {
        items(filteredResponses, key = { it.id.ifBlank { "${it.userId}_${it.consumerNo}" } }) { item ->
          Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            MasterResponseCard(
              response = item,
              onClick = { activeDetail = item }
            )
          }
        }
      }
    }
  }

  val reviewing = activeDetail?.let { detail ->
    allResponses.firstOrNull { it.id == detail.id } ?: detail
  }
  if (reviewing != null) {
    MasterReviewDetailDialog(
      response = reviewing,
      isSaving = uiState.isSyncing,
      onDismiss = { activeDetail = null },
      onSubmitReview = { status, note ->
        val docId = reviewing.id
        if (docId.isNotBlank()) {
          onSubmitReview(docId, status, note) {
            activeDetail = null
          }
        }
      }
    )
  }
}

@Composable
private fun MasterStatPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color.White.copy(alpha = 0.11f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.8f),
        maxLines = 1
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = accent,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun MasterResponseCard(
  response: CloudFieldResponse,
  onClick: () -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  val review = ReviewStatus.fromCode(response.reviewStatus)
  val (reviewFg, reviewBg, reviewIcon) = when (review) {
    ReviewStatus.VERIFIED -> Triple(statusColors.verified, statusColors.verifiedBg, Icons.Default.Verified)
    ReviewStatus.RECHECK -> Triple(statusColors.alert, statusColors.alertBg, Icons.Default.Refresh)
    ReviewStatus.PENDING_REVIEW -> Triple(statusColors.pending, statusColors.pendingBg, Icons.Default.Schedule)
  }

  val dtrDisplay = response.correctedDtrNo.ifBlank { response.masterDtrNo }.ifBlank { "—" }
  val connDisplay = if (response.connectionStatus == ConnectionStatus.TDC.code) {
    val reason = TdcReason.fromCode(response.tdcReason).shortLabel
    if (reason != "None") "TDC ($reason)" else "TDC"
  } else {
    "Running${if (response.meterReading.isNotBlank()) " • ${response.meterReading} kWh" else ""}"
  }

  val updatedText = remember(response.updatedAt) {
    response.updatedAt?.toDate()?.let {
      SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(it)
    } ?: "Just now"
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, reviewFg.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag("master_response_card_${response.consumerNo}")
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(8.dp)
        ) {
          Text(
            text = response.consumerNo,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
        Surface(color = reviewBg, shape = RoundedCornerShape(50)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Icon(reviewIcon, contentDescription = null, tint = reviewFg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(review.label, style = MaterialTheme.typography.labelMedium, color = reviewFg)
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      Text(
        text = response.consumerName,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Spacer(Modifier.height(4.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Person,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(14.dp)
        )
        Text(
          text = buildString {
            append("MR: ${response.mrName}")
            if (response.mrLoginId.isNotBlank()) append(" (${response.mrLoginId})")
            append(" • $updatedText")
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.padding(10.dp)
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MasterMetaRow(Icons.Default.LocationOn, response.visitedVillage.ifBlank { response.masterAddress }.ifBlank { "—" }, Modifier.weight(1.2f))
            MasterMetaRow(Icons.Default.Bolt, "DTR: $dtrDisplay", Modifier.weight(0.9f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MasterMetaRow(Icons.Default.Category, "Cat: ${response.masterCategory.ifBlank { "—" }}", Modifier.weight(1.2f))
            MasterMetaRow(Icons.Default.Speed, "Load: ${response.masterLoad.ifBlank { "—" }}", Modifier.weight(0.9f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MasterMetaRow(Icons.Default.ElectricalServices, connDisplay, Modifier.weight(1.2f))
            MasterMetaRow(
              Icons.Default.PhotoCamera,
              if (response.hasPhoto) "Photo Attached" else "No Photo",
              Modifier.weight(0.9f)
            )
          }
        }
      }

      if (response.latitude.isNotBlank() && response.longitude.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.GpsFixed, contentDescription = null, tint = statusColors.verified, modifier = Modifier.size(13.dp))
          Spacer(Modifier.width(4.dp))
          Text(
            text = "${response.latitude}, ${response.longitude}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = statusColors.verified
          )
        }
      }
    }
  }
}

@Composable
private fun MasterMetaRow(
  icon: ImageVector,
  text: String,
  modifier: Modifier = Modifier
) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
    Spacer(Modifier.width(5.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun MasterReviewDetailDialog(
  response: CloudFieldResponse,
  isSaving: Boolean,
  onDismiss: () -> Unit,
  onSubmitReview: (ReviewStatus, String) -> Unit
) {
  var note by remember(response.id) { mutableStateOf(response.reviewNote) }
  val photoBitmap = remember(response.photoThumbnailBase64) {
    decodeBase64Thumbnail(response.photoThumbnailBase64)
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
          .padding(18.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Consumer #${response.consumerNo}",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFamily,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              text = response.consumerName,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close detail")
          }
        }

        if (photoBitmap != null) {
          Image(
            bitmap = photoBitmap.asImageBitmap(),
            contentDescription = "Submitted meter thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(190.dp)
              .clip(RoundedCornerShape(14.dp))
          )
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(12.dp)
          ) {
            DetailPair("MR Name", response.mrName)
            DetailPair("Account", response.submittedByEmail.ifBlank { response.submittedByName })
            DetailPair("Visited Village", response.visitedVillage)
            DetailPair("Master Address", response.masterAddress.ifBlank { "—" })
            DetailPair("Category / Load", "${response.masterCategory.ifBlank { "—" }} • ${response.masterLoad.ifBlank { "—" }}")
            DetailPair("Master Conn Status", response.masterConnectionStatus.ifBlank { "—" })
            DetailPair(
              "Mobile Check",
              "${MobileStatus.fromCode(response.mobileStatus).label} (${response.correctedMobileNo.ifBlank { response.masterMobileNo }.ifBlank { "—" }})"
            )
            DetailPair(
              "DTR Check",
              "${DtrStatus.fromCode(response.dtrStatus).label} (${response.correctedDtrNo.ifBlank { response.masterDtrNo }.ifBlank { "—" }})"
            )
            DetailPair("Field Status", ConnectionStatus.fromCode(response.connectionStatus).label)
            if (response.connectionStatus == ConnectionStatus.RUNNING.code) {
              DetailPair("Billed Reading", "${response.meterReading} kWh")
            } else {
              DetailPair("TDC Reason", TdcReason.fromCode(response.tdcReason).label)
              if (response.smartMeterNo.isNotBlank()) DetailPair("Smart Meter No", response.smartMeterNo)
              if (response.masterConsumerNo.isNotBlank()) DetailPair("Master Consumer No", response.masterConsumerNo)
            }
            if (response.latitude.isNotBlank() && response.longitude.isNotBlank()) {
              DetailPair("GPS Coordinates", "${response.latitude}, ${response.longitude} (±${response.locationAccuracyMeters.ifBlank { "—" }}m)")
            }
            if (response.remarks.isNotBlank()) {
              DetailPair("MR Remarks", response.remarks)
            }
          }
        }

        OutlinedTextField(
          value = note,
          onValueChange = { if (it.length <= 400) note = it },
          label = { Text("Master Review Note (Optional)") },
          placeholder = { Text("Add verification note or recheck instruction...") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("master_review_note_input")
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedButton(
            onClick = { onSubmitReview(ReviewStatus.RECHECK, note) },
            enabled = !isSaving,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("master_flag_recheck_btn")
          ) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Recheck")
          }
          Button(
            onClick = { onSubmitReview(ReviewStatus.VERIFIED, note) },
            enabled = !isSaving,
            modifier = Modifier
              .weight(1.2f)
              .height(48.dp)
              .testTag("master_verify_btn")
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Verify")
          }
        }

        TextButton(
          onClick = onDismiss,
          modifier = Modifier.align(Alignment.End)
        ) {
          Text("Close")
        }
      }
    }
  }
}

@Composable
private fun DetailPair(label: String, value: String) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth()
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f)
    )
    Spacer(Modifier.width(8.dp))
    Text(
      text = value.ifBlank { "—" },
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.weight(0.58f)
    )
  }
}
