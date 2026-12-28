package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConsumerEntity
import com.example.data.remote.CloudMrAccount
import com.example.data.remote.normalizeMrLoginId
import com.example.ui.components.ConsumerStatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldVisitUiState

@Composable
fun MasterExcelScreen(
  uiState: FieldVisitUiState,
  onImportExcelClick: () -> Unit,
  onExportXlsxClick: () -> Unit,
  onExportCsvClick: () -> Unit,
  onShareXlsxClick: () -> Unit,
  onDownloadTemplateClick: () -> Unit,
  onLoadSampleClick: () -> Unit,
  onAddManualClick: () -> Unit,
  onDeleteConsumer: (Long) -> Unit,
  onClearAllClick: () -> Unit,
  onOpenConsumer: (Long) -> Unit,
  onCreateOrUpdateMrAccount: (mrLoginId: String, mrName: String, password: String, active: Boolean, onSuccess: () -> Unit) -> Unit = { _, _, _, _, _ -> },
  onAutoAllotFromExcel: () -> Unit = {},
  onOpenMasterMrIds: () -> Unit = {},
  onShowMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier
) {
  var showClearConfirm by remember { mutableStateOf(false) }
  var credentialTargetMrName by remember { mutableStateOf<String?>(null) }
  var credentialTargetExisting by remember { mutableStateOf<CloudMrAccount?>(null) }
  var lastCreatedCredentials by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxSize()
  ) {
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Column {
          Image(
            painter = painterResource(id = R.drawable.img_field_hero),
            contentDescription = "Field master data hub banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(132.dp)
          )
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.TableChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
              )
              Spacer(Modifier.width(8.dp))
            Text(
              text = if (uiState.isMasterReviewer) {
                "Excel Master Data Hub"
              } else {
                "Allotted Consumers Export (${uiState.mrCloudSession.loginId})"
              },
              style = MaterialTheme.typography.titleLarge
            )
          }
            Spacer(Modifier.height(4.dp))
            Text(
              text = if (uiState.isMasterReviewer) {
                "Import .xlsx or .csv master lists, allot to MR IDs, and export complete field reports."
              } else {
                "View and export your Master-allotted consumers and completed field inspection entries."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              MasterStatBox("Records", uiState.allConsumers.size.toString(), Modifier.weight(1f))
              MasterStatBox("MRs", uiState.mrNames.size.toString(), Modifier.weight(1f))
              MasterStatBox("Villages", uiState.villages.size.toString(), Modifier.weight(1f))
              MasterStatBox("DTRs", uiState.dtrNumbers.size.toString(), Modifier.weight(1f))
            }

            if (uiState.isMasterReviewer) {
              Spacer(Modifier.height(16.dp))

              Button(
                onClick = onImportExcelClick,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("excel_import_button")
              ) {
                Icon(Icons.Default.UploadFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Excel Master List (.xlsx / .csv)")
              }
            }

            Spacer(Modifier.height(10.dp))

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Button(
                onClick = onExportXlsxClick,
                enabled = uiState.allConsumers.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("excel_export_xlsx_button")
              ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export .xlsx")
              }
              OutlinedButton(
                onClick = onShareXlsxClick,
                enabled = uiState.allConsumers.isNotEmpty(),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("excel_share_xlsx_button")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share .xlsx")
              }
            }

            Spacer(Modifier.height(8.dp))

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              OutlinedButton(
                onClick = onExportCsvClick,
                enabled = uiState.allConsumers.isNotEmpty(),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("excel_export_csv_button")
              ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export CSV")
              }
              OutlinedButton(
                onClick = onDownloadTemplateClick,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("excel_template_button")
              ) {
                Icon(Icons.Default.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sample .xlsx")
              }
            }

            if (uiState.isMasterReviewer) {
              Spacer(Modifier.height(8.dp))

              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                TextButton(
                  onClick = onAddManualClick,
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add Row")
                }
                TextButton(
                  onClick = onLoadSampleClick,
                  modifier = Modifier.weight(1f)
                ) {
                  Text("Load Sample List")
                }
                if (uiState.allConsumers.isNotEmpty()) {
                  TextButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                  ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                  }
                }
              }
            }
          }
        }
      }
    }

    if (uiState.isMasterReviewer && uiState.mrNames.isNotEmpty()) {
      item {
        ExcelMrCredentialsCard(
          mrNames = uiState.mrNames,
          mrConsumerCounts = uiState.mrConsumerCounts,
          mrAccounts = uiState.masterMrAccounts,
          bucketCounts = uiState.masterBucketCounts,
          isSyncing = uiState.isSyncing,
          lastCreatedCredentials = lastCreatedCredentials,
          onCreateForMr = { mrName ->
            credentialTargetMrName = mrName
            credentialTargetExisting = null
          },
          onResetForMr = { mrName, existing ->
            credentialTargetMrName = mrName
            credentialTargetExisting = existing
          },
          onAutoAllot = onAutoAllotFromExcel,
          onOpenMasterMrIds = onOpenMasterMrIds,
          onCopied = onShowMessage,
          onDismissBanner = { lastCreatedCredentials = null },
          modifier = Modifier.widthIn(max = 760.dp)
        )
      }
    }

    if (uiState.allConsumers.isNotEmpty()) {
      item {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .padding(top = 4.dp)
        ) {
          Text(
            text = "Master List Records (${uiState.allConsumers.size})",
            style = MaterialTheme.typography.titleMedium
          )
          Text(
            text = "Tap row to inspect",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      items(uiState.allConsumers, key = { it.id }) { item ->
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
          MasterRecordRow(
            consumer = item,
            canDelete = uiState.isMasterReviewer,
            onClick = { onOpenConsumer(item.id) },
            onDelete = { onDeleteConsumer(item.id) }
          )
        }
      }
    }
  }

  val targetName = credentialTargetMrName
  if (targetName != null) {
    CreateOrResetMrCredentialDialog(
      initialMrName = targetName,
      existingAccount = credentialTargetExisting,
      existingLoginIds = uiState.masterMrAccounts.map { it.mrLoginId }.toSet(),
      isSyncing = uiState.isSyncing,
      lockMrName = false,
      onDismiss = {
        credentialTargetMrName = null
        credentialTargetExisting = null
      },
      onSave = onCreateOrUpdateMrAccount,
      onSavedCredentials = { savedName, savedId, savedPwd ->
        if (savedPwd.isNotBlank()) {
          lastCreatedCredentials = Triple(savedName, savedId, savedPwd)
        }
      }
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear Master Data List?") },
      text = {
        Text("This will delete all ${uiState.allConsumers.size} consumer records and their saved inspection entries from this device.")
      },
      confirmButton = {
        Button(
          onClick = {
            onClearAllClick()
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Clear All")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun ExcelMrCredentialsCard(
  mrNames: List<String>,
  mrConsumerCounts: Map<String, Int>,
  mrAccounts: List<CloudMrAccount>,
  bucketCounts: Map<String, Int>,
  isSyncing: Boolean,
  lastCreatedCredentials: Triple<String, String, String>?,
  onCreateForMr: (String) -> Unit,
  onResetForMr: (String, CloudMrAccount) -> Unit,
  onAutoAllot: () -> Unit,
  onOpenMasterMrIds: () -> Unit,
  onCopied: (String) -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier
) {
  val statusColors = LocalFieldStatusColors.current

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("excel_mr_credentials_card")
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
            text = "MR Login Credentials by MR",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "Create an ID & password directly against each imported MR, then auto-allot their consumers.",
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
          onCopied = onCopied,
          onDismiss = onDismissBanner
        )
      }

      mrNames.forEach { mrName ->
        val existing = findMatchingMrAccount(mrName, mrAccounts)
        val excelCount = mrConsumerCounts[mrName] ?: 0
        val allottedCount = existing?.let { bucketCounts[it.mrLoginId] ?: 0 } ?: 0

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
          border = BorderStroke(
            1.dp,
            if (existing != null) statusColors.verified.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
          ),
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
              if (existing != null) {
                Text(
                  text = "ID: ${existing.mrLoginId} • $excelCount Excel / $allottedCount allotted",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = statusColors.verified,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              } else {
                Text(
                  text = "$excelCount consumers • No Login ID yet",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            if (existing == null) {
              Button(
                onClick = { onCreateForMr(mrName) },
                enabled = !isSyncing,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("excel_create_id_btn_${normalizeMrLoginId(mrName)}")
              ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Create ID", maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = { onResetForMr(mrName, existing) },
                enabled = !isSyncing,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("excel_reset_id_btn_${existing.mrLoginId}")
              ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", maxLines = 1)
              }
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = onOpenMasterMrIds,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("excel_open_mr_console_btn")
        ) {
          Icon(Icons.Default.SupervisorAccount, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("MR Console", maxLines = 1)
        }
        Button(
          onClick = onAutoAllot,
          enabled = !isSyncing && mrAccounts.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("excel_auto_allot_btn")
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("Auto-Allot", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun MasterStatBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    modifier = modifier
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun MasterRecordRow(
  consumer: ConsumerEntity,
  canDelete: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = consumer.consumerNo,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = "• ${consumer.mrName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Text(
          text = consumer.consumerName,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${consumer.visitedVillage.ifBlank { consumer.masterVillage }.ifBlank { "No Village" }} | DTR: ${consumer.correctedDtrNo.ifBlank { consumer.masterDtrNo }.ifBlank { "—" }} | Mob: ${consumer.correctedMobileNo.ifBlank { consumer.masterMobileNo }.ifBlank { "—" }}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(Modifier.width(8.dp))
      ConsumerStatusBadge(consumer = consumer)
      if (canDelete) {
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = "Delete consumer",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}
