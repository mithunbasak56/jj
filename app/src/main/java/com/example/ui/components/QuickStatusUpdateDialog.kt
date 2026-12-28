package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.TdcReason
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors

@Composable
fun QuickStatusUpdateDialog(
  consumer: ConsumerEntity,
  appSettings: AppSettings,
  onDismiss: () -> Unit,
  onSaveStatus: (ConsumerEntity) -> Unit,
  onOpenFullForm: () -> Unit
) {
  val statusColors = LocalFieldStatusColors.current

  var selectedStatus by remember(consumer.id) {
    mutableStateOf(
      when (ConnectionStatus.fromCode(consumer.connectionStatus)) {
        ConnectionStatus.TDC -> ConnectionStatus.TDC
        else -> ConnectionStatus.RUNNING
      }
    )
  }
  var meterReading by remember(consumer.id) { mutableStateOf(consumer.meterReading) }
  var tdcReason by remember(consumer.id) {
    val existing = TdcReason.fromCode(consumer.tdcReason)
    mutableStateOf(if (existing == TdcReason.NONE) TdcReason.NOT_USE else existing)
  }
  var smartMeterNo by remember(consumer.id) { mutableStateOf(consumer.smartMeterNo) }
  var masterConsumerNo by remember(consumer.id) { mutableStateOf(consumer.masterConsumerNo) }
  var visitedVillage by remember(consumer.id) {
    mutableStateOf(consumer.visitedVillage.ifBlank { consumer.masterVillage })
  }
  var remarks by remember(consumer.id) { mutableStateOf(consumer.remarks) }
  var errorMessage by remember(consumer.id) { mutableStateOf<String?>(null) }

  val missingGpsRequirement = appSettings.requireLocationBeforeSave &&
    (consumer.latitude.isBlank() || consumer.longitude.isBlank())
  val missingPhotoRequirement = selectedStatus == ConnectionStatus.RUNNING &&
    appSettings.requirePhotoForRunning &&
    consumer.meterPhotoUri.isBlank()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Update Inspection Status",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "${consumer.consumerNo} • ${consumer.consumerName}",
          style = MaterialTheme.typography.labelMedium,
          fontFamily = JetBrainsMonoFamily,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 440.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Text(
          text = "Connection Status",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          StatusToggleCard(
            title = "Running",
            subtitle = "Active billed",
            icon = Icons.Default.ElectricBolt,
            selected = selectedStatus == ConnectionStatus.RUNNING,
            accentColor = statusColors.verified,
            accentBg = statusColors.verifiedBg,
            onClick = {
              selectedStatus = ConnectionStatus.RUNNING
              errorMessage = null
            },
            modifier = Modifier
              .weight(1f)
              .testTag("quick_status_running")
          )
          StatusToggleCard(
            title = "TDC",
            subtitle = "Disconnected",
            icon = Icons.Default.PowerOff,
            selected = selectedStatus == ConnectionStatus.TDC,
            accentColor = statusColors.tdc,
            accentBg = statusColors.tdcBg,
            onClick = {
              selectedStatus = ConnectionStatus.TDC
              errorMessage = null
            },
            modifier = Modifier
              .weight(1f)
              .testTag("quick_status_tdc")
          )
        }

        AnimatedVisibility(visible = selectedStatus == ConnectionStatus.RUNNING) {
          OutlinedTextField(
            value = meterReading,
            onValueChange = {
              meterReading = it
              errorMessage = null
            },
            label = { Text("Billed Meter Reading (kWh) *") },
            placeholder = { Text("e.g. 1425") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("quick_status_reading_input")
          )
        }

        AnimatedVisibility(visible = selectedStatus == ConnectionStatus.TDC) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "TDC Reason",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.SemiBold
            )
            TdcReason.entries.filter { it != TdcReason.NONE }.forEach { reason ->
              val isSelected = tdcReason == reason
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) statusColors.tdcBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(
                  1.dp,
                  if (isSelected) statusColors.tdc else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    tdcReason = reason
                    errorMessage = null
                  }
                  .testTag("quick_tdc_reason_${reason.name.lowercase()}")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  RadioButton(
                    selected = isSelected,
                    onClick = {
                      tdcReason = reason
                      errorMessage = null
                    }
                  )
                  Text(
                    text = reason.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }

            if (tdcReason == TdcReason.SMART_METER_NOT_ENTRY) {
              OutlinedTextField(
                value = smartMeterNo,
                onValueChange = {
                  smartMeterNo = it
                  errorMessage = null
                },
                label = { Text("Smart Meter No *") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("quick_smart_meter_input")
              )
            }
            if (tdcReason == TdcReason.RUNNING_FROM_ANOTHER) {
              OutlinedTextField(
                value = masterConsumerNo,
                onValueChange = {
                  masterConsumerNo = it
                  errorMessage = null
                },
                label = { Text("Master Consumer No *") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("quick_master_consumer_input")
              )
            }
          }
        }

        OutlinedTextField(
          value = visitedVillage,
          onValueChange = {
            visitedVillage = it
            errorMessage = null
          },
          label = { Text("Visited Village *") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_status_village_input")
        )

        OutlinedTextField(
          value = remarks,
          onValueChange = { remarks = it },
          label = { Text("Field Remarks (Optional)") },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_status_remarks_input")
        )

        if (missingGpsRequirement || missingPhotoRequirement) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = statusColors.tdcBg,
            border = BorderStroke(1.dp, statusColors.tdc.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(10.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.WarningAmber,
                  contentDescription = null,
                  tint = statusColors.tdc,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = when {
                    missingGpsRequirement && missingPhotoRequirement ->
                      "Settings require GPS & Meter Photo for Running connections."
                    missingGpsRequirement ->
                      "Settings require GPS coordinates before saving."
                    else ->
                      "Settings require a Meter Photo for Running connections."
                  },
                  style = MaterialTheme.typography.labelMedium,
                  color = statusColors.tdc,
                  fontWeight = FontWeight.Medium
                )
              }
              OutlinedButton(
                onClick = onOpenFullForm,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("quick_open_full_form_btn")
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Full Form (GPS & Photo)")
              }
            }
          }
        }

        if (!errorMessage.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = statusColors.alertBg,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = errorMessage!!,
              style = MaterialTheme.typography.bodySmall,
              color = statusColors.alert,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(10.dp)
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            visitedVillage.isBlank() ->
              errorMessage = "Please enter Visited Village."
            selectedStatus == ConnectionStatus.RUNNING && meterReading.isBlank() ->
              errorMessage = "Please enter Billed Meter Reading for Running connection."
            selectedStatus == ConnectionStatus.TDC && tdcReason == TdcReason.NONE ->
              errorMessage = "Please select a TDC reason."
            selectedStatus == ConnectionStatus.TDC &&
              tdcReason == TdcReason.SMART_METER_NOT_ENTRY &&
              smartMeterNo.isBlank() ->
              errorMessage = "Please enter Smart Meter No."
            selectedStatus == ConnectionStatus.TDC &&
              tdcReason == TdcReason.RUNNING_FROM_ANOTHER &&
              masterConsumerNo.isBlank() ->
              errorMessage = "Please enter Master Consumer No."
            missingGpsRequirement ->
              errorMessage = "GPS coordinates are required. Use Open Full Form to capture GPS."
            missingPhotoRequirement ->
              errorMessage = "Meter photo is required for Running status. Use Open Full Form to capture photo."
            else -> {
              val updated = consumer.copy(
                visitedVillage = visitedVillage.trim(),
                connectionStatus = selectedStatus.code,
                meterReading = if (selectedStatus == ConnectionStatus.RUNNING) meterReading.trim() else "",
                tdcReason = if (selectedStatus == ConnectionStatus.TDC) tdcReason.code else TdcReason.NONE.code,
                smartMeterNo = if (selectedStatus == ConnectionStatus.TDC && tdcReason == TdcReason.SMART_METER_NOT_ENTRY) {
                  smartMeterNo.trim()
                } else {
                  ""
                },
                masterConsumerNo = if (selectedStatus == ConnectionStatus.TDC && tdcReason == TdcReason.RUNNING_FROM_ANOTHER) {
                  masterConsumerNo.trim()
                } else {
                  ""
                },
                remarks = remarks.trim()
              )
              onSaveStatus(updated)
            }
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("quick_status_save_btn")
      ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Save & Sync")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
          onClick = onOpenFullForm,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("quick_status_full_form_link")
        ) {
          Text("Full Form")
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("quick_status_cancel_btn")
        ) {
          Text("Cancel")
        }
      }
    }
  )
}

@Composable
private fun StatusToggleCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  accentColor: androidx.compose.ui.graphics.Color,
  accentBg: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accentBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    ),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp)
      )
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1
        )
      }
    }
  }
}
