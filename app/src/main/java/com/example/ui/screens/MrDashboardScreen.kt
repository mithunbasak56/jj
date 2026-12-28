package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ConsumerEntity
import com.example.ui.components.MrAssignedInspectionCard
import com.example.ui.components.QuickStatusUpdateDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldVisitUiState

@Composable
fun MrDashboardScreen(
  uiState: FieldVisitUiState,
  onOpenInspectionForm: (Long) -> Unit,
  onQuickUpdateStatus: (ConsumerEntity) -> Unit,
  onSyncAllCloud: () -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedFilter by rememberSaveable { mutableStateOf(MrDashboardFilter.ALL) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var quickEditConsumer by remember { mutableStateOf<ConsumerEntity?>(null) }

  val summary = remember(uiState.allConsumers, uiState.myCloudByConsumerNo) {
    computeMrDashboardSummary(uiState.allConsumers, uiState.myCloudByConsumerNo)
  }
  val visibleConsumers = remember(
    uiState.allConsumers,
    uiState.myCloudByConsumerNo,
    selectedFilter,
    searchQuery
  ) {
    filterMrDashboardConsumers(
      consumers = uiState.allConsumers,
      cloudByConsumerNo = uiState.myCloudByConsumerNo,
      filter = selectedFilter,
      query = searchQuery
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxSize()
  ) {
    item {
      Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
        MrDashboardHeroCard(
          divisionHeading = uiState.appSettings.divisionHeading,
          mrName = uiState.mrCloudSession.mrName.ifBlank { uiState.activeMrSessionName },
          mrLoginId = uiState.mrCloudSession.loginId,
          summary = summary,
          isSyncing = uiState.isSyncing,
          onSyncAllCloud = onSyncAllCloud
        )
      }
    }

    item {
      Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
        MrKpiGrid(
          summary = summary,
          selectedFilter = selectedFilter,
          onSelectFilter = { selectedFilter = it }
        )
      }
    }

    if (summary.recheckCount > 0) {
      item {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          RecheckAttentionBanner(
            recheckCount = summary.recheckCount,
            isRecheckSelected = selectedFilter == MrDashboardFilter.RECHECK,
            onViewRechecks = {
              selectedFilter = if (selectedFilter == MrDashboardFilter.RECHECK) {
                MrDashboardFilter.ALL
              } else {
                MrDashboardFilter.RECHECK
              }
            }
          )
        }
      }
    }

    item {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
              Text(
                text = "Search assigned Consumer No, Name, Village, DTR",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
              )
            },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
              unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("mr_dashboard_search_input")
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
        ) {
          MrDashboardFilter.entries.forEach { filter ->
            val count = when (filter) {
              MrDashboardFilter.ALL -> summary.total
              MrDashboardFilter.PENDING -> summary.pending
              MrDashboardFilter.RECHECK -> summary.recheckCount
              MrDashboardFilter.RUNNING -> summary.running
              MrDashboardFilter.TDC -> summary.tdc
              MrDashboardFilter.VERIFIED -> summary.verifiedCount
            }
            FilterChip(
              selected = selectedFilter == filter,
              onClick = { selectedFilter = filter },
              shape = RoundedCornerShape(50),
              label = {
                Text(
                  text = "${filter.label} ($count)",
                  fontWeight = if (selectedFilter == filter) FontWeight.SemiBold else FontWeight.Medium
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
              ),
              modifier = Modifier.testTag("mr_dashboard_filter_${filter.name.lowercase()}")
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Assigned Inspections (${visibleConsumers.size} of ${summary.total})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          if (selectedFilter != MrDashboardFilter.ALL || searchQuery.isNotBlank()) {
            TextButton(
              onClick = {
                selectedFilter = MrDashboardFilter.ALL
                searchQuery = ""
              },
              modifier = Modifier.testTag("mr_dashboard_reset_filter_btn")
            ) {
              Text("Reset")
            }
          }
        }
      }
    }

    if (uiState.allConsumers.isEmpty()) {
      item {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          EmptyAssignedInspectionsCard(
            mrName = uiState.mrCloudSession.mrName,
            mrLoginId = uiState.mrCloudSession.loginId
          )
        }
      }
    } else if (visibleConsumers.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text = "No assigned inspections match this filter",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Switch to All or clear your search query to view your allotted consumers.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(visibleConsumers, key = { it.id }) { consumer ->
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          MrAssignedInspectionCard(
            consumer = consumer,
            cloudResponse = uiState.myCloudByConsumerNo[consumer.consumerNo.trim()],
            onQuickUpdateClick = { quickEditConsumer = consumer },
            onOpenFullFormClick = { onOpenInspectionForm(consumer.id) }
          )
        }
      }
    }
  }

  val targetConsumer = quickEditConsumer
  if (targetConsumer != null) {
    QuickStatusUpdateDialog(
      consumer = targetConsumer,
      appSettings = uiState.appSettings,
      onDismiss = { quickEditConsumer = null },
      onSaveStatus = { updated ->
        quickEditConsumer = null
        onQuickUpdateStatus(updated)
      },
      onOpenFullForm = {
        val targetId = targetConsumer.id
        quickEditConsumer = null
        onOpenInspectionForm(targetId)
      }
    )
  }
}

@Composable
private fun MrDashboardHeroCard(
  divisionHeading: String,
  mrName: String,
  mrLoginId: String,
  summary: MrDashboardSummary,
  isSyncing: Boolean,
  onSyncAllCloud: () -> Unit
) {
  val targetProgress = if (summary.total == 0) 0f else summary.visited.toFloat() / summary.total
  val animatedProgress by animateFloatAsState(
    targetValue = targetProgress,
    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
    label = "mrDashboardProgress"
  )

  Surface(
    shape = RoundedCornerShape(24.dp),
    shadowElevation = 4.dp,
    modifier = Modifier.fillMaxWidth()
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(Color(0xFF042636), Color(0xFF084B66), Color(0xFF0C6886))
          )
        )
        .padding(18.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = divisionHeading.ifBlank { "Barpeta Electrical Sub Division" },
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFBAE6FD),
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = mrName.ifBlank { "Meter Reader" },
              style = MaterialTheme.typography.headlineSmall,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.Badge,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(13.dp)
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text = "ID: ${mrLoginId.ifBlank { "MR" }}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                  )
                }
              }
              if (summary.unsyncedCount > 0) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = Color(0xFFF59E0B).copy(alpha = 0.25f)
                ) {
                  Text(
                    text = "${summary.unsyncedCount} Unsynced",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFDE68A),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          Spacer(Modifier.width(12.dp))
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(82.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
              drawArc(
                color = Color.White.copy(alpha = 0.18f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
              )
              drawArc(
                color = Color(0xFF34D399),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = stroke
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = "${summary.completionPercent}%",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "${summary.visited}/${summary.total}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.8f)
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "${summary.verifiedCount} Verified • ${summary.pendingReviewCount} Under Review",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE0F2FE),
            modifier = Modifier.weight(1f)
          )
          Surface(
            onClick = { if (!isSyncing) onSyncAllCloud() },
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier.testTag("mr_dashboard_sync_all_btn")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
              if (isSyncing) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = Color.White,
                  modifier = Modifier.size(14.dp)
                )
              } else {
                Icon(
                  imageVector = Icons.Default.Sync,
                  contentDescription = "Sync completed inspections",
                  tint = Color.White,
                  modifier = Modifier.size(15.dp)
                )
              }
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (isSyncing) "Syncing…" else "Sync All",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MrKpiGrid(
  summary: MrDashboardSummary,
  selectedFilter: MrDashboardFilter,
  onSelectFilter: (MrDashboardFilter) -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      KpiTile(
        label = "Assigned",
        value = summary.total,
        icon = Icons.AutoMirrored.Filled.Assignment,
        accent = MaterialTheme.colorScheme.primary,
        selected = selectedFilter == MrDashboardFilter.ALL,
        onClick = { onSelectFilter(MrDashboardFilter.ALL) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_assigned")
      )
      KpiTile(
        label = "Pending",
        value = summary.pending,
        icon = Icons.Default.Schedule,
        accent = statusColors.pending,
        selected = selectedFilter == MrDashboardFilter.PENDING,
        onClick = { onSelectFilter(MrDashboardFilter.PENDING) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_pending")
      )
      KpiTile(
        label = "Recheck",
        value = summary.recheckCount,
        icon = Icons.Default.WarningAmber,
        accent = if (summary.recheckCount > 0) statusColors.alert else MaterialTheme.colorScheme.onSurfaceVariant,
        selected = selectedFilter == MrDashboardFilter.RECHECK,
        onClick = { onSelectFilter(MrDashboardFilter.RECHECK) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_recheck")
      )
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      KpiTile(
        label = "Running",
        value = summary.running,
        icon = Icons.Default.Bolt,
        accent = statusColors.verified,
        selected = selectedFilter == MrDashboardFilter.RUNNING,
        onClick = { onSelectFilter(MrDashboardFilter.RUNNING) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_running")
      )
      KpiTile(
        label = "TDC",
        value = summary.tdc,
        icon = Icons.Default.PowerOff,
        accent = statusColors.tdc,
        selected = selectedFilter == MrDashboardFilter.TDC,
        onClick = { onSelectFilter(MrDashboardFilter.TDC) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_tdc")
      )
      KpiTile(
        label = "Verified",
        value = summary.verifiedCount,
        icon = Icons.Default.Verified,
        accent = statusColors.verified,
        selected = selectedFilter == MrDashboardFilter.VERIFIED,
        onClick = { onSelectFilter(MrDashboardFilter.VERIFIED) },
        modifier = Modifier.weight(1f).testTag("mr_kpi_verified")
      )
    }
  }
}

@Composable
private fun KpiTile(
  label: String,
  value: Int,
  icon: ImageVector,
  accent: Color,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    ),
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(15.dp)
        )
      }
      Text(
        text = value.toString(),
        style = MaterialTheme.typography.titleLarge,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = accent
      )
    }
  }
}

@Composable
private fun RecheckAttentionBanner(
  recheckCount: Int,
  isRecheckSelected: Boolean,
  onViewRechecks: () -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = statusColors.alertBg,
    border = BorderStroke(1.dp, statusColors.alert.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onViewRechecks)
      .testTag("mr_dashboard_recheck_banner")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = Icons.Default.WarningAmber,
          contentDescription = null,
          tint = statusColors.alert,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
          Text(
            text = "$recheckCount Inspection(s) Flagged for Recheck",
            style = MaterialTheme.typography.titleSmall,
            color = statusColors.alert,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "Master Reviewer requested a status or field correction.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      Text(
        text = if (isRecheckSelected) "Show All" else "Filter",
        style = MaterialTheme.typography.labelLarge,
        color = statusColors.alert,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
private fun EmptyAssignedInspectionsCard(
  mrName: String,
  mrLoginId: String
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(28.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        modifier = Modifier.size(58.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(30.dp)
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      Text(
        text = "No Assigned Inspections Yet",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Logged in as ${mrName.ifBlank { mrLoginId }} (ID: $mrLoginId). Consumers allotted to your MR Login ID by the Master Admin will appear here.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
