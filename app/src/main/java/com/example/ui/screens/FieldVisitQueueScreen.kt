package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.DtrStatus
import com.example.data.local.MobileStatus
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Verified
import com.example.data.local.TdcReason
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.ReviewStatus
import com.example.ui.components.ConsumerStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldStats
import com.example.ui.viewmodel.FieldVisitUiState
import com.example.ui.viewmodel.VisitFilter

@Composable
fun FieldVisitQueueScreen(
  uiState: FieldVisitUiState,
  onSearchChange: (String) -> Unit,
  onFilterChange: (VisitFilter) -> Unit,
  onMrFilterChange: (String) -> Unit,
  onDtrFilterChange: (String) -> Unit,
  onConsumerClick: (Long) -> Unit,
  onImportExcelClick: () -> Unit,
  onLoadSampleClick: () -> Unit,
  onAddManualClick: () -> Unit,
  onEditActiveMrClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val hasActiveFilters = uiState.searchQuery.isNotBlank() ||
    uiState.selectedFilter != VisitFilter.ALL ||
    uiState.selectedDtr != "All DTRs" ||
    uiState.selectedMr != "All MRs"

  Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxSize()
    ) {
      item {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          FieldHeroSummaryCard(
            stats = uiState.queueStats,
            divisionHeading = uiState.appSettings.divisionHeading,
            showMrUnderLogo = uiState.appSettings.showMrUnderLogo,
            activeMrName = uiState.activeMrSessionName,
            mrLoginId = uiState.mrCloudSession.loginId,
            mrNames = uiState.mrNames,
            mrConsumerCounts = uiState.mrConsumerCounts,
            selectedMr = uiState.selectedMr,
            totalConsumersCount = uiState.allConsumers.size,
            isMasterReviewer = uiState.isMasterReviewer,
            isSyncing = uiState.isSyncing,
            syncedCount = uiState.myCloudResponses.size,
            masterTotalCount = uiState.masterCloudResponses.size,
            onMrSelect = onMrFilterChange,
            onEditActiveMrClick = onEditActiveMrClick
          )
        }
      }

      if (uiState.allConsumers.isEmpty()) {
        item {
          Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            if (uiState.isMasterReviewer) {
              EmptyMasterListCard(
                onImportExcelClick = onImportExcelClick,
                onLoadSampleClick = onLoadSampleClick,
                onAddManualClick = onAddManualClick
              )
            } else {
              EmptyAllottedListCard(
                mrLoginId = uiState.mrCloudSession.loginId,
                mrName = uiState.mrCloudSession.mrName
              )
            }
          }
        }
      } else {
        item {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              tonalElevation = 2.dp,
              shadowElevation = 1.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                  Text(
                    text = "Search Consumer No, Name, Address, Category, Load, DTR",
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
                  if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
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
                  .testTag("search_consumers_input")
              )
            }

            FilterControlsRow(
              stats = uiState.queueStats,
              selectedFilter = uiState.selectedFilter,
              onFilterChange = onFilterChange,
              dtrNumbers = uiState.dtrNumbers,
              selectedDtr = uiState.selectedDtr,
              onDtrSelect = onDtrFilterChange
            )

            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "Showing ${uiState.filteredConsumers.size} of ${uiState.allConsumers.size} consumers",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(visible = hasActiveFilters) {
                  TextButton(
                    onClick = {
                      onSearchChange("")
                      onFilterChange(VisitFilter.ALL)
                      onMrFilterChange("All MRs")
                      onDtrFilterChange("All DTRs")
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                  ) {
                    Text(
                      text = "Reset",
                      style = MaterialTheme.typography.labelMedium
                    )
                  }
                }
              }

              if (uiState.isMasterReviewer) {
                Surface(
                  onClick = onImportExcelClick,
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.UploadFile,
                      contentDescription = "Import Excel",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                      text = "Import",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.SemiBold
                    )
                  }
                }
              }
            }
          }
        }

        if (uiState.filteredConsumers.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(vertical = 8.dp)
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(28.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                  modifier = Modifier.size(56.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Search,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(28.dp)
                    )
                  }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                  text = "No matching consumers",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "Try clearing active filters or selecting another MR / DTR.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        } else {
          items(uiState.filteredConsumers, key = { it.id }) { consumer ->
            val cloudEntry = uiState.myCloudByConsumerNo[consumer.consumerNo.trim()]
            Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
              ConsumerVisitCard(
                consumer = consumer,
                showGps = uiState.appSettings.showGpsOnCards,
                cloudResponse = cloudEntry,
                onClick = { onConsumerClick(consumer.id) }
              )
            }
          }
        }
      }
    }

    if (uiState.isMasterReviewer && uiState.allConsumers.isNotEmpty()) {
      ExtendedFloatingActionButton(
        onClick = onAddManualClick,
        icon = { Icon(Icons.Default.Add, contentDescription = null) },
        text = { Text("Add Consumer", fontWeight = FontWeight.SemiBold) },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("add_consumer_fab")
      )
    }
  }
}

@Composable
private fun FieldHeroSummaryCard(
  stats: FieldStats,
  divisionHeading: String,
  showMrUnderLogo: Boolean,
  activeMrName: String,
  mrLoginId: String,
  mrNames: List<String>,
  mrConsumerCounts: Map<String, Int>,
  selectedMr: String,
  totalConsumersCount: Int,
  isMasterReviewer: Boolean,
  isSyncing: Boolean,
  syncedCount: Int,
  masterTotalCount: Int,
  onMrSelect: (String) -> Unit,
  onEditActiveMrClick: () -> Unit
) {
  val targetProgress = if (stats.total > 0) stats.visited.toFloat() / stats.total.toFloat() else 0f
  val animatedProgress by animateFloatAsState(
    targetValue = targetProgress.coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
    label = "hero_progress"
  )
  val pct = (animatedProgress * 100).toInt()
  val secondary = MaterialTheme.colorScheme.secondary
  var mrMenuExpanded by remember { mutableStateOf(false) }

  val isLockedFieldMr = !isMasterReviewer && mrLoginId.isNotBlank()
  val mrBadgeLabel = when {
    isLockedFieldMr -> "MR: ${activeMrName.ifBlank { mrLoginId }} ($mrLoginId)"
    selectedMr != "All MRs" -> "MR: $selectedMr"
    mrNames.size == 1 -> "MR: ${mrNames.first()}"
    mrNames.size > 1 -> "MR: All MRs (${mrNames.size})"
    activeMrName.isNotBlank() -> "MR: $activeMrName"
    else -> "Select / Set MR Name"
  }

  Surface(
    shape = RoundedCornerShape(24.dp),
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color(0xFF0A4D68),
              Color(0xFF073A50),
              Color(0xFF042636)
            )
          )
        )
        .drawBehind {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(Color(0x28FBBF24), Color.Transparent),
              center = Offset(size.width * 0.88f, size.height * 0.34f),
              radius = size.width * 0.42f
            ),
            radius = size.width * 0.42f,
            center = Offset(size.width * 0.88f, size.height * 0.34f)
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.045f),
            radius = size.width * 0.34f,
            center = Offset(size.width * 0.94f, size.height * 0.14f),
            style = Stroke(width = 1.dp.toPx())
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.04f),
            radius = size.width * 0.52f,
            center = Offset(size.width * 0.05f, size.height * 0.95f),
            style = Stroke(width = 1.dp.toPx())
          )
        }
        .padding(18.dp)
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(2.dp, Color(0xFFFBBF24).copy(alpha = 0.78f)),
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
                  letterSpacing = 1.1.sp,
                  color = Color(0xFFFCD34D),
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                  text = divisionHeading.ifBlank { "Barpeta Electrical Sub Division" },
                  style = MaterialTheme.typography.titleLarge,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }

            Spacer(Modifier.height(8.dp))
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
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            if (showMrUnderLogo) {
              Spacer(Modifier.height(8.dp))
              Box {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = if (selectedMr != "All MRs") {
                    Color(0xFFFBBF24).copy(alpha = 0.22f)
                  } else {
                    Color.White.copy(alpha = 0.13f)
                  },
                  border = BorderStroke(
                    1.dp,
                    if (selectedMr != "All MRs") {
                      Color(0xFFFBBF24).copy(alpha = 0.6f)
                    } else {
                      Color.White.copy(alpha = 0.24f)
                    }
                  ),
                  modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(
                      if (!isLockedFieldMr) {
                        Modifier.clickable {
                          if (mrNames.isNotEmpty()) {
                            mrMenuExpanded = true
                          } else {
                            onEditActiveMrClick()
                          }
                        }
                      } else Modifier
                    )
                    .testTag("home_mr_name_badge")
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Person,
                      contentDescription = "MR Name",
                      tint = Color(0xFFFBBF24),
                      modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = mrBadgeLabel,
                      style = MaterialTheme.typography.labelLarge,
                      color = Color.White,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!isLockedFieldMr) {
                      Spacer(Modifier.width(6.dp))
                      Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(20.dp)
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = if (mrNames.isNotEmpty()) Icons.Default.KeyboardArrowDown else Icons.Default.Edit,
                            contentDescription = if (mrNames.isNotEmpty()) "Select MR from Excel" else "Edit MR Name",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                          )
                        }
                      }
                    }
                  }
                }

                DropdownMenu(
                  expanded = mrMenuExpanded,
                  onDismissRequest = { mrMenuExpanded = false },
                  modifier = Modifier.testTag("home_mr_dropdown_menu")
                ) {
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = "All MRs ($totalConsumersCount)",
                        fontWeight = if (selectedMr == "All MRs") FontWeight.Bold else FontWeight.Normal
                      )
                    },
                    leadingIcon = {
                      if (selectedMr == "All MRs") {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      } else {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                    },
                    onClick = {
                      onMrSelect("All MRs")
                      mrMenuExpanded = false
                    }
                  )
                  mrNames.forEach { mr ->
                    val count = mrConsumerCounts[mr] ?: 0
                    val isSelected = selectedMr == mr
                    DropdownMenuItem(
                      text = {
                        Text(
                          text = "$mr ($count)",
                          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                      },
                      leadingIcon = {
                        if (isSelected) {
                          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        } else {
                          Spacer(Modifier.size(18.dp))
                        }
                      },
                      onClick = {
                        onMrSelect(mr)
                        mrMenuExpanded = false
                      }
                    )
                  }
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = { Text("Edit MR Name...") },
                    leadingIcon = {
                      Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                      mrMenuExpanded = false
                      onEditActiveMrClick()
                    }
                  )
                }
              }
            }

            Spacer(Modifier.height(10.dp))
            Text(
              text = "${stats.visited} of ${stats.total} completed • ${stats.pending} pending",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.86f)
            )
            Spacer(Modifier.height(6.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = if (isSyncing) Icons.Default.CloudSync else Icons.Default.CloudDone,
                contentDescription = null,
                tint = Color(0xFF7DD3FC),
                modifier = Modifier.size(13.dp)
              )
              val cloudText = when {
                isSyncing -> "Syncing to Cloud..."
                isMasterReviewer -> "Online • Master Mode ($masterTotalCount cloud)"
                mrLoginId.isNotBlank() -> "Online • ID: $mrLoginId ($syncedCount synced)"
                else -> "Online • $syncedCount synced to Cloud"
              }
              Text(
                text = cloudText,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFBAE6FD),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Spacer(Modifier.width(12.dp))
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(84.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension / 2f - 4.dp.toPx()
              )
              val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
              drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
              )
              drawArc(
                brush = Brush.sweepGradient(
                  colors = listOf(Color(0xFF34D399), secondary, Color(0xFFFBBF24))
                ),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = stroke
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "DONE",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.72f)
              )
            }
          }
        }

        Spacer(Modifier.height(14.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          HeroStatPill(
            label = "Running",
            value = stats.runningCount.toString(),
            accentColor = Color(0xFF34D399),
            modifier = Modifier.weight(1f)
          )
          HeroStatPill(
            label = "TDC",
            value = stats.tdcCount.toString(),
            accentColor = Color(0xFFFBBF24),
            modifier = Modifier.weight(1f)
          )
          HeroStatPill(
            label = "Pending",
            value = stats.pending.toString(),
            accentColor = Color(0xFFCBD5E1),
            modifier = Modifier.weight(1f)
          )
          HeroStatPill(
            label = "Photos",
            value = stats.photoCount.toString(),
            accentColor = Color(0xFF7DD3FC),
            modifier = Modifier.weight(1f)
          )
        }
      }
    }
  }
}

@Composable
private fun HeroStatPill(
  label: String,
  value: String,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color.White.copy(alpha = 0.10f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(accentColor)
        )
        Spacer(Modifier.width(5.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.82f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(Modifier.height(3.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        color = accentColor,
        fontWeight = FontWeight.Bold,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun EmptyAllottedListCard(
  mrLoginId: String,
  mrName: String
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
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
        modifier = Modifier.size(64.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp)
          )
        }
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = "No Consumers Allotted Yet",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Logged in as ${mrName.ifBlank { mrLoginId }} (ID: $mrLoginId). Once the Master Admin allots consumers to your MR Login ID, they will appear here automatically.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun EmptyMasterListCard(
  onImportExcelClick: () -> Unit,
  onLoadSampleClick: () -> Unit,
  onAddManualClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp)
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_field_hero),
          contentDescription = "Utility field engineer inspecting smart meter",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  Color.Black.copy(alpha = 0.18f),
                  Color.Transparent,
                  MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                )
              )
            )
        )
        Surface(
          shape = RoundedCornerShape(50),
          color = Color(0xFF042636).copy(alpha = 0.82f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(14.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Bolt,
              contentDescription = null,
              tint = Color(0xFFFBBF24),
              modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "READY FOR FIELD VISIT",
              style = MaterialTheme.typography.labelSmall,
              letterSpacing = 0.8.sp,
              color = Color.White,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }

      Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
          text = "Load Your Master Consumer Sheet",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = "Import your sub-division Excel (.xlsx or .csv) master list to begin consumer verification, GPS tagging, and meter photo reporting.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(16.dp))

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp)
          ) {
            WorkflowMiniStep("1", "Import Excel", Modifier.weight(1f))
            WorkflowMiniStep("2", "Verify & GPS", Modifier.weight(1f))
            WorkflowMiniStep("3", "Export XLSX", Modifier.weight(1f))
          }
        }

        Spacer(Modifier.height(18.dp))

        Button(
          onClick = onImportExcelClick,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("empty_import_excel_btn")
        ) {
          Icon(Icons.Default.UploadFile, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Import Excel Master List (.xlsx / .csv)",
            fontWeight = FontWeight.SemiBold
          )
        }

        Spacer(Modifier.height(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          FilledTonalButton(
            onClick = onLoadSampleClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("empty_load_sample_btn")
          ) {
            Text("Load Sample Data", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = onAddManualClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("empty_add_manual_btn")
          ) {
            Text("Add Manual", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

@Composable
private fun WorkflowMiniStep(step: String, label: String, modifier: Modifier = Modifier) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(22.dp)
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = step,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.onPrimary,
          fontWeight = FontWeight.Bold
        )
      }
    }
    Spacer(Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun FilterControlsRow(
  stats: FieldStats,
  selectedFilter: VisitFilter,
  onFilterChange: (VisitFilter) -> Unit,
  dtrNumbers: List<String>,
  selectedDtr: String,
  onDtrSelect: (String) -> Unit
) {
  var dtrMenuExpanded by remember { mutableStateOf(false) }

  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
  ) {
    VisitFilter.entries.forEach { filter ->
      val count = when (filter) {
        VisitFilter.ALL -> stats.total
        VisitFilter.PENDING -> stats.pending
        VisitFilter.RUNNING -> stats.runningCount
        VisitFilter.TDC -> stats.tdcCount
      }
      val icon: ImageVector? = when (filter) {
        VisitFilter.ALL -> null
        VisitFilter.PENDING -> Icons.Default.Schedule
        VisitFilter.RUNNING -> Icons.Default.CheckCircle
        VisitFilter.TDC -> Icons.Default.WarningAmber
      }
      FilterChip(
        selected = selectedFilter == filter,
        onClick = { onFilterChange(filter) },
        shape = RoundedCornerShape(50),
        leadingIcon = if (icon != null) {
          {
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
          }
        } else {
          null
        },
        label = {
          Text(
            text = "${filter.label} ($count)",
            fontWeight = if (selectedFilter == filter) FontWeight.SemiBold else FontWeight.Medium
          )
        },
        colors = FilterChipDefaults.filterChipColors(
          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          selectedLeadingIconColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
      )
    }

    if (dtrNumbers.isNotEmpty()) {
      Box {
        FilterChip(
          selected = selectedDtr != "All DTRs",
          onClick = { dtrMenuExpanded = true },
          shape = RoundedCornerShape(50),
          leadingIcon = {
            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          trailingIcon = {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text(selectedDtr) }
        )
        DropdownMenu(
          expanded = dtrMenuExpanded,
          onDismissRequest = { dtrMenuExpanded = false }
        ) {
          DropdownMenuItem(
            text = { Text("All DTRs") },
            onClick = {
              onDtrSelect("All DTRs")
              dtrMenuExpanded = false
            }
          )
          dtrNumbers.forEach { dtr ->
            DropdownMenuItem(
              text = { Text(dtr) },
              onClick = {
                onDtrSelect(dtr)
                dtrMenuExpanded = false
              }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ConsumerVisitCard(
  consumer: ConsumerEntity,
  showGps: Boolean,
  cloudResponse: CloudFieldResponse? = null,
  onClick: () -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  val effectiveVillage = consumer.visitedVillage.ifBlank { consumer.masterVillage }
  val effectiveAddress = listOf(consumer.masterAddress, effectiveVillage)
    .filter { it.isNotBlank() }
    .distinct()
    .joinToString(", ")
    .ifBlank { "Enter Village / Address" }
  val effectiveMobile = if (consumer.mobileStatus == MobileStatus.WRONG.code && consumer.correctedMobileNo.isNotBlank()) {
    "${consumer.correctedMobileNo} (Updated)"
  } else {
    consumer.masterMobileNo.ifBlank { "No Mobile" }
  }
  val effectiveDtr = if (consumer.dtrStatus == DtrStatus.NOT_OK.code && consumer.correctedDtrNo.isNotBlank()) {
    "${consumer.correctedDtrNo} (Updated)"
  } else {
    consumer.masterDtrNo.ifBlank { "No DTR" }
  }
  val effectiveCategory = consumer.masterCategory.ifBlank { "—" }
  val effectiveLoad = consumer.masterLoad.ifBlank { "—" }
  val effectiveConnectionStatus = when {
    consumer.isVisited && consumer.connectionStatus == ConnectionStatus.RUNNING.code -> "Running"
    consumer.isVisited && consumer.connectionStatus == ConnectionStatus.TDC.code -> {
      val reasonShort = TdcReason.fromCode(consumer.tdcReason).shortLabel
      if (reasonShort != "None") "TDC ($reasonShort)" else "TDC"
    }
    consumer.masterConnectionStatus.isNotBlank() -> consumer.masterConnectionStatus
    else -> "Pending"
  }
  val connStatusTint = when {
    effectiveConnectionStatus.startsWith("Running", ignoreCase = true) -> statusColors.verified
    effectiveConnectionStatus.startsWith("TDC", ignoreCase = true) -> statusColors.tdc
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  val accentBarColor = when {
    !consumer.isVisited -> statusColors.pending.copy(alpha = 0.45f)
    consumer.connectionStatus == ConnectionStatus.TDC.code -> statusColors.tdc
    else -> statusColors.verified
  }

  val borderColor = when {
    !consumer.isVisited -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    consumer.connectionStatus == ConnectionStatus.TDC.code -> statusColors.tdc.copy(alpha = 0.42f)
    else -> statusColors.verified.copy(alpha = 0.42f)
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag("consumer_card_${consumer.consumerNo}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
    ) {
      Box(
        modifier = Modifier
          .width(5.dp)
          .fillMaxHeight()
          .background(accentBarColor)
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 14.dp, vertical = 14.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp)
          ) {
            Text(
              text = consumer.consumerNo,
              style = MaterialTheme.typography.labelLarge,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
          }
          ConsumerStatusBadge(consumer = consumer)
        }

        Spacer(Modifier.height(10.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = consumer.consumerName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Spacer(Modifier.width(8.dp))
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            modifier = Modifier
              .size(34.dp)
              .minimumInteractiveComponentSize()
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open inspection",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              MetaInfoChip(
                icon = Icons.Default.LocationOn,
                text = effectiveAddress,
                modifier = Modifier.weight(1.25f)
              )
              MetaInfoChip(
                icon = Icons.Default.Bolt,
                text = "DTR: $effectiveDtr",
                modifier = Modifier.weight(0.9f)
              )
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              MetaInfoChip(
                icon = Icons.Default.Category,
                text = "Cat: $effectiveCategory",
                modifier = Modifier.weight(1.25f)
              )
              MetaInfoChip(
                icon = Icons.Default.Speed,
                text = "Load: $effectiveLoad",
                modifier = Modifier.weight(0.9f)
              )
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              MetaInfoChip(
                icon = Icons.Default.ElectricalServices,
                text = "Conn: $effectiveConnectionStatus",
                tint = connStatusTint,
                modifier = Modifier.weight(1.25f)
              )
              MetaInfoChip(
                icon = Icons.Default.Phone,
                text = effectiveMobile,
                modifier = Modifier.weight(0.9f)
              )
            }
            if ((consumer.isVisited && consumer.connectionStatus == ConnectionStatus.RUNNING.code && consumer.meterReading.isNotBlank()) ||
              consumer.meterPhotoUri.isNotBlank()
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                if (consumer.isVisited && consumer.connectionStatus == ConnectionStatus.RUNNING.code && consumer.meterReading.isNotBlank()) {
                  MetaInfoChip(
                    icon = Icons.Default.ElectricMeter,
                    text = "Reading: ${consumer.meterReading} kWh",
                    tint = statusColors.verified,
                    modifier = Modifier.weight(1.25f)
                  )
                } else {
                  Spacer(Modifier.weight(1.25f))
                }
                if (consumer.meterPhotoUri.isNotBlank()) {
                  MetaInfoChip(
                    icon = Icons.Default.PhotoCamera,
                    text = "Photo Saved",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.9f)
                  )
                } else {
                  Spacer(Modifier.weight(0.9f))
                }
              }
            }
          }
        }

        if ((showGps && consumer.latitude.isNotBlank() && consumer.longitude.isNotBlank()) || cloudResponse != null) {
          Spacer(Modifier.height(8.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState())
          ) {
            if (showGps && consumer.latitude.isNotBlank() && consumer.longitude.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(50),
                color = statusColors.verifiedBg.copy(alpha = 0.65f)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.GpsFixed,
                    contentDescription = null,
                    tint = statusColors.verified,
                    modifier = Modifier.size(12.dp)
                  )
                  Spacer(Modifier.width(5.dp))
                  Text(
                    text = "${consumer.latitude}, ${consumer.longitude}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = statusColors.verified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
            if (cloudResponse != null) {
              val review = ReviewStatus.fromCode(cloudResponse.reviewStatus)
              val badgeBg: Color
              val badgeFg: Color
              val badgeIcon: ImageVector
              val badgeLabel: String
              when (review) {
                ReviewStatus.VERIFIED -> {
                  badgeBg = statusColors.verifiedBg
                  badgeFg = statusColors.verified
                  badgeIcon = Icons.Default.Verified
                  badgeLabel = "Master Verified"
                }
                ReviewStatus.RECHECK -> {
                  badgeBg = statusColors.alertBg
                  badgeFg = statusColors.alert
                  badgeIcon = Icons.Default.WarningAmber
                  badgeLabel = "Recheck"
                }
                ReviewStatus.PENDING_REVIEW -> {
                  badgeBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                  badgeFg = MaterialTheme.colorScheme.primary
                  badgeIcon = Icons.Default.CloudDone
                  badgeLabel = "Cloud Synced"
                }
              }
              Surface(
                shape = RoundedCornerShape(50),
                color = badgeBg
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                  Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(12.dp)
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeFg,
                    maxLines = 1
                  )
                }
              }
            }
          }
          if (cloudResponse?.reviewStatus == ReviewStatus.RECHECK.code && cloudResponse.reviewNote.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Master Note: ${cloudResponse.reviewNote}",
              style = MaterialTheme.typography.labelSmall,
              color = statusColors.alert,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MetaInfoChip(
  icon: ImageVector,
  text: String,
  modifier: Modifier = Modifier,
  tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(14.dp)
    )
    Spacer(Modifier.width(5.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = tint,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
