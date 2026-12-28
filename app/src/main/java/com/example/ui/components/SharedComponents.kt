package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.excel.ColumnMapping
import com.example.data.excel.ParsedSpreadsheet
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.TdcReason
import com.example.data.remote.CloudMrRosterEntry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import java.io.File
import java.io.FileOutputStream

@Composable
fun ConsumerStatusBadge(consumer: ConsumerEntity, modifier: Modifier = Modifier) {
  val statusColors = LocalFieldStatusColors.current
  val (label, fg, bg, icon) = when {
    !consumer.isVisited -> Quadruple(
      "Pending",
      statusColors.pending,
      statusColors.pendingBg,
      Icons.Default.Schedule
    )
    consumer.connectionStatus == ConnectionStatus.RUNNING.code -> Quadruple(
      "Running",
      statusColors.verified,
      statusColors.verifiedBg,
      Icons.Default.CheckCircle
    )
    consumer.connectionStatus == ConnectionStatus.TDC.code -> {
      val reasonShort = TdcReason.fromCode(consumer.tdcReason).shortLabel
      val tag = if (reasonShort != "None") "TDC: $reasonShort" else "TDC"
      Quadruple(tag, statusColors.tdc, statusColors.tdcBg, Icons.Default.WarningAmber)
    }
    else -> Quadruple(
      "Visited",
      statusColors.verified,
      statusColors.verifiedBg,
      Icons.Default.CheckCircle
    )
  }

  Surface(
    color = bg,
    shape = RoundedCornerShape(50),
    modifier = modifier
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(14.dp)
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun InspectionSectionCard(
  title: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Spacer(Modifier.height(12.dp))
      content()
    }
  }
}

@Composable
fun SelectableCheckboxOption(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  testTagName: String = ""
) {
  val bg = if (checked) accentColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
  val borderColor = if (checked) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(if (checked) 1.5.dp else 1.dp, borderColor),
    modifier = modifier
      .clip(MaterialTheme.shapes.medium)
      .clickable { onCheckedChange(!checked) }
      .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
      Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
        color = if (checked) accentColor else MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
fun PhotoCaptureCard(
  title: String,
  photoUriString: String,
  onPhotoUpdated: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "meter"
) {
  val context = LocalContext.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var showFullPreview by remember { mutableStateOf(false) }
  var cameraPermissionDenied by remember { mutableStateOf(false) }

  val takePictureLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { success ->
    if (success && pendingCameraUri != null) {
      onPhotoUpdated(pendingCameraUri.toString())
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      cameraPermissionDenied = false
      val uri = createInternalPhotoUri(context)
      pendingCameraUri = uri
      takePictureLauncher.launch(uri)
    } else {
      cameraPermissionDenied = true
    }
  }

  val galleryPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      val persisted = copyUriToInternalStorage(context, uri)
      onPhotoUpdated(persisted ?: uri.toString())
    }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(8.dp))

    if (photoUriString.isNotBlank()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(170.dp)
          .clip(MaterialTheme.shapes.medium)
          .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
          .clickable { showFullPreview = true }
      ) {
        AsyncImage(
          model = Uri.parse(photoUriString),
          contentDescription = "Captured meter photo",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Surface(
          color = Color.Black.copy(alpha = 0.6f),
          shape = CircleShape,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
        ) {
          IconButton(
            onClick = { onPhotoUpdated("") },
            modifier = Modifier
              .size(36.dp)
              .testTag("${testTagPrefix}_remove_photo_btn")
          ) {
            Icon(
              imageVector = Icons.Default.DeleteOutline,
              contentDescription = "Remove photo",
              tint = Color.White,
              modifier = Modifier.size(18.dp)
            )
          }
        }
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(8.dp)
        ) {
          Text(
            text = "Tap to enlarge",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }
      Spacer(Modifier.height(8.dp))
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      OutlinedButton(
        onClick = {
          val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
          ) == PackageManager.PERMISSION_GRANTED
          if (granted) {
            val uri = createInternalPhotoUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
          } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          }
        },
        modifier = Modifier
          .weight(1f)
          .testTag("${testTagPrefix}_camera_btn")
      ) {
        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (photoUriString.isBlank()) "Camera" else "Retake")
      }

      OutlinedButton(
        onClick = {
          galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        modifier = Modifier
          .weight(1f)
          .testTag("${testTagPrefix}_gallery_btn")
      ) {
        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Gallery")
      }
    }

    if (cameraPermissionDenied) {
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Camera permission denied. You can still attach a meter photo via Gallery.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
      )
    }
  }

  if (showFullPreview && photoUriString.isNotBlank()) {
    Dialog(onDismissRequest = { showFullPreview = false }) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
      ) {
        Box(modifier = Modifier.padding(8.dp)) {
          AsyncImage(
            model = Uri.parse(photoUriString),
            contentDescription = "Full meter photo preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .height(420.dp)
              .clip(MaterialTheme.shapes.medium)
          )
          IconButton(
            onClick = { showFullPreview = false },
            modifier = Modifier
              .align(Alignment.TopEnd)
              .background(Color.Black.copy(alpha = 0.55f), CircleShape)
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
          }
        }
      }
    }
  }
}

private fun createInternalPhotoUri(context: Context): Uri {
  val dir = File(context.filesDir, "meter_photos").apply { mkdirs() }
  val file = File(dir, "meter_${System.currentTimeMillis()}.jpg")
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun copyUriToInternalStorage(context: Context, sourceUri: Uri): String? {
  return try {
    val dir = File(context.filesDir, "meter_photos").apply { mkdirs() }
    val dest = File(dir, "meter_pick_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
      FileOutputStream(dest).use { output ->
        input.copyTo(output)
      }
    }
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest).toString()
  } catch (_: Exception) {
    null
  }
}

@Composable
fun AddManualConsumerDialog(
  defaultMrName: String,
  onDismiss: () -> Unit,
  onSave: (
    mrName: String,
    consumerNo: String,
    consumerName: String,
    address: String,
    village: String,
    mobileNo: String,
    dtrNo: String,
    meterNo: String,
    category: String,
    load: String,
    masterConnectionStatus: String
  ) -> Unit
) {
  var mrName by remember { mutableStateOf(defaultMrName) }
  var consumerNo by remember { mutableStateOf("") }
  var consumerName by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var village by remember { mutableStateOf("") }
  var mobileNo by remember { mutableStateOf("") }
  var dtrNo by remember { mutableStateOf("") }
  var meterNo by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("") }
  var load by remember { mutableStateOf("") }
  var masterConnectionStatus by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Consumer to Master List") },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.verticalScroll(rememberScrollState())
      ) {
        OutlinedTextField(
          value = mrName,
          onValueChange = { mrName = it },
          label = { Text("MR Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = consumerNo,
          onValueChange = { consumerNo = it },
          label = { Text("Consumer No *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = consumerName,
          onValueChange = { consumerName = it },
          label = { Text("Consumer Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = village,
          onValueChange = { village = it },
          label = { Text("Village Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("Address") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = mobileNo,
          onValueChange = { mobileNo = it },
          label = { Text("Mobile No") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = dtrNo,
          onValueChange = { dtrNo = it },
          label = { Text("DTR No") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = category,
          onValueChange = { category = it },
          label = { Text("Category (e.g. DOM / COM)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = load,
          onValueChange = { load = it },
          label = { Text("Load (e.g. 2.0 kW)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = masterConnectionStatus,
          onValueChange = { masterConnectionStatus = it },
          label = { Text("Connection Status (e.g. Running / TDC)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = meterNo,
          onValueChange = { meterNo = it },
          label = { Text("Meter No (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            mrName,
            consumerNo,
            consumerName,
            address,
            village,
            mobileNo,
            dtrNo,
            meterNo,
            category,
            load,
            masterConnectionStatus
          )
          onDismiss()
        },
        enabled = consumerNo.isNotBlank() && consumerName.isNotBlank()
      ) {
        Text("Add Record")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun MrSessionDialog(
  currentMr: String,
  onDismiss: () -> Unit,
  onSave: (name: String, applyToAllConsumers: Boolean) -> Unit
) {
  var name by remember(currentMr) { mutableStateOf(currentMr) }
  var applyToAll by remember { mutableStateOf(true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit MR Name") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Auto-filled from your uploaded Excel sheet. You can edit it here if required.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("MR Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("mr_dialog_name_input")
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { applyToAll = !applyToAll }
        ) {
          Checkbox(
            checked = applyToAll,
            onCheckedChange = { applyToAll = it }
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = "Update MR Name on loaded consumer records",
            style = MaterialTheme.typography.bodySmall
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(name, applyToAll)
          onDismiss()
        },
        enabled = name.isNotBlank()
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExcelImportMappingDialog(
  spreadsheet: ParsedSpreadsheet,
  mapping: ColumnMapping,
  onMappingChange: (ColumnMapping) -> Unit,
  onConfirm: (replaceExisting: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var replaceExisting by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .padding(20.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.TableChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Excel Import Preview",
              style = MaterialTheme.typography.titleLarge
            )
            Text(
              text = "${spreadsheet.fileName} • ${spreadsheet.rows.size} rows detected",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Spacer(Modifier.height(12.dp))
        Text(
          text = "Verify column mapping from your master Excel sheet:",
          style = MaterialTheme.typography.labelLarge
        )
        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ColumnMappingDropdown(
            label = "MR Name",
            headers = spreadsheet.headers,
            selectedIdx = mapping.mrNameIdx,
            onSelect = { onMappingChange(mapping.copy(mrNameIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Consumer No *",
            headers = spreadsheet.headers,
            selectedIdx = mapping.consumerNoIdx,
            onSelect = { onMappingChange(mapping.copy(consumerNoIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Consumer Name *",
            headers = spreadsheet.headers,
            selectedIdx = mapping.consumerNameIdx,
            onSelect = { onMappingChange(mapping.copy(consumerNameIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Address",
            headers = spreadsheet.headers,
            selectedIdx = mapping.addressIdx,
            onSelect = { onMappingChange(mapping.copy(addressIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Village",
            headers = spreadsheet.headers,
            selectedIdx = mapping.villageIdx,
            onSelect = { onMappingChange(mapping.copy(villageIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Mobile No",
            headers = spreadsheet.headers,
            selectedIdx = mapping.mobileNoIdx,
            onSelect = { onMappingChange(mapping.copy(mobileNoIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "DTR No",
            headers = spreadsheet.headers,
            selectedIdx = mapping.dtrNoIdx,
            onSelect = { onMappingChange(mapping.copy(dtrNoIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Meter No",
            headers = spreadsheet.headers,
            selectedIdx = mapping.meterNoIdx,
            onSelect = { onMappingChange(mapping.copy(meterNoIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Category",
            headers = spreadsheet.headers,
            selectedIdx = mapping.categoryIdx,
            onSelect = { onMappingChange(mapping.copy(categoryIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Load",
            headers = spreadsheet.headers,
            selectedIdx = mapping.loadIdx,
            onSelect = { onMappingChange(mapping.copy(loadIdx = it)) }
          )
          ColumnMappingDropdown(
            label = "Connection Status",
            headers = spreadsheet.headers,
            selectedIdx = mapping.connectionStatusIdx,
            onSelect = { onMappingChange(mapping.copy(connectionStatusIdx = it)) }
          )
        }

        if (spreadsheet.rows.isNotEmpty()) {
          Spacer(Modifier.height(12.dp))
          Text(
            text = "First Row Preview:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.height(4.dp))
          val firstRow = spreadsheet.rows.first()
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
          ) {
            spreadsheet.headers.forEachIndexed { idx, h ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
              ) {
                Column(modifier = Modifier.padding(8.dp)) {
                  Text(h, style = MaterialTheme.typography.labelSmall)
                  Text(
                    text = firstRow.getOrNull(idx).orEmpty().ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily
                  )
                }
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Replace existing master list",
              style = MaterialTheme.typography.labelLarge
            )
            Text(
              text = if (replaceExisting) "Clears current data before import" else "Merges & preserves visited inspections",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
        }

        Spacer(Modifier.height(16.dp))
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth()
        ) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = { onConfirm(replaceExisting) },
            modifier = Modifier.testTag("confirm_excel_import_btn")
          ) {
            Text("Import ${spreadsheet.rows.size} Rows")
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnMappingDropdown(
  label: String,
  headers: List<String>,
  selectedIdx: Int,
  onSelect: (Int) -> Unit
) {
  var expanded by remember { mutableStateOf(false) }
  val selectedText = if (selectedIdx in headers.indices) headers[selectedIdx] else "— Not Mapped —"

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded }
  ) {
    OutlinedTextField(
      value = selectedText,
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      DropdownMenuItem(
        text = { Text("— Not Mapped —") },
        onClick = {
          onSelect(-1)
          expanded = false
        }
      )
      headers.forEachIndexed { idx, header ->
        DropdownMenuItem(
          text = { Text(header.ifBlank { "Column ${idx + 1}" }) },
          onClick = {
            onSelect(idx)
            expanded = false
          }
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MrRosterNameDropdown(
  rosterList: List<CloudMrRosterEntry>,
  selectedRosterId: String,
  selectedMrName: String,
  isManualEntry: Boolean,
  onSelectRoster: (CloudMrRosterEntry) -> Unit,
  onSelectManual: () -> Unit,
  modifier: Modifier = Modifier
) {
  var expanded by remember { mutableStateOf(false) }
  val selectedEntry = remember(rosterList, selectedRosterId, selectedMrName) {
    rosterList.firstOrNull { it.rosterId == selectedRosterId }
      ?: rosterList.firstOrNull {
        selectedMrName.isNotBlank() && it.mrName.trim().equals(selectedMrName.trim(), ignoreCase = true)
      }
  }

  val displayText = when {
    isManualEntry -> "Other / Type Name Manually"
    selectedEntry != null -> {
      val countSuffix = if (selectedEntry.consumerCount > 0) " (${selectedEntry.consumerCount} consumers)" else ""
      "${selectedEntry.mrName}$countSuffix"
    }
    selectedMrName.isNotBlank() -> selectedMrName
    else -> "Select your MR Name"
  }

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded },
    modifier = modifier.fillMaxWidth()
  ) {
    OutlinedTextField(
      value = displayText,
      onValueChange = {},
      readOnly = true,
      label = { Text("MR Name (Master Excel List)") },
      leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
        .testTag("mr_name_dropdown_field")
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      rosterList.forEach { entry ->
        val countText = if (entry.consumerCount > 0) " • ${entry.consumerCount} consumers" else ""
        val linkedText = if (entry.linkedMrLoginId.isNotBlank()) " • ID: ${entry.linkedMrLoginId}" else ""
        DropdownMenuItem(
          text = {
            Column {
              Text(
                text = entry.mrName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
              )
              if (countText.isNotBlank() || linkedText.isNotBlank()) {
                Text(
                  text = "${countText.removePrefix(" • ")}${if (countText.isNotBlank() && linkedText.isNotBlank()) " • " else ""}${linkedText.removePrefix(" • ")}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          },
          onClick = {
            onSelectRoster(entry)
            expanded = false
          },
          modifier = Modifier.testTag("mr_roster_dropdown_item_${entry.rosterId}")
        )
      }
      DropdownMenuItem(
        text = {
          Text(
            text = "Other / Type Name Manually",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
          )
        },
        onClick = {
          onSelectManual()
          expanded = false
        },
        modifier = Modifier.testTag("mr_roster_dropdown_manual_item")
      )
    }
  }
}

