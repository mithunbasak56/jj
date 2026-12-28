package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.TdcReason
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.ReviewStatus
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors

@Composable
fun MrAssignedInspectionCard(
  consumer: ConsumerEntity,
  cloudResponse: CloudFieldResponse?,
  onQuickUpdateClick: () -> Unit,
  onOpenFullFormClick: () -> Unit
) {
  val statusColors = LocalFieldStatusColors.current
  val review = cloudResponse?.let { ReviewStatus.fromCode(it.reviewStatus) }
  val isVerifiedLocked = review == ReviewStatus.VERIFIED
  val effectiveVillage = consumer.visitedVillage.ifBlank { consumer.masterVillage }.ifBlank { "No Village" }
  val effectiveDtr = consumer.correctedDtrNo.ifBlank { consumer.masterDtrNo }.ifBlank { "No DTR" }

  val accentColor = when {
    review == ReviewStatus.RECHECK -> statusColors.alert
    review == ReviewStatus.VERIFIED -> statusColors.verified
    !consumer.isVisited -> statusColors.pending
    consumer.connectionStatus == ConnectionStatus.TDC.code -> statusColors.tdc
    else -> statusColors.verified
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("mr_dash_card_${consumer.consumerNo}")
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
          .background(accentColor)
      )
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .weight(1f)
          .padding(14.dp)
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
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
          ConsumerStatusBadge(consumer = consumer)
        }

        Text(
          text = consumer.consumerName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Text(
          text = "$effectiveVillage • DTR: $effectiveDtr • Load: ${consumer.masterLoad.ifBlank { "—" }}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        if (consumer.isVisited) {
          val detailText = when (ConnectionStatus.fromCode(consumer.connectionStatus)) {
            ConnectionStatus.RUNNING ->
              "Reading: ${consumer.meterReading.ifBlank { "Not entered" }} kWh"
            ConnectionStatus.TDC -> {
              val reason = TdcReason.fromCode(consumer.tdcReason)
              if (reason == TdcReason.NONE) "TDC Recorded" else "TDC: ${reason.shortLabel}"
            }
            ConnectionStatus.NONE -> "Visited"
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.ElectricMeter,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(15.dp)
            )
            Text(
              text = detailText,
              style = MaterialTheme.typography.labelMedium,
              color = accentColor,
              fontWeight = FontWeight.SemiBold
            )
          }
        }

        if (cloudResponse != null) {
          val badge = when (review) {
            ReviewStatus.VERIFIED -> ReviewBadgeStyle(
              statusColors.verifiedBg,
              statusColors.verified,
              Icons.Default.Verified,
              "Verified by Master"
            )
            ReviewStatus.RECHECK -> ReviewBadgeStyle(
              statusColors.alertBg,
              statusColors.alert,
              Icons.Default.WarningAmber,
              "Recheck Requested"
            )
            else -> ReviewBadgeStyle(
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              MaterialTheme.colorScheme.primary,
              Icons.Default.CloudDone,
              "Synced • Pending Review"
            )
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = badge.bg
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
              Icon(badge.icon, contentDescription = null, tint = badge.fg, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(5.dp))
              Text(
                text = badge.label,
                style = MaterialTheme.typography.labelSmall,
                color = badge.fg,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
          if (review == ReviewStatus.RECHECK && cloudResponse.reviewNote.isNotBlank()) {
            Text(
              text = "Master Note: ${cloudResponse.reviewNote}",
              style = MaterialTheme.typography.bodySmall,
              color = statusColors.alert,
              fontWeight = FontWeight.Medium
            )
          }
        } else if (consumer.isVisited) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.CloudSync,
              contentDescription = null,
              tint = statusColors.tdc,
              modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = "Saved locally • Tap Sync All or Update Status",
              style = MaterialTheme.typography.labelSmall,
              color = statusColors.tdc
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Button(
            onClick = onQuickUpdateClick,
            enabled = !isVerifiedLocked,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (review == ReviewStatus.RECHECK) statusColors.alert else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
              .weight(1.25f)
              .height(48.dp)
              .testTag("mr_dash_update_status_${consumer.consumerNo}")
          ) {
            Icon(
              imageVector = if (isVerifiedLocked) Icons.Default.Lock else Icons.Default.EditNote,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (isVerifiedLocked) "Verified" else "Update Status",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          OutlinedButton(
            onClick = onOpenFullFormClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("mr_dash_full_form_${consumer.consumerNo}")
          ) {
            Icon(
              imageVector = Icons.Default.OpenInNew,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text("Full Form", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

private data class ReviewBadgeStyle(
  val bg: Color,
  val fg: Color,
  val icon: ImageVector,
  val label: String
)
