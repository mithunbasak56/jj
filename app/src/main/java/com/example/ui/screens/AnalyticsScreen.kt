package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import com.example.ui.viewmodel.FieldVisitUiState

@Composable
fun AnalyticsScreen(
  uiState: FieldVisitUiState,
  modifier: Modifier = Modifier
) {
  val stats = uiState.stats
  val statusColors = LocalFieldStatusColors.current

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxSize()
  ) {
    if (stats.total == 0) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Assessment,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text("No Inspection Data Yet", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Import an Excel master list and complete field visits to see live supply & data accuracy metrics.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
      return@LazyColumn
    }

    // Donut Chart Card
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Text("Connection Status Overview", style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(14.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(130.dp)
            ) {
              val total = stats.total.toFloat().coerceAtLeast(1f)
              val runningSweep = 360f * (stats.runningCount / total)
              val tdcSweep = 360f * (stats.tdcCount / total)
              val pendingSweep = (360f - runningSweep - tdcSweep).coerceAtLeast(0f)

              Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                var start = -90f
                if (runningSweep > 0f) {
                  drawArc(statusColors.verified, start, runningSweep, false, style = stroke)
                  start += runningSweep
                }
                if (tdcSweep > 0f) {
                  drawArc(statusColors.tdc, start, tdcSweep, false, style = stroke)
                  start += tdcSweep
                }
                if (pendingSweep > 0f) {
                  drawArc(statusColors.pending.copy(alpha = 0.3f), start, pendingSweep, false, style = stroke)
                }
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "${stats.visited}/${stats.total}",
                  style = MaterialTheme.typography.titleMedium,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Visited",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            Spacer(Modifier.width(18.dp))
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f)
            ) {
              LegendItem("Running (Billed)", stats.runningCount, statusColors.verified)
              LegendItem("TDC Total", stats.tdcCount, statusColors.tdc)
              LegendItem("Pending Visit", stats.pending, statusColors.pending)
            }
          }
        }
      }
    }

    // TDC Sub-Category Breakdown
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(18.dp)
        ) {
          Text("TDC Category Breakdown", style = MaterialTheme.typography.titleLarge)
          val maxTdc = stats.tdcCount.coerceAtLeast(1)
          BreakdownBarRow("1. Not use", stats.tdcNotUse, maxTdc, statusColors.tdc)
          BreakdownBarRow("2. Not found / Exist / Duplicate", stats.tdcNotFound, maxTdc, statusColors.alert)
          BreakdownBarRow("3. Smart meter no not entry", stats.tdcSmartMeterMissing, maxTdc, MaterialTheme.colorScheme.tertiary)
          BreakdownBarRow("4. Running from another consumer", stats.tdcRunningOther, maxTdc, MaterialTheme.colorScheme.primary)
        }
      }
    }

    // Field Verification Quality Audit
    item {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(18.dp)
        ) {
          Text("Master Data Audit & Evidence", style = MaterialTheme.typography.titleLarge)
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            AuditStatCard(
              title = "Mobile Verified",
              primaryValue = "${stats.mobileCorrect} OK",
              secondaryValue = "${stats.mobileWrong} Wrong",
              accent = statusColors.verified,
              modifier = Modifier.weight(1f)
            )
            AuditStatCard(
              title = "DTR Verified",
              primaryValue = "${stats.dtrOk} Ok",
              secondaryValue = "${stats.dtrNotOk} Not Ok",
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f)
            )
          }
          AuditStatCard(
            title = "Photo Verification Evidence",
            primaryValue = "${stats.photoCount} Photos Captured",
            secondaryValue = "Attached across Running & Smart Meter inspections",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }

    // MR-wise Completion
    if (uiState.mrNames.isNotEmpty()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(18.dp)
          ) {
            Text("MR-Wise Field Progress", style = MaterialTheme.typography.titleLarge)
            uiState.mrNames.forEach { mr ->
              val mrConsumers = uiState.allConsumers.filter { it.mrName == mr }
              val done = mrConsumers.count { it.isVisited }
              BreakdownBarRow(mr, done, mrConsumers.size.coerceAtLeast(1), MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LegendItem(label: String, count: Int, color: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Surface(
        shape = CircleShape,
        color = color,
        modifier = Modifier.size(10.dp)
      ) {}
      Spacer(Modifier.width(8.dp))
      Text(label, style = MaterialTheme.typography.bodyMedium)
    }
    Text(
      text = count.toString(),
      style = MaterialTheme.typography.titleSmall,
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.Bold
    )
  }
}

@Composable
private fun BreakdownBarRow(label: String, count: Int, total: Int, color: Color) {
  val fraction = (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
      Text(
        text = "$count / $total",
        style = MaterialTheme.typography.labelLarge,
        fontFamily = JetBrainsMonoFamily,
        color = color
      )
    }
    LinearProgressIndicator(
      progress = { fraction },
      color = color,
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(50))
    )
  }
}

@Composable
private fun AuditStatCard(
  title: String,
  primaryValue: String,
  secondaryValue: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = accent.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(4.dp))
      Text(
        text = primaryValue,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = accent
      )
      Text(
        text = secondaryValue,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
